package com.tumbil.core.bridge

import kotlinx.datetime.Instant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** One message is imported once, and the memory stays bounded. */
class BridgeDedupeTest {

    private val at = Instant.parse("2026-12-21T10:00:00Z")

    @Test
    fun `the first sighting wins`() {
        val seen = BridgeDedupe()
        assertTrue(seen.first("t1", at, "Hello"))
        assertFalse(seen.first("t1", at, "Hello"))
        assertEquals(1, seen.size())
    }

    @Test
    fun `a different body, thread or time is a new message`() {
        val seen = BridgeDedupe()
        assertTrue(seen.first("t1", at, "Hello"))
        assertTrue(seen.first("t1", at, "Hello again"))
        assertTrue(seen.first("t2", at, "Hello"))
        assertTrue(seen.first("t1", Instant.parse("2026-12-21T10:01:00Z"), "Hello"))
    }

    @Test
    fun `old messages are evicted`() {
        val seen = BridgeDedupe(limit = 1)
        assertTrue(seen.first("t1", at, "A"))
        assertTrue(seen.first("t1", at, "B"))
        assertEquals(1, seen.size())
        assertTrue(seen.first("t1", at, "A"))
    }

    @Test
    fun `clear forgets everything`() {
        val seen = BridgeDedupe()
        seen.first("t1", at, "A")
        seen.clear()
        assertEquals(0, seen.size())
        assertTrue(seen.first("t1", at, "A"))
    }

    @Test
    fun `the limit must be positive`() {
        assertThrows(IllegalArgumentException::class.java) { BridgeDedupe(limit = 0) }
    }
}
