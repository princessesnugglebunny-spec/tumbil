package com.tumbil.core.rules

import com.tumbil.core.model.Money
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Median price suggestions. */
class PriceIntelligenceTest {

    @Test
    fun `without comparables it falls back above cost`() {
        val suggestion = PriceIntelligence.suggest(Money.of(100), emptyList())
        assertEquals(PriceConfidence.NONE, suggestion.confidence)
        assertEquals(0, suggestion.sampleSize)
        assertTrue(suggestion.suggested >= Money.of(100))
        assertEquals(Money.of(200), suggestion.suggested)
    }

    @Test
    fun `median becomes the suggestion and quartiles the range`() {
        val comps = listOf(300, 400, 450, 500, 800).map { Money.of(it.toLong()) }
        val suggestion = PriceIntelligence.suggest(Money.of(100), comps)
        assertEquals(Money.of(450), suggestion.suggested)
        assertEquals(Money.of(400), suggestion.low)
        assertEquals(Money.of(500), suggestion.high)
        assertEquals(PriceConfidence.HIGH, suggestion.confidence)
    }

    @Test
    fun `the suggestion never drops below cost`() {
        val suggestion = PriceIntelligence.suggest(Money.of(900), listOf(Money.of(200), Money.of(300)))
        assertEquals(Money.of(900), suggestion.suggested)
        assertEquals(Money.of(900), suggestion.low)
    }

    @Test
    fun `confidence follows the sample count`() {
        assertEquals(PriceConfidence.LOW, PriceIntelligence.suggest(Money.ZERO, listOf(Money.of(10))).confidence)
        assertEquals(
            PriceConfidence.MEDIUM,
            PriceIntelligence.suggest(Money.ZERO, listOf(Money.of(10), Money.of(20), Money.of(30))).confidence,
        )
    }

    @Test
    fun `zero and negative comparables are ignored`() {
        val suggestion = PriceIntelligence.suggest(Money.ZERO, listOf(Money.ZERO, Money(-50), Money.of(100)))
        assertEquals(1, suggestion.sampleSize)
    }

    @Test
    fun `percentile needs values and a valid fraction`() {
        assertThrows(IllegalArgumentException::class.java) {
            PriceIntelligence.percentile(emptyList(), 0.5)
        }
        assertThrows(IllegalArgumentException::class.java) {
            PriceIntelligence.percentile(listOf(Money.of(1)), 1.5)
        }
    }
}
