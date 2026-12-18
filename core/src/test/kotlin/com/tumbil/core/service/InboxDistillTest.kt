package com.tumbil.core.service

import com.tumbil.core.TestWorld
import com.tumbil.core.rules.ChatIntent
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

/** The inbox exposes chat distillation without writing deal fields. */
class InboxDistillTest {

    private val world = TestWorld()

    @Test
    fun `a thread is distilled into reviewable facts`() {
        val captured = world.inbox.captureInbound("Sam", "Is the fridge still available?")!!
        world.inbox.postInbound(captured.conversation.id, "I can pick up Saturday in Ballarat")
        val facts = world.inbox.distill(captured.conversation.id)
        assertEquals(ChatIntent.PICKUP, facts.intent)
        assertEquals("fridge", facts.item)
        assertEquals("saturday", facts.pickup)
        assertEquals("Ballarat", facts.suburb)
    }

    @Test
    fun `an unknown conversation is an error`() {
        assertThrows(IllegalArgumentException::class.java) { world.inbox.distill("nope") }
    }
}
