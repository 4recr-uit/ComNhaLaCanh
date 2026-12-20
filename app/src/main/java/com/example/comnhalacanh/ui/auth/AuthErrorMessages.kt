package com.example.comnhalacanh.ui.auth

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.example.comnhalacanh.R
import com.example.comnhalacanh.data.network.AuthFailure
import com.example.comnhalacanh.data.network.AuthFailureKind

@Composable
internal fun authFailureMessage(
    failure: AuthFailure,
    isVerification: Boolean = false,
): String {
    if (failure.httpStatus == 404) {
        return stringResource(R.string.auth_error_backend_not_ready)
    }
    return when (failure.kind) {
        AuthFailureKind.InvalidInput -> when {
            failure.code == "CODE_FORMAT" -> stringResource(R.string.verify_code_invalid)
            failure.code == "TOO_MANY_ATTEMPTS" || failure.code == "VERIFICATION_EXHAUSTED" ->
                stringResource(R.string.auth_error_code_attempts)
            failure.code == "CODE_INVALID" || failure.code == "CODE_EXPIRED" || isVerification ->
                stringResource(R.string.auth_error_code_invalid)
            else -> stringResource(R.string.auth_error_invalid_input)
        }
        AuthFailureKind.Unauthenticated -> stringResource(R.string.auth_error_invalid_credentials)
        AuthFailureKind.Forbidden -> if (
            failure.code == "ACCOUNT_DISABLED" ||
            failure.code == "USER_DISABLED" ||
            failure.code == "ACCOUNT_LOCKED" ||
            failure.code == null
        ) {
            stringResource(R.string.auth_error_account_disabled)
        } else {
            stringResource(R.string.auth_error_forbidden)
        }
        AuthFailureKind.RateLimited -> failure.retryAfterSeconds?.let { seconds ->
            stringResource(R.string.auth_error_rate_limited, seconds)
        } ?: stringResource(R.string.auth_error_rate_limited_generic)
        AuthFailureKind.Unavailable -> stringResource(R.string.auth_error_unavailable)
        AuthFailureKind.Timeout -> stringResource(R.string.auth_error_timeout)
        AuthFailureKind.Network -> stringResource(R.string.auth_error_network)
        AuthFailureKind.InvalidResponse -> stringResource(R.string.auth_error_invalid_response)
        AuthFailureKind.Unknown -> stringResource(R.string.auth_error_unknown)
    }
}
