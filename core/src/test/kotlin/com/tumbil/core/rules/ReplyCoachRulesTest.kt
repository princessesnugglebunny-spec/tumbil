package com.tumbil.core.rules

import com.tumbil.core.model.Money
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Reply drafting from facts: real values only, never sent. */
class ReplyCoachRulesTest {

    private fun facts(
        intent: ChatIntent = ChatIntent.OTHER,
        item: String? = null,
        offer: Money? = null,
        pickup: String? = null,
        signals: List<String> = emptyList(),
    ) = ChatFacts(
        intent = intent,
        item = item,
        offer = offer,
        budget = null,
        suburb = null,
        pickup = pickup,
        scamSignals = signals,
        confidence = 60,
    )

    @Test
    fun `availability uses the real item and price`() {
        val draft = ReplyCoachRules.draft(
            facts(ChatIntent.AVAILABILITY, item = "fridge"), "fridge", Money.of(450), "Ballarat",
        )
        assertEquals(ReplyKind.AVAILABILITY, draft.kind)
        assertTrue(draft.text.contains("fridge"))
        assertTrue(draft.text.contains("A\$450.00"))
        assertTrue(draft.text.contains("Ballarat"))
    }

    @Test
    fun `an offer gets a counter between the two prices`() {
        val draft = ReplyCoachRules.draft(
            facts(ChatIntent.OFFER, offer = Money.of(150)), askingPrice = Money.of(250),
        )
        assertEquals(ReplyKind.PRICE, draft.kind)
        assertTrue(draft.text.contains("A\$150.00"))
        assertTrue(draft.text.contains("A\$200.00"))
    }

    @Test
    fun `the counter never exceeds the asking price`() {
        val draft = ReplyCoachRules.draft(
            facts(ChatIntent.OFFER, offer = Money.of(395)), askingPrice = Money.of(400),
        )
        assertTrue(draft.text.contains("A\$400.00"))
    }

    @Test
    fun `a missing price is not invented`() {
        val draft = ReplyCoachRules.draft(facts(ChatIntent.AVAILABILITY))
        assertTrue(draft.text.contains("Yes, it is still available."))
        assertFalse(draft.text.contains("null"))
    }

    @Test
    fun `pickup uses the day and suburb`() {
        val draft = ReplyCoachRules.draft(facts(ChatIntent.PICKUP, pickup = "saturday"), suburb = "Ballarat")
        assertEquals(ReplyKind.PICKUP, draft.kind)
        assertTrue(draft.text.contains("Saturday works for pickup in Ballarat"))
    }

    @Test
    fun `scam signals are declined plainly`() {
        val draft = ReplyCoachRules.draft(facts(ChatIntent.SCAM, signals = listOf("asks for PayID")))
        assertEquals(ReplyKind.DECLINE, draft.kind)
        assertTrue(draft.text.contains("PayID"))
    }

    @Test
    fun `a question asks what they need`() {
        val draft = ReplyCoachRules.draft(facts(ChatIntent.QUESTION, item = "oven"), itemName = "oven")
        assertEquals(ReplyKind.QUESTION, draft.kind)
        assertTrue(draft.text.contains("oven"))
    }
}
