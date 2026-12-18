package com.example.comnhalacanh.data.auth

import com.example.comnhalacanh.data.network.AuthResult

/** Does not persist tokens or authenticate the app by itself; SessionManager follows in milestone 4. */
interface AuthRepository {
    suspend fun register(displayName: String, email: String, password: String): AuthResult<PendingRegistration>
    suspend fun verifyEmail(registrationId: String, code: String): AuthResult<Unit>
    suspend fun resendVerification(registrationId: String): AuthResult<VerificationWindow>
    suspend fun login(email: String, password: String): AuthResult<LoginSession>
    suspend fun refresh(refreshToken: String): AuthResult<SessionTokens>
    suspend fun logout(refreshToken: String): AuthResult<Unit>
    suspend fun me(accessToken: String): AuthResult<AuthUser>
}
