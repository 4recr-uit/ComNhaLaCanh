package com.example.comnhalacanh.data.remote

import com.example.comnhalacanh.data.repository.DefaultChatRepository
import com.example.comnhalacanh.domain.model.AppError
import com.example.comnhalacanh.domain.model.AppErrorKind
import com.example.comnhalacanh.domain.model.AppException
import com.example.comnhalacanh.domain.model.ChatHistoryMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

class ChatStreamingTest {
    private val mockServers = mutableListOf<MockWebServer>()
    private val rawServers = mutableListOf<RawSseServer>()

    @After
    fun tearDown() {
        mockServers.forEach { it.shutdown() }
        rawServers.forEach { it.close() }
    }

    private fun newMockServer(): MockWebServer =
        MockWebServer().apply { start(InetAddress.getByName("127.0.0.1"), 0); mockServers += this }

    private fun repoFor(
        port: Int,
        accessToken: suspend () -> String? = { "token-a" },
        activeAccount: () -> Boolean = { true },
        onUnauthorized: suspend (String) -> Boolean = { true },
    ) = DefaultChatRepository(
        ApiClient("http://127.0.0.1:$port/").chatApi,
        accessToken = accessToken,
        activeAccount = activeAccount,
        onUnauthorized = onUnauthorized,
    )

    private fun sseResponse(body: String): MockResponse =
        MockResponse().setHeader("Content-Type", "text/event-stream; charset=utf-8").setBody(body)

    private suspend fun failure(kind: AppErrorKind, block: suspend () -> Unit): AppError {
        try {
            block()
            fail("Expected $kind")
        } catch (e: AppException) {
            assertEquals(kind, e.error.kind)
            return e.error
        }
        error("Expected failure")
    }

    @Test
    fun deltasAccumulateAndDoneReplacesThem() = runBlocking {
        val server = newMockServer()
        server.enqueue(
            sseResponse(
                "event: delta\ndata: {\"text\":\"Hôm \"}\n\n" +
                    "event: delta\ndata: {\"text\":\"nay\"}\n\n" +
                    "event: done\ndata: {\"turnId\":\"t-1\",\"reply\":\"Hôm nay nấu canh chua.\",\"recipes\":[]}\n\n",
            ),
        )
        val seen = mutableListOf<String>()

        val reply = repoFor(server.port).streamMessage("t-1", "Hôm nay nấu gì?", onText = { seen += it })

        assertEquals(listOf("Hôm ", "Hôm nay"), seen)
        assertEquals("t-1", reply.turnId)
        assertEquals("Hôm nay nấu canh chua.", reply.reply)
    }

    @Test
    fun streamRequestHasAcceptBearerAndTheSameBodyAsSendMessage() = runBlocking {
        val server = newMockServer()
        val repo = repoFor(server.port)
        val history = listOf(ChatHistoryMessage("user", "Hôm qua ăn gì?"), ChatHistoryMessage("assistant", "Canh chua."))

        server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody("""{"turnId":"t-1","reply":"ok"}"""))
        repo.sendMessage("t-1", "Hôm nay nấu gì?", recipeId = "canh-chua", servings = 2, history = history)
        val plain = server.takeRequest()

        server.enqueue(sseResponse("event: done\ndata: {\"turnId\":\"t-1\",\"reply\":\"ok\"}\n\n"))
        repo.streamMessage("t-1", "Hôm nay nấu gì?", recipeId = "canh-chua", servings = 2, history = history, onText = {})
        val streamed = server.takeRequest()

