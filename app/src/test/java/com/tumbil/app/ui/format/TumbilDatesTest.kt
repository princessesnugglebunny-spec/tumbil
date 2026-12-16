package com.tumbil.app.ui.format

import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlinx.datetime.Instant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** en-AU date formatting. */
class TumbilDatesTest {

    private val at = Instant.parse("2026-12-16T05:51:00Z")

    @Test
    fun `formats a date and a time`() {
        assertTrue(TumbilDates.date(at).contains("Dec"), TumbilDates.date(at))
        assertTrue(TumbilDates.short(at).contains("Dec"))
        val time = TumbilDates.time(at)
        assertTrue(time.contains("am") || time.contains("pm"), time)
    }

    @Test
    fun `relative time is deterministic`() {
        assertEquals("now", TumbilDates.relative(at, at))
        assertEquals("5m ago", TumbilDates.relative(at, at + 5.minutes))
        assertEquals("2h ago", TumbilDates.relative(at, at + 125.minutes))
        assertEquals(TumbilDates.date(at), TumbilDates.relative(at, at + 3.days))
    }
}
