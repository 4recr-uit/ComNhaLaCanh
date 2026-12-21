package com.example.comnhalacanh

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.OffsetDateTime

class AuthTimestampTest {
    @Test fun parsesServerTimestampWithNonUtcOffset() {
        val timestamp = OffsetDateTime.parse("2027-01-20T10:15:59.341443+07:00").toInstant()
        assertEquals("2027-01-20T03:15:59.341443Z", timestamp.toString())
    }
}
