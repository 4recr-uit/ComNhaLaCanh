package com.example.comnhalacanh.ui.auth

import com.example.comnhalacanh.data.auth.AuthUser
import com.example.comnhalacanh.data.network.AuthFailure

/** Screen contract for email and Google auth. No passwords or tokens in saveable state. */
enum class AuthDestination { Login, Register }
enum class AuthOperation { Register, Login }

data class AuthUiState(
    val destination: AuthDestination = AuthDestination.Login,
    val displayName: String = "",
    val email: String = "",
    val pendingOperation: AuthOperation? = null,
    val fieldErrors: Map<AuthField, AuthError> = emptyMap(),
    val failure: AuthFailure? = null,
) {
    val isSubmitting: Boolean get() = pendingOperation != null
}

sealed interface AuthSessionState {
    data object Restoring : AuthSessionState
    data object Guest : AuthSessionState
    data class Authenticated(val user: AuthUser) : AuthSessionState
    data class SessionUnavailable(val failure: AuthFailure) : AuthSessionState
}
