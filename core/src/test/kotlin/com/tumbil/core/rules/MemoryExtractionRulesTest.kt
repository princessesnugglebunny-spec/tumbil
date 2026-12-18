package com.tumbil.core.rules

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Spotting facts in what the operator says. */
class MemoryExtractionRulesTest {

    @Test
    fun `my X is Y becomes a fact`() {
        assertEquals(
            listOf("labour_rate" to "30"),
            MemoryExtractionRules.extract("my labour rate is 30"),
        )
    }

    @Test
    fun `remember that X is Y also works`() {
        assertEquals(
            listOf("workshop" to "Traralgon"),
            MemoryExtractionRules.extract("Please remember that workshop is Traralgon."),
        )
    }

    @Test
    fun `ordinary chat extracts nothing`() {
        assertTrue(MemoryExtractionRules.extract("is the fridge still available?").isEmpty())
        assertTrue(MemoryExtractionRules.extract("   ").isEmpty())
    }

    @Test
    fun `keys are normalised and results deduped`() {
        assertEquals("door_seal", MemoryExtractionRules.key("Door seal"))
        val facts = MemoryExtractionRules.extract("my labour rate is 30 and my labour rate is 40")
        assertEquals(1, facts.size)
    }
}
