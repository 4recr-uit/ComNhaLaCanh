package com.example.comnhalacanh.data.repository

import com.example.comnhalacanh.data.mapper.TasteMapper
import com.example.comnhalacanh.data.mapper.toDomain
import com.example.comnhalacanh.data.mapper.toDto
import com.example.comnhalacanh.data.remote.ApiErrorParser
import com.example.comnhalacanh.data.remote.ChatApi
import com.example.comnhalacanh.data.remote.dto.ChatRequestDto
import com.example.comnhalacanh.domain.model.ChatHistoryMessage
import com.example.comnhalacanh.domain.model.ChatReply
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
}

class DefaultChatRepository(
    private val chatApi: ChatApi,
) : ChatRepository {
    override suspend fun sendMessage(
        turnId: String,
        message: String,
        recipeId: String?,
        servings: Int?,
        pantry: List<PantryItem>,
        taste: TastePreferences,
        history: List<ChatHistoryMessage>,
    ): ChatReply {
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

        val response = ApiErrorParser.safeApiCall(isChatEndpoint = true) {
            chatApi.sendChat(request)
        }
        return response.toDomain()
    }

    companion object {
        const val MAX_MESSAGE_LENGTH = 500
        const val MAX_HISTORY_ITEMS = 6
    }
}
