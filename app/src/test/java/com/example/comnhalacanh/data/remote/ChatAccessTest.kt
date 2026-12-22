package com.example.comnhalacanh.data.remote

import com.example.comnhalacanh.data.repository.DefaultChatRepository
import com.example.comnhalacanh.domain.model.*
import com.example.comnhalacanh.data.remote.dto.*
import kotlinx.coroutines.*
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.*
import org.junit.Test
import retrofit2.Call
import java.util.concurrent.TimeUnit

class ChatAccessTest {
    private suspend fun failure(kind: AppErrorKind, block: suspend () -> Unit): AppError {
        try { block(); fail("Expected $kind") } catch (e: AppException) {
            assertEquals(kind, e.error.kind)
            return e.error
        }
        error("Expected failure")
    }

    @Test fun guestAndInactiveAccountCannotIssueChatRequests() = runBlocking {
        val server = MockWebServer().apply { start(java.net.InetAddress.getByName("127.0.0.1"), 0) }
        try {
            val api = ApiClient("http://127.0.0.1:${server.port}/").chatApi
            failure(AppErrorKind.Unauthenticated) { DefaultChatRepository(api).sendMessage("t", "question") }
            var tokensRequested = 0
            val repo = DefaultChatRepository(api, accessToken = { tokensRequested++; "token-a" }, activeAccount = { false })
            failure(AppErrorKind.Unauthenticated) { repo.sendMessage("t", "question") }
            assertEquals(0, tokensRequested)
            assertEquals(0, server.requestCount)
        } finally { server.shutdown() }
    }

    @Test fun eachChatObtainsCurrentBearerAndPublicRequestsNeverReceiveIt() = runBlocking {
        val server = MockWebServer().apply { start(java.net.InetAddress.getByName("127.0.0.1"), 0) }
        try {
            val client = ApiClient("http://127.0.0.1:${server.port}/")
            var token = "token-a"
            val repo = DefaultChatRepository(client.chatApi, accessToken = { token })
            for (index in 1..2) {
                server.enqueue(MockResponse().setBody("""{"turnId":"$index","reply":"answer"}"""))
                repo.sendMessage("$index", "question")
                val request = server.takeRequest(3, TimeUnit.SECONDS)!!
                assertEquals("/v1/chat", request.path)
                assertEquals("Bearer $token", request.getHeader("Authorization"))
                token = "token-b"
            }
            server.enqueue(MockResponse().setBody("""{"status":"ok"}"""))
            client.kitchenApi.getHealth()
            assertNull(server.takeRequest(3, TimeUnit.SECONDS)!!.getHeader("Authorization"))
        } finally { server.shutdown() }
    }

    @Test fun rejectedSessionNotifiesOnceWithoutAutomaticallyResendingQuestion() = runBlocking {
        val server = MockWebServer().apply { start(java.net.InetAddress.getByName("127.0.0.1"), 0) }
        try {
            val rejected = mutableListOf<String>()
            val repo = DefaultChatRepository(ApiClient("http://127.0.0.1:${server.port}/").chatApi,
                accessToken = { "token-a" }, onUnauthorized = { rejected += it; true })
            for ((status, kind) in listOf(401 to AppErrorKind.Unauthenticated, 403 to AppErrorKind.Forbidden, 503 to AppErrorKind.AiServiceUnavailable)) {
                server.enqueue(MockResponse().setResponseCode(status).setBody("""{"error":{"code":"${if (status == 503) "SERVICE_UNAVAILABLE" else "UNAUTHENTICATED"}","message":"Unavailable","retryable":false}}"""))
                failure(kind) { repo.sendMessage("t", "question") }
            }
            assertEquals(listOf("token-a", "token-a"), rejected)
            assertEquals(3, server.requestCount)
        } finally { server.shutdown() }
    }

    @Test fun redirectsAreNotFollowedAndCredentialsCannotBeForwarded() = runBlocking {
        val server = MockWebServer().apply { start(java.net.InetAddress.getByName("127.0.0.1"), 0) }
        val target = MockWebServer().apply { start(java.net.InetAddress.getByName("127.0.0.1"), 0) }
        try {
            server.enqueue(MockResponse().setResponseCode(307).setHeader("Location", "http://127.0.0.1:${target.port}/v1/chat"))
            val repo = DefaultChatRepository(ApiClient("http://127.0.0.1:${server.port}/").chatApi, accessToken = { "token-a" })
            failure(AppErrorKind.Unknown) { repo.sendMessage("t", "question") }
            assertEquals(1, server.requestCount)
            assertEquals(0, target.requestCount)
        } finally { server.shutdown(); target.shutdown() }
    }

