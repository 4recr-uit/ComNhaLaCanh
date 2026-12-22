package com.example.comnhalacanh.data.repository

import com.example.comnhalacanh.data.mapper.TasteMapper
import com.example.comnhalacanh.data.mapper.toDomain
import com.example.comnhalacanh.data.mapper.toDto
import com.example.comnhalacanh.data.remote.ApiErrorParser
import com.example.comnhalacanh.data.remote.ChatApi
import com.example.comnhalacanh.data.remote.KitchenJson
import com.example.comnhalacanh.data.remote.ServerSentEventReader
import com.example.comnhalacanh.data.remote.dto.ApiErrorEnvelopeDto
import com.example.comnhalacanh.data.remote.dto.ChatRequestDto
import com.example.comnhalacanh.data.remote.dto.ChatResponseDto
import com.example.comnhalacanh.data.remote.dto.ChatStreamDeltaDto
import com.example.comnhalacanh.domain.model.ChatHistoryMessage
import com.example.comnhalacanh.domain.model.ChatReply
import com.example.comnhalacanh.domain.model.AppError
import com.example.comnhalacanh.domain.model.AppErrorKind
import com.example.comnhalacanh.domain.model.AppException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import okhttp3.MediaType
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.BufferedSource
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import com.example.comnhalacanh.ui.fridge.PantryItem
import com.example.comnhalacanh.ui.profile.TastePreferences

interface ChatRepository {
    suspend fun sendMessage(
        turnId: String,
        message: String,
        recipeId: String? = null,
        servings: Int? = null,
        pantry: List<PantryItem> = emptyList(),
        taste: TastePreferences = TastePreferences(),
        history: List<ChatHistoryMessage> = emptyList(),
    ): ChatReply

    /**
     * Streams the reply. [onText] receives the FULL text accumulated so far; the returned [ChatReply]
     * (from the `done` event, or a plain JSON answer from an older backend) is authoritative.
     * The default implementation does not stream and simply delegates to [sendMessage].
     */
    suspend fun streamMessage(
        turnId: String,
        message: String,
        recipeId: String? = null,
        servings: Int? = null,
        pantry: List<PantryItem> = emptyList(),
        taste: TastePreferences = TastePreferences(),
        history: List<ChatHistoryMessage> = emptyList(),
        onText: (String) -> Unit,
    ): ChatReply = sendMessage(turnId, message, recipeId, servings, pantry, taste, history)
}