        assertEquals("POST", streamed.method)
        assertEquals("/v1/chat", streamed.path)
        assertEquals("text/event-stream", streamed.getHeader("Accept"))
        assertEquals("Bearer token-a", streamed.getHeader("Authorization"))
        assertEquals(plain.body.readUtf8(), streamed.body.readUtf8())
    }

    @Test
    fun textIsDeliveredBeforeTheServerFinishesTheStream() = runBlocking {
        val clientGotText = CountDownLatch(1)
        val serverWaitedForClient = AtomicBoolean(false)
        val server = RawSseServer { out, _ ->
            out.send(RAW_SSE_HEAD + "event: delta\ndata: {\"text\":\"Hôm \"}\n\n")
            // Hold back the end of the stream until the client has already received the first delta.
            serverWaitedForClient.set(clientGotText.await(10, TimeUnit.SECONDS))
            out.send("event: done\ndata: {\"turnId\":\"t-1\",\"reply\":\"Hôm nay\"}\n\n")
        }
        rawServers += server
        val seen = mutableListOf<String>()

        val reply = repoFor(server.port).streamMessage("t-1", "q", onText = { seen += it; clientGotText.countDown() })

        assertTrue("client did not receive text before the server finished", serverWaitedForClient.get())
        assertEquals(listOf("Hôm "), seen)
        assertEquals("Hôm nay", reply.reply)
    }

    @Test
    fun oldBackendJsonAnswerIsAcceptedWithoutStreaming() = runBlocking {
        val server = newMockServer()
        server.enqueue(
            MockResponse().setHeader("Content-Type", "application/json; charset=utf-8")
                .setBody("""{"turnId":"t-1","reply":"Canh chua."}"""),
        )
        val seen = mutableListOf<String>()

        val reply = repoFor(server.port).streamMessage("t-1", "q", onText = { seen += it })

        assertEquals("Canh chua.", reply.reply)
        assertTrue(seen.isEmpty())
    }

    @Test
    fun http401InvokesOnUnauthorizedOnce() = runBlocking {
        val server = newMockServer()
        server.enqueue(
            MockResponse().setResponseCode(401)
                .setBody("""{"error":{"code":"UNAUTHENTICATED","message":"Expired","retryable":false}}"""),
        )
        val rejected = mutableListOf<String>()

        failure(AppErrorKind.Unauthenticated) {
            repoFor(server.port, onUnauthorized = { rejected += it; true }).streamMessage("t-1", "q", onText = {})
        }

        assertEquals(listOf("token-a"), rejected)
    }

    @Test
    fun http503AndErrorEventWithServiceUnavailableBothMeanAiServiceUnavailable() = runBlocking {
        val server = newMockServer()
        server.enqueue(
            MockResponse().setResponseCode(503)
                .setBody("""{"error":{"code":"SERVICE_UNAVAILABLE","message":"Bếp AI tạm gián đoạn.","retryable":true}}"""),
        )
        server.enqueue(
            sseResponse(
                "event: delta\ndata: {\"text\":\"Bắt đầu\"}\n\n" +
                    "event: error\ndata: {\"error\":{\"code\":\"SERVICE_UNAVAILABLE\",\"message\":\"Bếp AI tạm gián đoạn.\",\"retryable\":true,\"requestId\":\"req-1\"}}\n\n",
            ),
        )
        val repo = repoFor(server.port)

        val fromHttp = failure(AppErrorKind.AiServiceUnavailable) { repo.streamMessage("t-1", "q", onText = {}) }
        assertTrue(fromHttp.retryable)

        val fromEvent = failure(AppErrorKind.AiServiceUnavailable) { repo.streamMessage("t-2", "q", onText = {}) }
        assertTrue(fromEvent.retryable)
        assertEquals("req-1", fromEvent.requestId)
    }

    @Test
    fun errorEventWithUnauthenticatedInvokesOnUnauthorizedLikeHttp401() = runBlocking {
        val server = newMockServer()
        server.enqueue(
            sseResponse("event: error\ndata: {\"error\":{\"code\":\"UNAUTHENTICATED\",\"message\":\"Expired\",\"retryable\":false}}\n\n"),
        )
        val rejected = mutableListOf<String>()

        failure(AppErrorKind.Unauthenticated) {
            repoFor(server.port, onUnauthorized = { rejected += it; true }).streamMessage("t-1", "q", onText = {})
        }

        assertEquals(listOf("token-a"), rejected)
    }

    @Test
    fun streamEndingWithoutDoneOrErrorIsRetryableNetworkFailure() = runBlocking {
        val server = newMockServer()
        server.enqueue(sseResponse("event: delta\ndata: {\"text\":\"half\"}\n\n"))
        val seen = mutableListOf<String>()

        val error = failure(AppErrorKind.Offline) { repoFor(server.port).streamMessage("t-1", "q", onText = { seen += it }) }

        assertEquals(listOf("half"), seen)
        assertEquals("NETWORK_ERROR", error.code)
        assertTrue(error.retryable)
    }

    @Test
    fun malformedDeltaJsonIsMalformedResponse() = runBlocking {
        val server = newMockServer()
        server.enqueue(sseResponse("event: delta\ndata: {bad-json\n\n"))

        val error = failure(AppErrorKind.MalformedResponse) { repoFor(server.port).streamMessage("t-1", "q", onText = {}) }

        assertTrue(error.retryable)
    }

    @Test
    fun accountSwitchDuringStreamStopsTextAndIsNotTreatedAsUnauthorized() = runBlocking {
        val server = newMockServer()
        server.enqueue(
            sseResponse(
                "event: delta\ndata: {\"text\":\"a\"}\n\n" +
                    "event: delta\ndata: {\"text\":\"b\"}\n\n" +
                    "event: done\ndata: {\"turnId\":\"t-1\",\"reply\":\"ab\"}\n\n",
            ),
        )
        var active = true
        var unauthorized = 0
        val seen = mutableListOf<String>()
        val repo = repoFor(server.port, activeAccount = { active }, onUnauthorized = { unauthorized++; true })

        failure(AppErrorKind.Unauthenticated) {
            repo.streamMessage("t-1", "q", onText = { seen += it; active = false })
        }

        assertEquals(listOf("a"), seen)
        assertEquals(0, unauthorized)
    }

    @Test
    fun cancellingWhileTheReadIsBlockedEndsPromptlyWithoutRetrying() = runBlocking {
        // Repeated because a watcher that is not yet running when the cancel arrives would miss it.
        repeat(50) {
            val firstDelta = CompletableDeferred<Unit>()
            val server = RawSseServer { out, input ->
                out.send(RAW_SSE_HEAD + "event: delta\ndata: {\"text\":\"Hôm \"}\n\n")
                // Never finish the stream: the client must cancel this blocked read. read() returns -1 once it disconnects.
                input.read()
            }
            rawServers += server
            val repo = repoFor(server.port)
            var thrown: Throwable? = null

            val job = launch(Dispatchers.Default) {
                try {
                    repo.streamMessage("t-1", "q", onText = { firstDelta.complete(Unit) })
                } catch (e: Throwable) {
                    thrown = e
                }
            }
            withTimeout(10_000) { firstDelta.await() }
            withTimeout(5_000) { job.cancelAndJoin() }

            assertTrue("expected CancellationException but got $thrown", thrown is CancellationException)
            assertEquals(1, server.requests.get())
        }
    }
}

