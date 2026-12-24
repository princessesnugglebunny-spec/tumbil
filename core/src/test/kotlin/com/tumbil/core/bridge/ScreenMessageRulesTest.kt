package com.tumbil.core.bridge

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Foreground accessibility capture into bridge events. */
class ScreenMessageRulesTest {

    @Test
    fun `captures message lines and drops chrome`() {
        val screen = """
            Sam Buyer
            12:34
            Hi, is the fridge still available?
            TUE AT 11:18 PM
            Can you do $300 cash?
            Message
        """.trimIndent()
        val lines = ScreenMessageRules.capture(
            screenText = screen,
            threadTitle = "Sam Buyer",
            now = kotlinx.datetime.Instant.parse("2026-12-24T00:00:00Z"),
        )
        val events = lines.map { BridgeCodec.decode(it) as ChatMessageEvent }
        assertEquals(2, events.size)
        assertTrue(events.any { it.body == "Hi, is the fridge still available?" })
        assertTrue(events.any { it.body == "Can you do $300 cash?" })
        assertTrue(events.all { it.threadTitle == "Sam Buyer" && it.marketplace })
    }

    @Test
    fun `a personal chat is never captured`() {
        val screen = """
            Trent Pinion-moors
            sup, double tap to see sent/receive date and time
            what ya doing?, double tap to see sent/receive date and time
            Message
        """.trimIndent()
        assertEquals(
            0,
            ScreenMessageRules.capture(
                screenText = screen,
                threadTitle = "Trent Pinion-moors",
                now = kotlinx.datetime.Instant.parse("2026-12-24T00:00:00Z"),
            ).size,
        )
    }

    @Test
    fun `empty title captures nothing`() {
        assertEquals(
            0,
            ScreenMessageRules.capture("hello", "", now = kotlinx.datetime.Instant.parse("2026-12-24T00:00:00Z")).size,
        )
    }
}
