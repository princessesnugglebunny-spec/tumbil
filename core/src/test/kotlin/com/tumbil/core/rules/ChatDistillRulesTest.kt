package com.tumbil.core.rules

import com.tumbil.core.model.Money
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Rule-based chat distillation: intent, facts, scams and confidence. */
class ChatDistillRulesTest {

    @Test
    fun `an availability opener is recognised`() {
        val facts = ChatDistillRules.distill(listOf("Hi, is the fridge still available?"))
        assertEquals(ChatIntent.AVAILABILITY, facts.intent)
        assertEquals("fridge", facts.item)
        assertTrue(facts.confidence >= 35)
    }

    @Test
    fun `an offer is parsed as money`() {
        val facts = ChatDistillRules.distill(listOf("Would you take \$150 for the washing machine?"))
        assertEquals(ChatIntent.OFFER, facts.intent)
        assertEquals(Money.of(150), facts.offer)
        assertEquals("washing machine", facts.item)
    }

    @Test
    fun `the latest offer wins`() {
        val facts = ChatDistillRules.distill(listOf("I'll give you \$200, or \$180 cash"))
        assertEquals(listOf(Money.of(200), Money.of(180)), ChatDistillRules.offers("I'll give you \$200, or \$180 cash"))
        assertEquals(Money.of(180), facts.offer)
    }

    @Test
    fun `pickup day and suburb are extracted`() {
        val facts = ChatDistillRules.distill(listOf("I can pick up Saturday in Ballarat"))
        assertEquals(ChatIntent.PICKUP, facts.intent)
        assertEquals("saturday", facts.pickup)
        assertEquals("Ballarat", facts.suburb)
    }

    @Test
    fun `a budget is read separately from an offer`() {
        val facts = ChatDistillRules.distill(listOf("My budget is 300, what have you got?"))
        assertEquals(Money.of(300), facts.budget)
        assertNull(facts.offer)
    }

    @Test
    fun `a scam thread is flagged and loses confidence`() {
        val scam = ChatDistillRules.distill(listOf("PayID only, my courier will collect"))
        assertEquals(ChatIntent.SCAM, scam.intent)
        assertTrue(scam.scamSignals.containsAll(listOf("asks for PayID", "courier pickup")))
        val clean = ChatDistillRules.distill(listOf("Is the oven still available?"))
        assertTrue(scam.confidence < clean.confidence)
    }

    @Test
    fun `an empty thread has no facts`() {
        val facts = ChatDistillRules.distill(emptyList())
        assertEquals(ChatIntent.OTHER, facts.intent)
        assertEquals(0, facts.confidence)
        assertNull(facts.item)
        assertNull(facts.offer)
        assertTrue(facts.scamSignals.isEmpty())
    }

    @Test
    fun `a plain question is a question`() {
        assertEquals(ChatIntent.QUESTION, ChatDistillRules.classify("Does it work?"))
    }

    @Test
    fun `a model year is not an offer`() {
        assertTrue(ChatDistillRules.offers("It is a 2019 model").isEmpty())
    }

    @Test
    fun `a washer is a washing machine`() {
        assertEquals("washing machine", ChatDistillRules.item("washer for sale"))
    }

    @Test
    fun `distillation never throws on arbitrary text`() {
        val random = kotlin.random.Random(42)
        val chars = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789 \$.,:?!-_'\n"
        repeat(500) {
            val text = buildString {
                repeat(random.nextInt(0, 80)) { append(chars[random.nextInt(chars.length)]) }
            }
            val facts = ChatDistillRules.distill(listOf(text))
            assertTrue(facts.confidence in 0..100, "confidence for: $text")
        }
    }
}