private const val RAW_SSE_HEAD =
    "HTTP/1.1 200 OK\r\nContent-Type: text/event-stream; charset=utf-8\r\nConnection: close\r\n\r\n"

private fun OutputStream.send(text: String) {
    write(text.toByteArray(Charsets.UTF_8))
    flush()
}

/** Reads the request head and body so the client never sees a reset, then hands the socket streams to [handler]. */
private class RawSseServer(private val handler: (OutputStream, InputStream) -> Unit) : AutoCloseable {
    private val serverSocket = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
    val port: Int = serverSocket.localPort
    val requests = AtomicInteger()

    init {
        thread(isDaemon = true, name = "raw-sse-accept") {
            while (!serverSocket.isClosed) {
                val socket = try {
                    serverSocket.accept()
                } catch (e: IOException) {
                    return@thread
                }
                requests.incrementAndGet()
                thread(isDaemon = true, name = "raw-sse-connection") {
                    socket.use { s ->
                        try {
                            s.getInputStream().consumeRequest()
                            handler(s.getOutputStream(), s.getInputStream())
                        } catch (_: IOException) {
                            // The client went away (cancelled); nothing more to serve.
                        }
                    }
                }
            }
        }
    }

    override fun close() = serverSocket.close()
}

private fun InputStream.consumeRequest() {
    val head = StringBuilder()
    while (!head.endsWith("\r\n\r\n")) {
        val b = read()
        if (b < 0) return
        head.append(b.toChar())
    }
    val length = Regex("(?im)^content-length:\\s*(\\d+)").find(head)?.groupValues?.get(1)?.toInt() ?: 0
    readNBytes(length)
}