    @Test fun offlineTokenFailureDoesNotBecomeLoginRequiredOrSendContent() = runTest {
        var calls = 0
        val api = object : ChatApi {
            override suspend fun sendChat(request: ChatRequestDto, authorization: String): ChatResponseDto { calls++; error("Must not call HTTP") }
            override fun streamChat(request: ChatRequestDto, authorization: String): Call<ResponseBody> { calls++; error("Must not call HTTP") }
        }
        val repo = DefaultChatRepository(api, accessToken = { throw AppException(AppError(
            AppErrorKind.Offline, code = "OFFLINE", userMessage = "Offline", isOffline = true,
        )) })
        failure(AppErrorKind.Offline) { repo.sendMessage("t", "question") }
        assertEquals(0, calls)
    }

    @Test fun accountSwitchDuringTokenAcquisitionPreventsHttpRequest() = runTest {
        var active = true
        var calls = 0
        val api = object : ChatApi {
            override suspend fun sendChat(request: ChatRequestDto, authorization: String): ChatResponseDto { calls++; error("Must not call HTTP") }
            override fun streamChat(request: ChatRequestDto, authorization: String): Call<ResponseBody> { calls++; error("Must not call HTTP") }
        }
        val repo = DefaultChatRepository(api, accessToken = { active = false; "old-token" }, activeAccount = { active })
        failure(AppErrorKind.Unauthenticated) { repo.sendMessage("t", "question") }
        assertEquals(0, calls)
    }

    @Test fun responseAfterAccountSwitchIsDiscarded() = runTest {
        var active = true
        val started = CompletableDeferred<Unit>()
        val response = CompletableDeferred<ChatResponseDto>()
        val api = object : ChatApi {
            override suspend fun sendChat(request: ChatRequestDto, authorization: String): ChatResponseDto {
                started.complete(Unit)
                return response.await()
            }
            override fun streamChat(request: ChatRequestDto, authorization: String): Call<ResponseBody> = error("Not used")
        }
        val repo = DefaultChatRepository(api, accessToken = { "token-a" }, activeAccount = { active })
        val result = async { failure(AppErrorKind.Unauthenticated) { repo.sendMessage("t", "question") } }
        started.await()
        active = false
        response.complete(ChatResponseDto("t", "private old answer"))
        result.await()
    }

    @Test fun canceledRequestCannotPublishLateResponseEvenIfTransportIgnoresCancellation() = runTest {
        val started = CompletableDeferred<Unit>()
        val response = CompletableDeferred<ChatResponseDto>()
        val api = object : ChatApi {
            override suspend fun sendChat(request: ChatRequestDto, authorization: String): ChatResponseDto {
                started.complete(Unit)
                return withContext(NonCancellable) { response.await() }
            }
            override fun streamChat(request: ChatRequestDto, authorization: String): Call<ResponseBody> = error("Not used")
        }
        val repo = DefaultChatRepository(api, accessToken = { "token-a" })
        var delivered = false
        val request = launch { repo.sendMessage("t", "question"); delivered = true }
        started.await()
        request.cancel()
        response.complete(ChatResponseDto("t", "private answer"))
        request.join()
        assertFalse(delivered)
        assertTrue(request.isCancelled)
    }

    @Test fun late401ForAnAlreadyRotatedTokenDoesNotAskHealthyAccountToLogin() = runBlocking {
        val server = MockWebServer().apply { start(java.net.InetAddress.getByName("127.0.0.1"), 0) }
        try {
            server.enqueue(MockResponse().setResponseCode(401).setBody("""{"error":{"code":"UNAUTHENTICATED","message":"Expired"}}"""))
            val repo = DefaultChatRepository(ApiClient("http://127.0.0.1:${server.port}/").chatApi,
                accessToken = { "old-token" }, onUnauthorized = { false })
            val error = failure(AppErrorKind.ServiceUnavailable) { repo.sendMessage("t", "question") }
            assertEquals("SESSION_CHANGED", error.code)
            assertTrue(error.retryable)
            assertEquals(1, server.requestCount)
        } finally { server.shutdown() }
    }
}
