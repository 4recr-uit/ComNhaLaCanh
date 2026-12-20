package com.example.comnhalacanh.data.network

data class ApiErrorEnvelope(val error: ApiErrorDto)
data class ApiErrorDto(
    val code: String, val message: String, val retryable: Boolean,
    val fieldErrors: Map<String, String> = emptyMap(), val requestId: String? = null,
)

enum class AuthFailureKind { InvalidInput, Unauthenticated, Forbidden, RateLimited, Unavailable, Timeout, Network, InvalidResponse, Unknown }

data class AuthFailure(
    val kind: AuthFailureKind,
    val retryable: Boolean = false,
    val fieldErrors: Map<String, String> = emptyMap(),
    val requestId: String? = null,
    val retryAfterSeconds: Long? = null,
    val httpStatus: Int? = null,
    val code: String? = null,
)

sealed interface AuthResult<out T> {
    data class Success<T>(val value: T) : AuthResult<T>
    data class Failure(val error: AuthFailure) : AuthResult<Nothing>
}
