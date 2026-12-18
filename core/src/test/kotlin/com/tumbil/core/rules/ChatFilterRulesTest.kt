package com.tumbil.core.rules

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Keeping personal chats out of the CRM. */
class ChatFilterRulesTest {

    @Test
    fun `listing talk counts as marketplace`() {
        assertTrue(ChatFilterRules.isMarketplaceThread(ThreadPreview("Sam", "Is the fridge still available?")))
        assertTrue(ChatFilterRules.isMarketplaceThread(ThreadPreview("Alex", "Can you deliver to Moe?")))
        assertTrue(ChatFilterRules.isMarketplaceThread(ThreadPreview("Jo", "Would you take $250?")))
    }

    @Test
    fun `known names count even without listing words`() {
        assertTrue(
            ChatFilterRules.isMarketplaceThread(
                ThreadPreview("Dave", "Hey mate"),
                knownNames = setOf("Westinghouse 350L fridge"),
            ) == false,
        )
        assertTrue(
            ChatFilterRules.isMarketplaceThread(
                ThreadPreview("Dave", "Got the westinghouse 350l fridge?"),
                knownNames = setOf("Westinghouse 350L fridge"),
            ),
        )
    }

    @Test
    fun `personal chat does not count`() {
        assertFalse(ChatFilterRules.isMarketplaceThread(ThreadPreview("Mum", "Dinner on Sunday?")))
        assertFalse(ChatFilterRules.isMarketplaceThread(ThreadPreview("Sam", "Happy birthday!")))
    }
}
