package com.example.comnhalacanh.data.remote

import kotlinx.serialization.SerializationException
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Test

class ServerSentEventReaderTest {
    private fun reader(text: String, maxBytes: Long = ServerSentEventReader.MAX_STREAM_BYTES) =
        ServerSentEventReader(Buffer().writeUtf8(text), maxBytes)

    @Test
    fun parsesCrlfLinesAndOptionalSpaceAfterColon() {
        val reader = reader("event: delta\r\ndata: {\"text\":\"a\"}\r\n\r\ndata:no-space\n\n")

        assertEquals(ServerSentEvent("delta", "{\"text\":\"a\"}"), reader.next())
        assertEquals(ServerSentEvent("message", "no-space"), reader.next())
        assertNull(reader.next())
    }

    @Test
    fun joinsMultipleDataLinesWithNewline() {
        val reader = reader("event: done\ndata: line one\ndata: line two\n\n")

        assertEquals(ServerSentEvent("done", "line one\nline two"), reader.next())
        assertNull(reader.next())
    }

    @Test
    fun ignoresCommentsAndDispatchesNothingForCommentOnlyBlocks() {
        val reader = reader(": keep-alive\n\n: another comment\nevent: delta\n: inside\ndata: x\n\n")

        assertEquals(ServerSentEvent("delta", "x"), reader.next())
        assertNull(reader.next())
    }

    @Test
    fun unknownEventsAreReturnedWithTheirNameSoCallersCanIgnoreThem() {
        val reader = reader("event: ping\ndata: x\n\nid: 7\nretry: 100\nevent: delta\ndata: y\n\n")

        assertEquals(ServerSentEvent("ping", "x"), reader.next())
        assertEquals(ServerSentEvent("delta", "y"), reader.next())
        assertNull(reader.next())
    }

    @Test
    fun unfinishedEventAtEndOfStreamIsDiscarded() {
        assertNull(reader("event: delta\ndata: partial").next())
        assertNull(reader("event: delta\ndata: partial\n").next())

        val reader = reader("event: delta\ndata: complete\n\nevent: done\ndata: cut off")
        assertEquals(ServerSentEvent("delta", "complete"), reader.next())
        assertNull(reader.next())
    }

    @Test
    fun eventTypeDoesNotLeakIntoTheNextEvent() {
        val reader = reader("event: done\n\ndata: plain\n\n")

        assertEquals(ServerSentEvent("message", "plain"), reader.next())
    }

    @Test
    fun totalInputIsBounded() {
        val reader = reader("data: " + "x".repeat(200) + "\n\n", maxBytes = 100)
        try {
            reader.next()
            fail("Expected the oversized stream to be rejected")
        } catch (expected: SerializationException) {
            // expected
        }
    }
}
