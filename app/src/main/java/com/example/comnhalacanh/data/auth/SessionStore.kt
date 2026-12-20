package com.example.comnhalacanh.data.auth

/** Secret-bearing state is never a data class, Bundle, or SavedStateHandle value. */
class StoredSession(
    val user: AuthUser,
    val accessToken: String,
    val accessExpiresAt: Long,
    val refreshToken: String,
    val refreshExpiresAt: String,
    val refreshPending: Boolean = false,
    val refreshNotBeforeMillis: Long = 0L,
) {
    fun pending() = StoredSession(user, accessToken, accessExpiresAt, refreshToken, refreshExpiresAt, true, refreshNotBeforeMillis)
}

interface SessionStore {
    suspend fun read(): StoredSession?
    suspend fun write(session: StoredSession)
    suspend fun clear()
}
