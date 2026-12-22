package com.example.comnhalacanh.data.remote

import kotlinx.serialization.SerializationException
import okio.BufferedSource

/** One dispatched server-sent event. [event] is "message" when the server sent no `event` field. */
internal data class ServerSentEvent(val event: String, val data: String)

/**
 * Minimal `text/event-stream` reader: LF and CRLF line endings, `:` comment lines, `event` and
 * multi-line `data` fields (joined with \n), one optional space after the colon. Other fields are ignored.
 * An event is dispatched only by a blank line; an unfinished event at end of stream is discarded.
 * The whole input is capped at [maxBytes] so a misbehaving server cannot exhaust memory.
 * Not thread-safe.
 */
internal class ServerSentEventReader(
    private val source: BufferedSource,
    private val maxBytes: Long = MAX_STREAM_BYTES,
) {
    private var consumed = 0L

    /** Returns the next dispatched event, or null at end of stream. */
    fun next(): ServerSentEvent? {
        var eventName = ""
        val data = StringBuilder()
        var hasData = false
        while (true) {
            val line = readLine() ?: return null
            when {
                line.isEmpty() -> {
                    if (hasData) return ServerSentEvent(eventName.ifEmpty { "message" }, data.toString())
                    eventName = ""
                }
                line.startsWith(":") -> Unit
                else -> {
                    val colon = line.indexOf(':')
                    val field = if (colon < 0) line else line.substring(0, colon)
                    var value = if (colon < 0) "" else line.substring(colon + 1)
                    if (value.startsWith(" ")) value = value.substring(1)
                    when (field) {
                        "event" -> eventName = value
                        "data" -> {
                            if (hasData) data.append('\n')
                            data.append(value)
                            hasData = true
                        }
                    }
                }
            }
        }
    }

    /** Reads one line without its terminator, or returns null at end of stream (a partial line is dropped). */
    private fun readLine(): String? {
        val buffer = source.buffer
        var scanned = 0L
        while (true) {
            val newline = buffer.indexOf(LF, scanned)
            if (newline >= 0) {
                consumed += newline + 1
                if (consumed > maxBytes) throw SerializationException("Chat stream exceeds $maxBytes bytes")
                val line = buffer.readUtf8(newline)
                buffer.skip(1)
                return line.removeSuffix("\r")
            }
            if (consumed + buffer.size > maxBytes) throw SerializationException("Chat stream exceeds $maxBytes bytes")
            scanned = buffer.size
            if (!source.request(scanned + 1)) return null
        }
    }

    companion object {
        const val MAX_STREAM_BYTES: Long = 1L shl 20
    }
}

private const val LF: Byte = 10
