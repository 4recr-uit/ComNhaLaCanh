package com.example.comnhalacanh.data.notebook

import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

interface NotebookApi {
    @GET("v1/me/favorites")
    suspend fun read(@Header("Authorization") authorization: String): Response<NotebookSnapshot>

    @POST("v1/me/favorites")
    suspend fun apply(@Header("Authorization") authorization: String, @Body mutation: NotebookMutation): Response<NotebookSnapshot>
}

data class NotebookReply(val snapshot: NotebookSnapshot, val conflict: Boolean = false)

class NotebookRemoteException(val status: Int, val retryAfterMillis: Long = 0) : Exception()

interface NotebookRemote {
    suspend fun read(): NotebookSnapshot
    suspend fun apply(mutation: NotebookMutation): NotebookReply
}

@Serializable
private data class NotebookConflict(val current: NotebookSnapshot)

class ApiNotebookRemote(
    private val api: NotebookApi,
    private val token: suspend () -> String?,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) : NotebookRemote {
    private suspend fun authorization(): String = "Bearer ${token() ?: throw NotebookRemoteException(401)}"

    override suspend fun read(): NotebookSnapshot {
        val response = api.read(authorization())
        if (!response.isSuccessful) throw failure(response)
        return checked(response.body() ?: throw NotebookRemoteException(502))
    }

    override suspend fun apply(mutation: NotebookMutation): NotebookReply {
        require(mutation.baseRevision != null)
        val response = api.apply(authorization(), mutation)
        if (response.code() == 409) {
            val raw = response.errorBody()?.use { it.string() } ?: throw NotebookRemoteException(502)
            return NotebookReply(checked(NotebookJson.decodeFromString<NotebookConflict>(raw).current), conflict = true)
        }
        if (!response.isSuccessful) throw failure(response)
        return NotebookReply(checked(response.body() ?: throw NotebookRemoteException(502)))
    }

    private fun checked(snapshot: NotebookSnapshot): NotebookSnapshot {
        if (snapshot.revision < 0 || snapshot.savedIds.distinct().size != snapshot.savedIds.size ||
            snapshot.savedIds.any { !Regex("[A-Za-z0-9][A-Za-z0-9_-]{0,127}").matches(it) }) throw NotebookRemoteException(502)
        return snapshot
    }

    private fun failure(response: Response<*>): NotebookRemoteException {
        val raw = response.headers()["Retry-After"]
        val numeric = raw?.toLongOrNull()?.takeIf { it >= 0 }?.coerceAtMost(604800)?.times(1000)
        val date = raw?.let { runCatching { ZonedDateTime.parse(it, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli() - nowMillis() }.getOrNull() }
        response.errorBody()?.close()
        return NotebookRemoteException(response.code(), (numeric ?: date ?: 0L).coerceIn(0, 604800000))
    }
}
