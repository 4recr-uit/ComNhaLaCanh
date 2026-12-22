package com.example.comnhalacanh.data.remote

import com.example.comnhalacanh.data.remote.dto.ApiErrorEnvelopeDto
import com.example.comnhalacanh.domain.model.AppError
import com.example.comnhalacanh.domain.model.AppErrorKind
import com.example.comnhalacanh.domain.model.AppException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.serialization.SerializationException
import retrofit2.HttpException
import java.io.EOFException
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

object ApiErrorParser {
    private const val MAX_ERROR_BODY_BYTES = 16 * 1024

    suspend fun <T> safeApiCall(
        isChatEndpoint: Boolean = false,
        block: suspend () -> T,
    ): T {
        return try {
            block()
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            if (!currentCoroutineContext().isActive) {
                throw CancellationException("Coroutine cancelled", t)
            }
            if (t is IOException && t.message?.contains("Canceled", ignoreCase = true) == true) {
                throw CancellationException("HTTP call cancelled", t)
            }
            throw AppException(parse(t, isChatEndpoint), t)
        }
    }

    fun parse(throwable: Throwable, isChatEndpoint: Boolean = false): AppError {
        if (throwable is AppException) return throwable.error
        return when (throwable) {
            is HttpException -> parseHttpException(throwable, isChatEndpoint)
            is UnknownHostException,
            is ConnectException,
            -> AppError(
                kind = AppErrorKind.Offline,
                code = "OFFLINE",
                userMessage = "Không có kết nối mạng. Bạn vẫn có thể xem các nội dung đã lưu trên thiết bị.",
                retryable = true,
                isOffline = true,
            )
            is SocketTimeoutException -> AppError(
                kind = AppErrorKind.Timeout,
                code = "TIMEOUT",
                userMessage = if (isChatEndpoint) {
                    "Bếp AI đang phản hồi chậm. Bạn vẫn có thể xem gợi ý món và dinh dưỡng, hoặc thử gửi lại."
                } else {
                    "Kết nối tới bếp hơi chậm. Vui lòng thử lại sau giây lát."
                },
                retryable = true,
            )
            is SSLException -> AppError(
                kind = AppErrorKind.SecurityError,
                code = "SSL_ERROR",
                userMessage = "Không thể thiết lập kết nối bảo mật tới máy chủ. Vui lòng kiểm tra ngày giờ thiết bị hoặc thử lại sau.",
                retryable = false,
            )
            is SerializationException,
            is EOFException,
            -> AppError(
                kind = AppErrorKind.MalformedResponse,
                code = "MALFORMED_RESPONSE",
                userMessage = "Dữ liệu phản hồi chưa đúng định dạng. Vui lòng thử lại.",
                retryable = true,
            )
            is IOException -> AppError(
                kind = AppErrorKind.Offline,
                code = "NETWORK_ERROR",
                userMessage = "Kết nối mạng bị gián đoạn. Vui lòng kiểm tra mạng và thử lại.",
                retryable = true,
                isOffline = true,
            )
            else -> AppError(
                kind = AppErrorKind.Unknown,
                code = "UNKNOWN",
                userMessage = "Đã có sự cố xảy ra. Vui lòng thử lại.",
                retryable = true,
            )
        }
    }

    private fun parseHttpException(ex: HttpException, isChatEndpoint: Boolean): AppError {
        val status = ex.code()
        val retryAfter = ex.response()?.headers()?.get("Retry-After")?.trim()?.toLongOrNull()
        val rawBody = readErrorBodySafely(ex)
        return mapFailure(status, retryAfter, parseEnvelopeOrNull(rawBody), isChatEndpoint)
    }

    /** Maps an `error` event of a chat stream to the same AppError as the equivalent HTTP status. */
    fun parseStreamError(envelope: ApiErrorEnvelopeDto, isChatEndpoint: Boolean): AppError =
        mapFailure(statusForErrorCode(envelope.error.code), retryAfter = null, envelope = envelope, isChatEndpoint = isChatEndpoint)

