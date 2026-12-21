package com.tumbil.core.bridge

import com.tumbil.core.model.Conversation
import com.tumbil.core.model.Message
import com.tumbil.core.model.MessageDirection
import kotlinx.datetime.Instant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/** A bridge message enters the CRM once, and only from the marketplace. */
class BridgeImportRulesTest {

    private val at = Instant.parse("2026-12-21T10:00:00Z")

    private fun event(
        title: String = "Sam",
        body: String = "Is the fridge still available?",
        inbound: Boolean = true,
        marketplace: Boolean = false,
    ) = ChatMessageEvent(BridgeHost.ORCA, "t1", title, "Sam", body, inbound, marketplace, at)

    private val conversation = Conversation("c1", "Sam", lastMessageAt = at)

    @Test
    fun `a marketplace message opens a conversation`() {
        val decision = BridgeImportRules.decide(event(marketplace = true))
        assertEquals(BridgeImportAction.NEW_CONVERSATION, decision.action)
        assertNull(decision.conversationId)
        assertEquals("Sam", decision.customerName)
        assertEquals(MessageDirection.INBOUND, decision.direction)
    }

    @Test
    fun `an existing thread is appended by name`() {
        val decision = BridgeImportRules.decide(
            event(title = "sam", marketplace = true),
            conversations = listOf(conversation),
        )
        assertEquals(BridgeImportAction.APPEND, decision.action)
        assertEquals("c1", decision.conversationId)
    }

    @Test
    fun `the same message is imported once`() {
        val seen = Message("m1", "c1", MessageDirection.INBOUND, "Is the fridge still available?", at)
        val decision = BridgeImportRules.decide(
            event(marketplace = true),
            conversations = listOf(conversation),
            recentMessages = listOf(seen),
        )
        assertEquals(BridgeImportAction.DUPLICATE, decision.action)
        assertEquals("c1", decision.conversationId)
    }

    @Test
    fun `the same text later is a new message`() {
        val earlier = Message(
            "m1", "c1", MessageDirection.INBOUND, "Is the fridge still available?",
            Instant.parse("2026-12-21T09:00:00Z"),
        )
        val decision = BridgeImportRules.decide(
            event(marketplace = true),
            conversations = listOf(conversation),
            recentMessages = listOf(earlier),
        )
        assertEquals(BridgeImportAction.APPEND, decision.action)
    }

    @Test
    fun `a personal chat is ignored`() {
        val decision = BridgeImportRules.decide(event(title = "Mum", body = "can you lend me \$50"))
        assertEquals(BridgeImportAction.IGNORED, decision.action)
        assertEquals("not a marketplace thread", decision.reason)
    }

    @Test
    fun `a stock name is enough evidence`() {
        val decision = BridgeImportRules.decide(
            event(title = "Sam", body = "Is the Westinghouse 420L still there?"),
            stockNames = listOf("Westinghouse 420L fridge"),
        )
        assertEquals(BridgeImportAction.NEW_CONVERSATION, decision.action)
    }

    @Test
    fun `outbound messages keep their direction`() {
        val decision = BridgeImportRules.decide(event(inbound = false, marketplace = true))
        assertEquals(MessageDirection.OUTBOUND, decision.direction)
    }

    @Test
    fun `an empty body is ignored`() {
        assertEquals(BridgeImportAction.IGNORED, BridgeImportRules.decide(event(body = "   ")).action)
    }
}