class DefaultChatRepository(
    private val chatApi: ChatApi,
    private val accessToken: suspend () -> String? = { null },
    private val activeAccount: () -> Boolean = { true },
    private val onUnauthorized: suspend (String) -> Boolean = { true },
) : ChatRepository {
    private class PreparedChat(val request: ChatRequestDto, val token: String)

    override suspend fun sendMessage(
        turnId: String,
        message: String,
        recipeId: String?,
        servings: Int?,
        pantry: List<PantryItem>,
        taste: TastePreferences,
        history: List<ChatHistoryMessage>,
    ): ChatReply {
        val prepared = prepare(turnId, message, recipeId, servings, pantry, taste, history)
        val response = try {
            ApiErrorParser.safeApiCall(isChatEndpoint = true) {
                chatApi.sendChat(prepared.request, "Bearer ${prepared.token}")
            }
        } catch (e: AppException) {
            throw afterChatFailure(prepared.token, e)
        }
        currentCoroutineContext().ensureActive()
        requireAccount()
        return response.toDomain()
    }

    override suspend fun streamMessage(
        turnId: String,
        message: String,
        recipeId: String?,
        servings: Int?,
        pantry: List<PantryItem>,
        taste: TastePreferences,
        history: List<ChatHistoryMessage>,
        onText: (String) -> Unit,
    ): ChatReply {
        val prepared = prepare(turnId, message, recipeId, servings, pantry, taste, history)
        // Null only when the account stopped being active mid-stream; requireAccount() below turns it into an error.
        val reply = try {
            ApiErrorParser.safeApiCall(isChatEndpoint = true) { streamChat(prepared, onText) }
        } catch (e: AppException) {
            throw afterChatFailure(prepared.token, e)
        }
        currentCoroutineContext().ensureActive()
        requireAccount()
        return reply ?: throw loginRequired()
    }

    private suspend fun prepare(
        turnId: String,
        message: String,
        recipeId: String?,
        servings: Int?,
        pantry: List<PantryItem>,
        taste: TastePreferences,
        history: List<ChatHistoryMessage>,
    ): PreparedChat {
        requireAccount()
        val token = ApiErrorParser.safeApiCall { accessToken() }?.takeIf { it.isNotBlank() } ?: throw loginRequired()
        currentCoroutineContext().ensureActive()
        requireAccount()
        val cleanMessage = message.trim().take(MAX_MESSAGE_LENGTH)
        val trimmedHistory = history
            .filter { it.role == "user" || it.role == "assistant" }
            .takeLast(MAX_HISTORY_ITEMS)
            .map(ChatHistoryMessage::toDto)
            .takeIf { it.isNotEmpty() }

        val request = ChatRequestDto(
            turnId = turnId,
            message = cleanMessage,
            recipeId = recipeId?.takeIf { it.isNotBlank() },
            servings = servings?.coerceIn(1, 50),
            pantry = pantry.map(PantryItem::toDto).takeIf { it.isNotEmpty() },
            taste = TasteMapper.toDto(taste),
            history = trimmedHistory,
        )
        return PreparedChat(request, token)
    }

    private fun requireAccount() {
        if (!activeAccount()) throw loginRequired()
    }

    /** Runs the 401/403 session handling for a failed chat call and returns the error to throw. */
    private suspend fun afterChatFailure(token: String, e: AppException): AppException {
        currentCoroutineContext().ensureActive()
        if (e.error.kind in setOf(AppErrorKind.Unauthenticated, AppErrorKind.Forbidden)) {
            val rejected = onUnauthorized(token)
            if (!rejected && activeAccount()) return AppException(AppError(
                AppErrorKind.ServiceUnavailable, code = "SESSION_CHANGED",
                userMessage = "Phiên đăng nhập đã thay đổi. Hãy thử gửi lại câu hỏi.",
            ))
        }
        return e
    }

    /**
     * Performs the blocking HTTP read on Dispatchers.IO. OkHttp reads ignore coroutine cancellation,
     * so a watcher cancels the call when the coroutine is cancelled, which unblocks the read.
     */
    private suspend fun streamChat(prepared: PreparedChat, onText: (String) -> Unit): ChatReply? =
        withContext(Dispatchers.IO) {
            val call = chatApi.streamChat(prepared.request, "Bearer ${prepared.token}")
            try {
                coroutineScope {
                    // UNDISPATCHED: it must already be waiting before execute() blocks this thread,
                    // otherwise an early cancel is missed and the read hangs until its timeout.
                    val watcher = launch(start = CoroutineStart.UNDISPATCHED) {
                        try {
                            awaitCancellation()
                        } finally {
                            call.cancel()
                        }
                    }
                    try {
                        readStream(call.execute(), onText)
                    } finally {
                        watcher.cancel()
                    }
                }
            } finally {
                call.cancel()
            }
        }

    private suspend fun readStream(response: Response<ResponseBody>, onText: (String) -> Unit): ChatReply? {
        if (!response.isSuccessful) throw bufferedHttpException(response)
        val body = response.body() ?: throw SerializationException("Empty chat response")
        return body.use { responseBody ->
            val type: MediaType? = responseBody.contentType()
            when {
                type != null && type.type == "text" && type.subtype == "event-stream" ->
                    readEvents(responseBody.source(), onText)
                type != null && type.type == "application" && type.subtype == "json" -> {
                    val source = responseBody.source()
                    if (source.request(MAX_JSON_BYTES + 1)) throw SerializationException("Chat JSON response too large")
                    KitchenJson.decodeFromString<ChatResponseDto>(source.readUtf8()).toDomain()
                }
                else -> throw SerializationException("Unexpected chat content type")
            }
        }
    }

    /** Returns the reply from `done`; null if the account stopped being active. */
    private suspend fun readEvents(source: BufferedSource, onText: (String) -> Unit): ChatReply? {
        val reader = ServerSentEventReader(source)
        val text = StringBuilder()
        while (true) {
            currentCoroutineContext().ensureActive()
            val event = reader.next() ?: throw IOException("Chat stream ended before done")
            when (event.event) {
                "delta" -> {
                    text.append(KitchenJson.decodeFromString<ChatStreamDeltaDto>(event.data).text)
                    // Stop reading and delivering as soon as the account changes; the caller then rejects the reply.
                    if (!activeAccount()) return null
                    onText(text.toString())
                }
                "done" -> return KitchenJson.decodeFromString<ChatResponseDto>(event.data).toDomain()
                "error" -> {
                    val envelope = KitchenJson.decodeFromString<ApiErrorEnvelopeDto>(event.data)
                    throw AppException(ApiErrorParser.parseStreamError(envelope, isChatEndpoint = true))
                }
                // Unknown events are ignored.
            }
        }
    }

    /** Buffers a bounded copy of the error body so the raw response can be closed before the exception is parsed. */
    private fun bufferedHttpException(response: Response<ResponseBody>): HttpException {
        val errorBody = response.errorBody()
        val contentType = errorBody?.contentType()
        val bytes = errorBody?.use { body ->
            val source = body.source()
            source.request(MAX_ERROR_BYTES)
            source.buffer.clone().readByteArray(minOf(source.buffer.size, MAX_ERROR_BYTES))
        } ?: ByteArray(0)
        return HttpException(Response.error<Any>(bytes.toResponseBody(contentType), response.raw()))
    }

    companion object {
        const val MAX_MESSAGE_LENGTH = 500
        const val MAX_HISTORY_ITEMS = 6
        private const val MAX_JSON_BYTES = 1L shl 20
        private const val MAX_ERROR_BYTES = 16L * 1024

        private fun loginRequired() = AppException(AppError(
            AppErrorKind.Unauthenticated, 401, "UNAUTHENTICATED", "Đăng nhập để dùng Bếp AI.", retryable = false,
        ))
    }
}
