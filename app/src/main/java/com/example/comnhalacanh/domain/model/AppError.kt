package com.example.comnhalacanh.domain.model

import androidx.compose.runtime.Immutable

enum class AppErrorKind {
    InvalidInput,
    Unauthenticated,
    Forbidden,
    NotFound,
    Conflict,
    RateLimited,
    Timeout,
    ServiceUnavailable,
    AiServiceUnavailable,
    ServerError,
    Offline,
    SecurityError,
    MalformedResponse,
    Unknown,
}

@Immutable
data class AppError(
    val kind: AppErrorKind,
    val httpStatus: Int? = null,
    val code: String = "UNKNOWN",
    val userMessage: String,
    val fieldErrors: Map<String, String> = emptyMap(),
    val retryable: Boolean = true,
    val retryAfterSeconds: Long? = null,
    val requestId: String? = null,
    val isOffline: Boolean = false,
)

class AppException(val error: AppError, cause: Throwable? = null) : Exception(error.userMessage, cause)
