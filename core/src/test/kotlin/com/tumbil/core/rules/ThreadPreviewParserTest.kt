package com.tumbil.core.rules

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/** Messenger thread-row parsing. */
class ThreadPreviewParserTest {

    @Test
    fun `parses sender and longest line`() {
        val preview = ThreadPreviewParser.parse("Sam\nHello there\n\u00b7 2h")
        assertEquals(ThreadPreview("Sam", "Hello there"), preview)
    }

    @Test
    fun `drops time and unread markers`() {
        val preview = ThreadPreviewParser.parse("Sam\n12\nIs the washer still available?\nYesterday")
        assertEquals("Is the washer still available?", preview!!.lastMessage)
    }

    @Test
    fun `returns null without a message`() {
        assertNull(ThreadPreviewParser.parse("Sam\n\u00b7 2h"))
        assertNull(ThreadPreviewParser.parse(""))
        assertNull(ThreadPreviewParser.parse("Sam"))
    }

    @Test
    fun `rejects absurd rows`() {
        assertNull(ThreadPreviewParser.parse("${"N".repeat(100)}\nHello"))
    }
}
