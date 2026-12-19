package com.example.comnhalacanh.data.remote

import com.example.comnhalacanh.domain.model.AppErrorKind
import com.example.comnhalacanh.domain.model.AppException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import okhttp3.Headers
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

class ApiErrorParserTest {

    private fun httpException(status: Int, body: String, headers: Headers = Headers.headersOf()): HttpException {
        val raw = okhttp3.Response.Builder()
            .code(status)
            .message("HTTP $status")
            .protocol(okhttp3.Protocol.HTTP_1_1)
            .request(okhttp3.Request.Builder().url("https://api.hdatuan.dev/v1/test").build())
            .headers(headers)
            .build()
        val errorBody = body.toResponseBody("application/json".toMediaType())
        return HttpException(Response.error<String>(errorBody, raw))
    }

    @Test
    fun parsesStandardErrorEnvelopeFor400WithFieldErrors() {
        val ex = httpException(
            400,
            """{"error":{"code":"INVALID_INPUT","message":"Dữ liệu chưa hợp lệ.","fieldErrors":{"servings":"Từ 1 đến 50"},"retryable":false,"requestId":"req-1"}}""",
        )
        val parsed = ApiErrorParser.parse(ex)
        assertEquals(AppErrorKind.InvalidInput, parsed.kind)
        assertEquals("INVALID_INPUT", parsed.code)
        assertEquals("Dữ liệu chưa hợp lệ.", parsed.userMessage)
        assertEquals("Từ 1 đến 50", parsed.fieldErrors["servings"])
        assertFalse(parsed.retryable)
        assertEquals("req-1", parsed.requestId)
    }

    @Test
    fun parsesChat503AsAiServiceUnavailableWithFriendlyMessage() {
        val ex = httpException(
            503,
            """{"error":{"code":"SERVICE_UNAVAILABLE","message":"Bếp AI tạm gián đoạn.","retryable":true,"requestId":"req-503"}}""",
        )
        val parsed = ApiErrorParser.parse(ex, isChatEndpoint = true)
        assertEquals(AppErrorKind.AiServiceUnavailable, parsed.kind)
        assertTrue(parsed.retryable)
        assertTrue(parsed.userMessage.contains("Bếp AI đang tạm nghỉ"))
    }

    @Test
    fun parses429RetryAfterHeader() {
        val ex = httpException(
            429,
            """{"error":{"code":"RATE_LIMITED","message":"Thao tác hơi nhanh","retryable":true}}""",
            Headers.headersOf("Retry-After", "12"),
        )
        val parsed = ApiErrorParser.parse(ex)
        assertEquals(AppErrorKind.RateLimited, parsed.kind)
        assertEquals(12L, parsed.retryAfterSeconds)
        assertTrue(parsed.retryable)
    }

    @Test
    fun ignoresHtmlReverseProxyErrorBody() {
        val ex = httpException(502, "<html><body><h1>502 Bad Gateway</h1></body></html>")
        val parsed = ApiErrorParser.parse(ex)
        assertEquals(AppErrorKind.ServiceUnavailable, parsed.kind)
        assertFalse(parsed.userMessage.contains("<html"))
        assertTrue(parsed.retryable)
    }

    @Test
    fun maps401_403_404_409_500_504() {
        assertEquals(AppErrorKind.Unauthenticated, ApiErrorParser.parse(httpException(401, "")).kind)
        assertEquals(AppErrorKind.Forbidden, ApiErrorParser.parse(httpException(403, "")).kind)
        assertEquals(AppErrorKind.NotFound, ApiErrorParser.parse(httpException(404, "")).kind)
        assertEquals(AppErrorKind.Conflict, ApiErrorParser.parse(httpException(409, "")).kind)
        assertEquals(AppErrorKind.ServerError, ApiErrorParser.parse(httpException(500, "")).kind)
        assertEquals(AppErrorKind.Timeout, ApiErrorParser.parse(httpException(504, "")).kind)
    }

    @Test
    fun mapsNetworkTimeoutAndSslExceptions() {
        val offline = ApiErrorParser.parse(UnknownHostException("api.hdatuan.dev"))
        assertEquals(AppErrorKind.Offline, offline.kind)
        assertTrue(offline.isOffline)
        assertTrue(offline.retryable)

        val timeout = ApiErrorParser.parse(SocketTimeoutException("timeout"), isChatEndpoint = true)
        assertEquals(AppErrorKind.Timeout, timeout.kind)
        assertTrue(timeout.retryable)

        val ssl = ApiErrorParser.parse(SSLException("handshake failed"))
        assertEquals(AppErrorKind.SecurityError, ssl.kind)
        assertFalse(ssl.retryable)
    }

    @Test
    fun safeApiCallRethrowsCancellationExceptionWithoutWrapping() = runBlocking {
        try {
            ApiErrorParser.safeApiCall {
                throw CancellationException("user navigated away")
            }
            fail("Expected CancellationException")
        } catch (_: CancellationException) {
            // Expected
        } catch (other: AppException) {
            fail("CancellationException must never be wrapped as AppException: $other")
        }
    }
}
