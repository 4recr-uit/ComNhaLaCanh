package com.example.comnhalacanh.data.auth

import com.example.comnhalacanh.data.network.*
import com.example.comnhalacanh.ui.auth.*
import com.squareup.moshi.Types
import kotlinx.coroutines.*
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.util.concurrent.TimeUnit
import java.net.InetAddress

class AuthContractTest {
    private lateinit var server: MockWebServer
    private lateinit var repository: AuthRepository
    private val mapAdapter = ApiClient.moshi.adapter<Map<String, Any?>>(Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java))
    private val accessToken = "A".repeat(43)
    private val refreshToken = "AQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQE"

    @Before fun start() {
        server = MockWebServer().also { it.start(InetAddress.getByAddress("localhost", byteArrayOf(127, 0, 0, 1)), 0) }
        repository = RemoteAuthRepository(ApiClient.auth(localUrl(), allowLocalHttp = true))
    }
    @After fun stop() { server.shutdown() }
    private fun localUrl(): String = "http://127.0.0.1:${server.port}/"

    @Suppress("UNCHECKED_CAST")
    private fun fixtures(name: String): List<Map<String, Any?>> {
        val text = requireNotNull(javaClass.classLoader?.getResource("contracts/$name")).readText()
        return requireNotNull(mapAdapter.fromJson(text))["cases"] as List<Map<String, Any?>>
    }

    @Test fun sharedRequestsResponsesAndHeadersMatchTheGoContract() = runBlocking {
        for (case in fixtures("auth-v1.json").filter { it["operation"] != "login_invalid" }) {
            val status = (case["status"] as Double).toInt()
            @Suppress("UNCHECKED_CAST") val body = case["response"] as Map<String, Any?>?
            val response = MockResponse().setResponseCode(status)
            if (body != null) response.setHeader("Content-Type", "application/json").setBody(mapAdapter.toJson(body))
            server.enqueue(response)
            @Suppress("UNCHECKED_CAST") val input = case["request"] as Map<String, String>?
            val result = when (case["operation"]) {
                "google_challenge" -> repository.googleChallenge()
                "google_login" -> repository.googleLogin(input!!.getValue("idToken"), input.getValue("challengeId"))
                "register", "register_conflict" -> repository.register(input!!.getValue("displayName"), input.getValue("email"), input.getValue("password"))
                "login" -> repository.login(input!!.getValue("email"), input.getValue("password"))
                "refresh" -> repository.refresh(refreshToken)
                "logout" -> repository.logout(refreshToken)
                "me" -> repository.me(accessToken)
                else -> error("Unknown contract operation")
            }
            if (case["operation"] == "register_conflict") {
                assertTrue("${case["operation"]} did not return failure", result is AuthResult.Failure)
                assertEquals(409, (result as AuthResult.Failure).error.httpStatus)
            } else {
                assertTrue("${case["operation"]} failed", result is AuthResult.Success)
            }
            val request = requireNotNull(server.takeRequest(3, TimeUnit.SECONDS))
            assertEquals(case["path"], request.path)
            assertEquals(case["method"], request.method)
            if (input != null) assertEquals(input, mapAdapter.fromJson(request.body.readUtf8()))
            assertEquals(if (case["operation"] == "me") "Bearer $accessToken" else null, request.getHeader("Authorization"))
            if (result is AuthResult.Success && result.value is LoginSession) {
                val session = result.value as LoginSession
                assertEquals("Nguyễn An", session.user.displayName)
                assertEquals(refreshToken, session.tokens.refreshToken)
            }
        }
    }

    @Test fun loginAcceptsRefreshExpiryWithNonUtcOffset() = runBlocking {
        val fixture = fixtures("auth-v1.json").first { it["operation"] == "login" }
        @Suppress("UNCHECKED_CAST")
        val response = (fixture["response"] as Map<String, Any?>).toMutableMap()
        response["refreshExpiresAt"] = "2027-01-20T10:15:59.341443+07:00"
        server.enqueue(MockResponse().setResponseCode(200).setHeader("Content-Type", "application/json").setBody(mapAdapter.toJson(response)))
        @Suppress("UNCHECKED_CAST")
        val input = fixture["request"] as Map<String, String>
        assertTrue(repository.login(input.getValue("email"), input.getValue("password")) is AuthResult.Success)
    }
    @Test fun passwordRecoveryCallsExpectedEndpoints() = runBlocking {
        val remote = repository as RemoteAuthRepository
        server.enqueue(MockResponse().setResponseCode(204))
        assertTrue(remote.forgotPassword(" an@example.com ") is AuthResult.Success)
        val forgot = requireNotNull(server.takeRequest(3, TimeUnit.SECONDS))
        assertEquals("/v1/auth/forgot-password", forgot.path)
        assertEquals(mapOf("email" to "an@example.com"), mapAdapter.fromJson(forgot.body.readUtf8()))
        server.enqueue(MockResponse().setResponseCode(204))
        assertTrue(remote.resetPassword(accessToken, "a sufficiently long password") is AuthResult.Success)
        val reset = requireNotNull(server.takeRequest(3, TimeUnit.SECONDS))
        assertEquals("/v1/auth/reset-password", reset.path)
        assertEquals(mapOf("token" to accessToken, "password" to "a sufficiently long password"), mapAdapter.fromJson(reset.body.readUtf8()))
        assertTrue(remote.resetPassword("bad", "short") is AuthResult.Failure)
    }
    @Test fun validationPolicyMatchesSharedUnicodeAndEmailCases() {
        for (case in fixtures("auth-policy.json")) {
            val name = case["displayName"] as String
            val email = case["email"] as String
            val password = case["password"] as String
            for ((mode, expected) in listOf(AuthMode.Register to "registerErrors", AuthMode.Login to "loginErrors")) {
                val actual = validateAuthForm(mode, name, email, password, password).keys.filter { it != AuthField.Confirmation }.map {
                    when (it) { AuthField.Name -> "displayName"; AuthField.Email -> "email"; AuthField.Password -> "password"; AuthField.Confirmation -> "confirmation" }
                }.sorted()
                @Suppress("UNCHECKED_CAST") val errors = case[expected] as List<String>
                assertEquals("${case["name"]}: $mode", errors.sorted(), actual)
            }
            assertEquals(case["normalizedEmail"], AuthPolicy.normalizeEmail(email))
        }
    }

    @Test fun errorsKeepFieldErrorsRetryAfterAndRequestIdWithoutExposingRawBody() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(400).setBody("""{"error":{"code":"INVALID_INPUT","message":"Invalid","retryable":false,"fieldErrors":{"email":"Không hợp lệ","internal":"secret"},"requestId":"req-1"}}"""))
        val bad = repository.login("an@example.com", "old") as AuthResult.Failure
        assertEquals(mapOf("email" to "Không hợp lệ"), bad.error.fieldErrors)
        assertEquals("req-1", bad.error.requestId)
        assertFalse(bad.error.retryable)
        server.enqueue(MockResponse().setResponseCode(429).setHeader("Retry-After", "60").setHeader("X-Request-Id", "req-2")
            .setBody("""{"error":{"code":"RATE_LIMITED","message":"Wait","retryable":true}}"""))
        val limited = repository.login("an@example.com", "old") as AuthResult.Failure
        assertEquals(AuthFailureKind.RateLimited, limited.error.kind)
        assertEquals(60L, limited.error.retryAfterSeconds)
        assertEquals("req-2", limited.error.requestId)
        assertEquals(2, server.requestCount)
    }

    @Test fun malformedOrIncompleteSuccessNeverCreatesASession() = runBlocking {
        for (body in listOf("{}", "{", "null", """{"user":null}""")) {
            server.enqueue(MockResponse().setResponseCode(200).setBody(body))
            val result = repository.login("an@example.com", "old") as AuthResult.Failure
            assertEquals(AuthFailureKind.InvalidResponse, result.error.kind)
        }
    }

    @Test fun unknownOrOversizedErrorsStillUseHttpStatus() = runBlocking {
        for ((status, body, kind) in listOf(
            Triple(401, "<html>Unauthorized</html>", AuthFailureKind.Unauthenticated),
            Triple(403, "{}", AuthFailureKind.Forbidden),
            Triple(503, "x".repeat(20_000), AuthFailureKind.Unavailable),
        )) {
            server.enqueue(MockResponse().setResponseCode(status).setBody(body))
            val result = repository.login("an@example.com", "old") as AuthResult.Failure
            assertEquals(kind, result.error.kind)
        }
    }

    @Test fun redirectDoesNotForwardCredentialsOrReplayRequest() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(307).setHeader("Location", server.url("/unexpected")))
        val result = repository.login("an@example.com", "old") as AuthResult.Failure
        assertEquals(AuthFailureKind.Unknown, result.error.kind)
        assertEquals(1, server.requestCount)
    }

    @Test fun timeoutDoesNotRetryCredentialPost() = runBlocking {
        val client = OkHttpClient.Builder().readTimeout(100, TimeUnit.MILLISECONDS).callTimeout(1, TimeUnit.SECONDS).build()
        val repo = RemoteAuthRepository(ApiClient.auth(localUrl(), true, client))
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
        val result = repo.login("an@example.com", "old") as AuthResult.Failure
        assertEquals(AuthFailureKind.Timeout, result.error.kind)
        assertEquals(1, server.requestCount)
    }

    @Test fun retryAfterZeroDoesNotReplayCredentialPost() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(503).setHeader("Retry-After", "0"))
        server.enqueue(MockResponse().setResponseCode(401))
        val result = repository.login("an@example.com", "old") as AuthResult.Failure
        assertEquals(AuthFailureKind.Unavailable, result.error.kind)
        assertEquals(1, server.requestCount)
    }

    @Test fun coroutineCancellationIsPropagated() = runBlocking {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
        val task = async { repository.login("an@example.com", "old") }
        withContext(Dispatchers.IO) { assertNotNull(server.takeRequest(3, TimeUnit.SECONDS)) }
        task.cancelAndJoin()
        assertTrue(task.isCancelled)
        assertEquals(1, server.requestCount)
    }

    @Test fun localValidationDoesNotSendInvalidInputOrHeaderInjection() = runBlocking {
        assertTrue(repository.me("token\r\nInjected: value") is AuthResult.Failure)
        assertTrue(repository.me("B".repeat(43)) is AuthResult.Failure)
        assertTrue(repository.register("An", "an@example.com", "short") is AuthResult.Failure)
        assertTrue(repository.login("bad@email", "valid") is AuthResult.Failure)
        assertEquals(0, server.requestCount)
    }

    @Test fun baseUrlRequiresSecureConfiguredOrigin() {
        for (url in listOf("", "http://example.com/", "https://user:secret@example.com/", "https://example.com/?secret=x")) {
            assertThrows(IllegalArgumentException::class.java) { ApiClient.auth(url, allowLocalHttp = false) }
        }
        assertThrows(IllegalArgumentException::class.java) { ApiClient.auth(server.url("/").toString(), allowLocalHttp = false) }
    }

    @Test fun secretBearingObjectsDoNotIncludeSecretsInToString() {
        val secret = "do-not-print-this-secret"
        for (value in listOf(LoginRequest("an@example.com",secret), RegisterRequest("An","an@example.com",secret),
            RefreshRequest(secret), SessionTokens(secret,900,secret,"date"))) {
            assertFalse(value.toString().contains(secret))
        }
    }
}
