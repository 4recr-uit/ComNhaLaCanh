package com.example.comnhalacanh.data.notebook

import com.example.comnhalacanh.data.remote.ApiClient
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.*
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.*
import org.junit.Test

class NotebookApiTest {
    @Test fun sharedContractResponsesAndRequiredFalseZeroMatchTheWire() = runTest {
        val server = MockWebServer()
        server.start(java.net.InetAddress.getByName("127.0.0.1"), 0)
        try {
            val api = ApiClient("http://127.0.0.1:${server.port}/").notebookApi
            val remote = ApiNotebookRemote(api, { "account-a-token" })
            val fixture = javaClass.classLoader!!.getResource("contracts/notebook-v1.json")!!.readText()
            val cases = NotebookJson.parseToJsonElement(fixture).jsonObject.getValue("cases").jsonArray
            for (case in cases) {
                val c = case.jsonObject
                val response = c.getValue("response")
                val status = c.getValue("status").jsonPrimitive.int
                server.enqueue(MockResponse().setResponseCode(status).setBody(response.toString()).setHeader("Content-Type", "application/json"))
                val request = c["request"]
                val reply = if (request == null) NotebookReply(remote.read()) else remote.apply(NotebookJson.decodeFromString<NotebookMutation>(request.toString()))
                val expected = if (status == 409) response.jsonObject.getValue("current") else response
                assertEquals(NotebookJson.decodeFromString<NotebookSnapshot>(expected.toString()), reply.snapshot)
                assertEquals(status == 409, reply.conflict)
                val wire = server.takeRequest()
                assertEquals("/v1/me/favorites", wire.path)
                assertEquals("Bearer account-a-token", wire.getHeader("Authorization"))
                assertEquals(c.getValue("method").jsonPrimitive.content, wire.method)
                if (request != null) assertEquals(request, NotebookJson.parseToJsonElement(wire.body.readUtf8()))
            }
        } finally { server.shutdown() }
    }

    @Test fun retryAfterSecondsAndHttpDateAreRespectedAndMissingTokenNeverSends() = runTest {
        val server = MockWebServer()
        server.start(java.net.InetAddress.getByName("127.0.0.1"), 0)
        try {
            val api = ApiClient("http://127.0.0.1:${server.port}/").notebookApi
            val remote = ApiNotebookRemote(api, { "a" }, nowMillis = { 0L })
            for ((header, expected) in listOf("42" to 42_000L, "Thu, 01 Jan 1970 00:01:00 GMT" to 60_000L)) {
                server.enqueue(MockResponse().setResponseCode(429).setHeader("Retry-After", header))
                try { remote.read(); fail("429 accepted") } catch (e: NotebookRemoteException) {
                    assertEquals(429, e.status); assertEquals(expected, e.retryAfterMillis)
                }
            }
            val count = server.requestCount
            try { ApiNotebookRemote(api, { null }).read(); fail("null token accepted") } catch (e: NotebookRemoteException) { assertEquals(401, e.status) }
            assertEquals(count, server.requestCount)
        } finally { server.shutdown() }
    }

    @Test fun malformedOrIncompleteSnapshotCannotEraseLocalBookmarks() = runTest {
        val server = MockWebServer()
        server.start(java.net.InetAddress.getByName("127.0.0.1"), 0)
        try {
            val local = NotebookLocalStore(MemoryNotebookPersistence(), listOf("mine"))
            val remote = ApiNotebookRemote(ApiClient("http://127.0.0.1:${server.port}/").notebookApi, { "a" })
            for (body in listOf("{}", """{"revision":-1,"savedIds":[]}""", """{"revision":1,"savedIds":["dish","dish"]}""", """{"revision":1}""")) {
                server.enqueue(MockResponse().setBody(body))
                assertFalse(NotebookSync(local, remote, { true }).syncOnce())
                assertEquals(listOf("mine"), local.state.value.savedIds)
                assertEquals(1, local.state.value.pending.size)
            }
        } finally { server.shutdown() }
    }
}
