package com.example.comnhalacanh.data.auth

import com.example.comnhalacanh.data.network.AuthResult

interface GoogleSessionRepository {
    suspend fun googleChallenge(): AuthResult<GoogleChallenge>
    suspend fun googleLogin(idToken: String, challengeId: String): AuthResult<LoginSession>
    suspend fun refresh(refreshToken: String): AuthResult<SessionTokens>
    suspend fun logout(refreshToken: String): AuthResult<Unit>
    suspend fun me(accessToken: String): AuthResult<AuthUser>
}

/** Email and Google authentication return the same application session shape. */
interface AuthRepository : GoogleSessionRepository {
    suspend fun register(displayName: String, email: String, password: String): AuthResult<LoginSession>
    suspend fun login(email: String, password: String): AuthResult<LoginSession>
}
