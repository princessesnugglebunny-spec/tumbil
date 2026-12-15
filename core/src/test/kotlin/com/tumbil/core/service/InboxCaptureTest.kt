package com.tumbil.core.service

import com.tumbil.core.Fixtures
import com.tumbil.core.TestWorld
import com.tumbil.core.model.MessageSource
import com.tumbil.core.rules.NotificationText
import kotlin.time.Duration.Companion.minutes
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** External message capture into the inbox. */
class InboxCaptureTest {

    private val world = TestWorld()

    @Test
    fun `capture creates a conversation for a new sender`() {
        val result = world.inbox.captureInbound(
            "Sam",
            "Is the fridge still available?",
            source = MessageSource.NOTIFICATION,
            channel = "messenger",
        )!!
        assertEquals("Sam", result.conversation.customerName)
        assertEquals("messenger", result.conversation.channel)
        assertEquals(MessageSource.NOTIFICATION, result.message.source)
        assertEquals(false, result.duplicate)
        assertEquals(1, world.inboxRepo.conversations().size)
    }

    @Test
    fun `second message reuses the conversation`() {
        world.inbox.captureInbound("Sam", "Hello", at = Fixtures.at)
        val second = world.inbox.captureInbound("sam", "Still there?", at = Fixtures.at + 3.minutes)!!
        assertEquals(1, world.inboxRepo.conversations().size)
        assertEquals(2, world.inboxRepo.messages(second.conversation.id).size)
    }

    @Test
    fun `same notification within two minutes is a duplicate`() {
        world.inbox.captureInbound("Sam", "Hello", at = Fixtures.at)
        val again = world.inbox.captureInbound("Sam", "Hello", at = Fixtures.at + 1.minutes)!!
        assertTrue(again.duplicate)
        assertEquals(1, world.inboxRepo.messages(again.conversation.id).size)
    }

    @Test
    fun `later identical message is not a duplicate`() {
        world.inbox.captureInbound("Sam", "Hello", at = Fixtures.at)
        val later = world.inbox.captureInbound("Sam", "Hello", at = Fixtures.at + 5.minutes)!!
        assertEquals(false, later.duplicate)
        assertEquals(2, world.inboxRepo.messages(later.conversation.id).size)
    }

    @Test
    fun `typing and empty previews are ignored`() {
        assertNull(world.inbox.captureInbound("Sam", "typing\u2026"))
        assertNull(world.inbox.captureInbound("Sam", "   "))
        assertNull(world.inbox.captureInbound("Sam", "sent a photo"))
    }

    @Test
    fun `text is cleaned and capped`() {
        val cleaned = world.inbox.captureInbound("Sam", "  hello \n world  ")!!
        assertEquals("hello world", cleaned.message.body)
        val capped = world.inbox.captureInbound("Sam", "word ".repeat(400))!!
        assertTrue(capped.message.body.length in 990..NotificationText.MAX_LENGTH)
    }

    @Test
    fun `SLA updates after capture`() {
        val result = world.inbox.captureInbound("Sam", "Hello", at = Fixtures.at)!!
        world.clock.advance(20 * 60_000)
        assertTrue(world.inbox.slaStatus(result.conversation.id).needsStaffReply)
    }
}
