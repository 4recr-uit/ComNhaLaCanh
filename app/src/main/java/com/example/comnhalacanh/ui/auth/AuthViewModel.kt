package com.example.comnhalacanh.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.comnhalacanh.data.auth.AuthPolicy
import com.example.comnhalacanh.data.auth.AuthRepository
import com.example.comnhalacanh.data.auth.SessionManager
import com.example.comnhalacanh.data.network.AuthFailure
import com.example.comnhalacanh.data.network.AuthFailureKind
import com.example.comnhalacanh.data.network.AuthResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Coordinates email registration, 6-digit OTP verification, resend, and login.
 * Never persists passwords, confirmations, or OTP codes in state, SavedStateHandle, Bundle, or logs.
 */
class AuthViewModel(
    private val authRepository: AuthRepository,
    private val sessionManager: SessionManager,
    private val clockEpochMillis: () -> Long = { System.currentTimeMillis() },
) : ViewModel() {
    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    private var activeJob: Job? = null
    private var requestSequence: Long = 0L

    fun onDisplayNameChanged(value: String) {
        _uiState.update { state ->
            state.copy(
                displayName = value,
                fieldErrors = state.fieldErrors - AuthField.Name,
                serverFieldErrors = state.serverFieldErrors - "displayName",
                failure = null,
            )
        }
    }

    fun onEmailChanged(value: String) {
        _uiState.update { state ->
            state.copy(
                email = value,
                fieldErrors = state.fieldErrors - AuthField.Email,
                serverFieldErrors = state.serverFieldErrors - "email",
                failure = null,
                emailVerifiedNotice = false,
            )
        }
    }

    fun clearPasswordError() {
        _uiState.update { state ->
            state.copy(
                fieldErrors = state.fieldErrors - AuthField.Password - AuthField.Confirmation,
                serverFieldErrors = state.serverFieldErrors - "password",
                failure = null,
            )
        }
    }

    fun clearConfirmationError() {
        _uiState.update { state ->
            state.copy(
                fieldErrors = state.fieldErrors - AuthField.Confirmation,
                failure = null,
            )
        }
    }

    fun switchDestination(destination: AuthDestination) {
        cancelActiveRequest()
        _uiState.update { state ->
            state.copy(
                destination = destination,
                pendingOperation = null,
                fieldErrors = emptyMap(),
                serverFieldErrors = emptyMap(),
                failure = null,
                emailVerifiedNotice = if (destination == AuthDestination.Login) state.emailVerifiedNotice else false,
            )
        }
    }

    fun changeEmailFromVerification() {
        cancelActiveRequest()
        _uiState.update { state ->
            state.copy(
                destination = AuthDestination.Register,
                pendingOperation = null,
                fieldErrors = emptyMap(),
                serverFieldErrors = emptyMap(),
                failure = null,
                verification = null,
                emailVerifiedNotice = false,
            )
        }
    }

    /** Restores non-secret verification metadata after process/screen recreation without re-sending requests. */
    fun restoreVerificationState(
        registrationId: String,
        email: String,
        expiresAtEpochMillis: Long,
        resendAtEpochMillis: Long,
    ) {
        if (_uiState.value.verification != null) return
        _uiState.update { state ->
            state.copy(
                destination = AuthDestination.VerifyEmail,
                email = email,
                verification = VerificationUiState(
                    registrationId = registrationId,
                    email = email,
                    expiresAtEpochMillis = expiresAtEpochMillis,
                    resendAtEpochMillis = resendAtEpochMillis,
                ),
            )
        }
    }

    fun submitRegister(displayName: String, email: String, password: String, confirmation: String) {
        val current = _uiState.value
        if (current.isSubmitting) return

        val errors = validateAuthForm(
            mode = AuthMode.Register,
            name = displayName,
            email = email,
            password = password,
            confirmation = confirmation,
        )
        if (errors.isNotEmpty()) {
            _uiState.update {
                it.copy(
                    displayName = displayName,
                    email = email,
                    fieldErrors = errors,
                    serverFieldErrors = emptyMap(),
                    failure = null,
                )
            }
            return
        }

        val trimmedEmail = AuthPolicy.trim(email)
        val trimmedName = AuthPolicy.trim(displayName)
        val seq = ++requestSequence
        _uiState.update {
            it.copy(
                displayName = displayName,
                email = email,
                pendingOperation = AuthOperation.Register,
                fieldErrors = emptyMap(),
                serverFieldErrors = emptyMap(),
                failure = null,
            )
        }

        activeJob = viewModelScope.launch {
            val result = authRepository.register(trimmedName, trimmedEmail, password)
            if (seq != requestSequence) return@launch
            when (result) {
                is AuthResult.Success -> {
                    val now = clockEpochMillis()
                    val pending = result.value
                    _uiState.update { state ->
                        state.copy(
                            destination = AuthDestination.VerifyEmail,
                            pendingOperation = null,
                            fieldErrors = emptyMap(),
                            serverFieldErrors = emptyMap(),
                            failure = null,
                            verification = VerificationUiState(
                                registrationId = pending.id,
                                email = trimmedEmail,
                                expiresAtEpochMillis = now + pending.expiresInSeconds * 1000L,
                                resendAtEpochMillis = now + pending.resendAfterSeconds * 1000L,
                            ),
                        )
                    }
                }
                is AuthResult.Failure -> {
                    applyFailure(result.error)
                }
            }
        }
    }

    fun submitLogin(email: String, password: String) {
        val current = _uiState.value
        if (current.isSubmitting) return

        val errors = validateAuthForm(mode = AuthMode.Login, email = email, password = password)
        if (errors.isNotEmpty()) {
            _uiState.update {
                it.copy(
                    email = email,
                    fieldErrors = errors,
                    serverFieldErrors = emptyMap(),
                    failure = null,
                )
            }
            return
        }

        val trimmedEmail = AuthPolicy.trim(email)
        val seq = ++requestSequence
        _uiState.update {
            it.copy(
                email = email,
                pendingOperation = AuthOperation.Login,
                fieldErrors = emptyMap(),
                serverFieldErrors = emptyMap(),
                failure = null,
                emailVerifiedNotice = false,
            )
        }

        activeJob = viewModelScope.launch {
            val result = sessionManager.login(trimmedEmail, password)
            if (seq != requestSequence) return@launch
            when (result) {
                is AuthResult.Success -> {
                    _uiState.update { state ->
                        state.copy(
                            pendingOperation = null,
                            fieldErrors = emptyMap(),
                            serverFieldErrors = emptyMap(),
                            failure = null,
                        )
                    }
                }
                is AuthResult.Failure -> {
                    applyFailure(result.error)
                }
            }
        }
    }

    fun submitVerifyEmail(code: String) {
        val current = _uiState.value
        val verification = current.verification ?: return
        if (current.isSubmitting) return

        if (!OTP_REGEX.matches(code)) {
            _uiState.update {
                it.copy(
                    serverFieldErrors = emptyMap(),
                    failure = AuthFailure(AuthFailureKind.InvalidInput, code = "CODE_FORMAT"),
                )
            }
            return
        }

        val seq = ++requestSequence
        _uiState.update {
            it.copy(
                pendingOperation = AuthOperation.VerifyEmail,
                fieldErrors = emptyMap(),
                serverFieldErrors = emptyMap(),
                failure = null,
            )
        }

        activeJob = viewModelScope.launch {
            val result = authRepository.verifyEmail(verification.registrationId, code)
            if (seq != requestSequence) return@launch
            when (result) {
                is AuthResult.Success -> {
                    // Never authenticates directly; returns to Login with verified email filled in.
                    _uiState.update { state ->
                        state.copy(
                            destination = AuthDestination.Login,
                            email = verification.email,
                            pendingOperation = null,
                            fieldErrors = emptyMap(),
                            serverFieldErrors = emptyMap(),
                            failure = null,
                            verification = null,
                            emailVerifiedNotice = true,
                        )
                    }
                }
                is AuthResult.Failure -> {
                    applyFailure(result.error)
                }
            }
        }
    }

    fun resendVerification() {
        val current = _uiState.value
        val verification = current.verification ?: return
        if (current.isSubmitting) return

        val now = clockEpochMillis()
        if (verification.resendSecondsRemaining(now) > 0) return

        val seq = ++requestSequence
        _uiState.update {
            it.copy(
                pendingOperation = AuthOperation.ResendVerification,
                fieldErrors = emptyMap(),
                serverFieldErrors = emptyMap(),
                failure = null,
            )
        }

        activeJob = viewModelScope.launch {
            val result = authRepository.resendVerification(verification.registrationId)
            if (seq != requestSequence) return@launch
            when (result) {
                is AuthResult.Success -> {
                    val updatedNow = clockEpochMillis()
                    val window = result.value
                    _uiState.update { state ->
                        val active = state.verification ?: return@update state.copy(pendingOperation = null)
                        state.copy(
                            pendingOperation = null,
                            failure = null,
                            serverFieldErrors = emptyMap(),
                            verification = active.copy(
                                expiresAtEpochMillis = updatedNow + window.expiresInSeconds * 1000L,
                                resendAtEpochMillis = updatedNow + window.resendAfterSeconds * 1000L,
                            ),
                            otpClearCount = state.otpClearCount + 1,
                        )
                    }
                }
                is AuthResult.Failure -> {
                    val error = result.error
                    _uiState.update { state ->
                        val active = state.verification
                        val adjustedVerification = if (
                            active != null &&
                            error.kind == AuthFailureKind.RateLimited &&
                            error.retryAfterSeconds != null
                        ) {
                            active.copy(
                                resendAtEpochMillis = clockEpochMillis() + error.retryAfterSeconds * 1000L,
                            )
                        } else {
                            active
                        }
                        state.copy(
                            pendingOperation = null,
                            failure = error,
                            serverFieldErrors = error.fieldErrors,
                            verification = adjustedVerification,
                        )
                    }
                }
            }
        }
    }

    fun cancelActiveRequest() {
        requestSequence++
        activeJob?.cancel()
        activeJob = null
        _uiState.update { it.copy(pendingOperation = null) }
    }

    private fun applyFailure(error: AuthFailure) {
        _uiState.update { state ->
            state.copy(
                pendingOperation = null,
                failure = error,
                serverFieldErrors = error.fieldErrors,
            )
        }
    }

    companion object {
        private val OTP_REGEX = Regex("^[0-9]{6}$")
    }
}
