package com.example.comnhalacanh.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class HomeGreetingTest {
    @Test fun dayPartBoundaries() {
        assertEquals(DayPart.Evening, dayPartAt(LocalTime.of(0, 0)))
        assertEquals(DayPart.Evening, dayPartAt(LocalTime.of(4, 59)))
        assertEquals(DayPart.Morning, dayPartAt(LocalTime.of(5, 0)))
        assertEquals(DayPart.Morning, dayPartAt(LocalTime.of(10, 59)))
        assertEquals(DayPart.Noon, dayPartAt(LocalTime.of(11, 0)))
        assertEquals(DayPart.Noon, dayPartAt(LocalTime.of(12, 59)))
        assertEquals(DayPart.Afternoon, dayPartAt(LocalTime.of(13, 0)))
        assertEquals(DayPart.Afternoon, dayPartAt(LocalTime.of(17, 59)))
        assertEquals(DayPart.Evening, dayPartAt(LocalTime.of(18, 0)))
        assertEquals(DayPart.Evening, dayPartAt(LocalTime.of(23, 59)))
    }

    @Test fun questionIndexStaysInRange() {
        val start = LocalDate.of(2020, 1, 1)
        for (offset in 0L until 400L) {
            val index = questionIndex(start.plusDays(offset), 4)
            assertTrue("index $index out of range", index in 0 until 4)
        }
    }

    @Test fun questionIndexIsStableForSameDate() {
        val date = LocalDate.of(2026, 12, 24)
        assertEquals(questionIndex(date, 4), questionIndex(date, 4))
    }

    @Test fun questionIndexChangesOnConsecutiveDays() {
        val date = LocalDate.of(2026, 12, 24)
        assertNotEquals(questionIndex(date, 4), questionIndex(date.plusDays(1), 4))
    }

    @Test fun questionIndexWorksBeforeEpoch() {
        val date = LocalDate.of(1960, 6, 15)
        val index = questionIndex(date, 4)
        assertTrue(index in 0 until 4)
        assertEquals(index, questionIndex(date, 4))
        assertNotEquals(questionIndex(date, 4), questionIndex(date.plusDays(1), 4))
    }
}