    private fun mapFailure(
        status: Int,
        retryAfter: Long?,
        envelope: ApiErrorEnvelopeDto?,
        isChatEndpoint: Boolean,
    ): AppError {
        val code = envelope?.error?.code?.takeIf { it.isNotBlank() } ?: defaultCodeForStatus(status)
        val serverMsg = envelope?.error?.message?.trim().orEmpty()
        val fieldErrors = envelope?.error?.fieldErrors.orEmpty()
        val requestId = envelope?.error?.requestId?.takeIf { it.isNotBlank() }
        val retryable = envelope?.error?.retryable ?: (status in setOf(408, 429, 500, 502, 503, 504))

        if (isChatEndpoint && (status == 503 || code == "SERVICE_UNAVAILABLE")) {
            return AppError(
                kind = AppErrorKind.AiServiceUnavailable,
                httpStatus = status,
                code = "SERVICE_UNAVAILABLE",
                userMessage = "Bếp AI đang tạm nghỉ. Bạn vẫn có thể khám phá món ăn và tìm công thức từ nguyên liệu trong tủ lạnh.",
                fieldErrors = fieldErrors,
                retryable = true,
                retryAfterSeconds = retryAfter,
                requestId = requestId,
            )
        }

        val kind = when (status) {
            400 -> AppErrorKind.InvalidInput
            401 -> AppErrorKind.Unauthenticated
            403 -> AppErrorKind.Forbidden
            404 -> AppErrorKind.NotFound
            409 -> AppErrorKind.Conflict
            429 -> AppErrorKind.RateLimited
            500 -> AppErrorKind.ServerError
            502, 503 -> AppErrorKind.ServiceUnavailable
            504 -> AppErrorKind.Timeout
            else -> AppErrorKind.Unknown
        }

        val fallbackMessage = when (status) {
            400 -> "Thông tin nhập chưa hợp lệ. Vui lòng kiểm tra lại."
            401 -> "Phiên làm việc chưa được xác thực."
            403 -> "Bạn không có quyền thực hiện thao tác này."
            404 -> "Món ăn hoặc nội dung bạn tìm không còn khả dụng."
            409 -> "Dữ liệu đang có xung đột. Vui lòng tải lại."
            429 -> if (retryAfter != null && retryAfter > 0) {
                "Bạn thao tác hơi nhanh, vui lòng thử lại sau $retryAfter giây."
            } else {
                "Bạn thao tác hơi nhanh, vui lòng thử lại sau ít giây."
            }
            500 -> "Hệ thống đang gặp sự cố. Vui lòng thử lại sau."
            502, 503 -> "Dịch vụ tạm thời gián đoạn. Vui lòng thử lại sau ít phút."
            504 -> if (isChatEndpoint) {
                "Bếp AI đang phản hồi chậm. Bạn vẫn có thể xem gợi ý món và dinh dưỡng, hoặc thử gửi lại."
            } else {
                "Máy chủ phản hồi quá chậm. Vui lòng thử lại."
            }
            else -> "Đã xảy ra lỗi khi kết nối tới bếp. Vui lòng thử lại."
        }

        // Only trust serverMsg when it came from a valid JSON error envelope (never raw HTML/stack trace).
        val userMessage = if (serverMsg.isNotBlank() && !looksLikeHtml(serverMsg)) {
            serverMsg
        } else {
            fallbackMessage
        }

        return AppError(
            kind = kind,
            httpStatus = status,
            code = code,
            userMessage = userMessage,
            fieldErrors = fieldErrors,
            retryable = retryable,
            retryAfterSeconds = retryAfter,
            requestId = requestId,
        )
    }

    private fun readErrorBodySafely(ex: HttpException): String {
        return try {
            val body = ex.response()?.errorBody() ?: return ""
            val source = body.source()
            source.request(MAX_ERROR_BODY_BYTES.toLong())
            val buffer = source.buffer
            val size = minOf(buffer.size, MAX_ERROR_BODY_BYTES.toLong())
            buffer.clone().readUtf8(size)
        } catch (_: Throwable) {
            ""
        }
    }

    private fun parseEnvelopeOrNull(raw: String): ApiErrorEnvelopeDto? {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("{")) return null
        return try {
            KitchenJson.decodeFromString<ApiErrorEnvelopeDto>(trimmed)
        } catch (_: Throwable) {
            null
        }
    }

    private fun looksLikeHtml(text: String): Boolean {
        val lower = text.trimStart().lowercase()
        return lower.startsWith("<") || "<html" in lower || "<!doctype" in lower
    }

    private fun statusForErrorCode(code: String): Int = when (code) {
        "INVALID_INPUT" -> 400
        "UNAUTHENTICATED" -> 401
        "FORBIDDEN" -> 403
        "NOT_FOUND" -> 404
        "RATE_LIMITED" -> 429
        "SERVICE_UNAVAILABLE" -> 503
        "TIMEOUT" -> 504
        else -> 500
    }

    private fun defaultCodeForStatus(status: Int): String = when (status) {
        400 -> "INVALID_INPUT"
        401 -> "UNAUTHENTICATED"
        403 -> "FORBIDDEN"
        404 -> "NOT_FOUND"
        409 -> "CONFLICT"
        429 -> "RATE_LIMITED"
        502, 503 -> "SERVICE_UNAVAILABLE"
        504 -> "TIMEOUT"
        else -> "UNKNOWN"
    }
}
