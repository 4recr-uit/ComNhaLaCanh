package com.example.comnhalacanh.ui.auth

import com.example.comnhalacanh.data.auth.AuthUser
import com.example.comnhalacanh.data.network.AuthFailure

/** Screen contract for milestones 3–4. No passwords, OTPs or tokens in saveable state. */
enum class AuthDestination { Login, Register, VerifyEmail }
enum class AuthOperation { Register, VerifyEmail, ResendVerification, Login }

data class VerificationUiState(
    val registrationId: String,
    val email: String,
    val expiresAtEpochMillis: Long,
    val resendAtEpochMillis: Long,
) {
    fun resendSecondsRemaining(nowEpochMillis: Long): Long =
        ((resendAtEpochMillis - nowEpochMillis).coerceAtLeast(0) + 999) / 1000

    fun expiresSecondsRemaining(nowEpochMillis: Long): Long =
        ((expiresAtEpochMillis - nowEpochMillis).coerceAtLeast(0) + 999) / 1000
}

data class AuthUiState(
    val destination: AuthDestination = AuthDestination.Login,
    val displayName: String = "",
    val email: String = "",
    val pendingOperation: AuthOperation? = null,
    val fieldErrors: Map<AuthField, AuthError> = emptyMap(),
    val serverFieldErrors: Map<String, String> = emptyMap(),
    val failure: AuthFailure? = null,
    val verification: VerificationUiState? = null,
    val otpClearCount: Int = 0,
    val emailVerifiedNotice: Boolean = false,
) {
    val isSubmitting: Boolean get() = pendingOperation != null
}

sealed interface AuthSessionState {
    data object Restoring : AuthSessionState
    data object Guest : AuthSessionState
    data class Authenticated(val user: AuthUser) : AuthSessionState
    data class SessionUnavailable(val failure: AuthFailure) : AuthSessionState
}
