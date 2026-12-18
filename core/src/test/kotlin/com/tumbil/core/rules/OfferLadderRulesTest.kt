package com.tumbil.core.rules

import com.tumbil.core.model.Money
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Offer ladders: age bands, demand, ceiling and ordering. */
class OfferLadderRulesTest {

    @Test
    fun `a fresh listing gets a small discount`() {
        val ladder = OfferLadderRules.ladder(Money.of(1000), daysListed = 1)
        assertEquals(5, ladder.discountPercent)
        assertEquals(Money.of(950), ladder.target)
        assertEquals(Money.of(855), ladder.opening)
        assertEquals(Money.of(1045), ladder.walkAway)
        assertTrue(ladder.opening <= ladder.target)
        assertTrue(ladder.target <= ladder.walkAway)
    }

    @Test
    fun `an old listing has more room`() {
        val ladder = OfferLadderRules.ladder(Money.of(1000), daysListed = 30)
        assertEquals(20, ladder.discountPercent)
        assertEquals(Money.of(800), ladder.target)
    }

    @Test
    fun `demand tightens the ladder`() {
        val quiet = OfferLadderRules.ladder(Money.of(1000), daysListed = 30)
        val hot = OfferLadderRules.ladder(Money.of(1000), daysListed = 30, demand = 6)
        assertEquals(quiet.discountPercent - 10, hot.discountPercent)
        assertTrue(hot.target > quiet.target)
    }

    @Test
    fun `the max offer caps the target and the walk-away`() {
        val ladder = OfferLadderRules.ladder(Money.of(1000), daysListed = 30, maxOffer = Money.of(700))
        assertEquals(Money.of(700), ladder.target)
        assertEquals(Money.of(700), ladder.walkAway)
        assertEquals(Money.of(630), ladder.opening)
    }

    @Test
    fun `the ordering holds across inputs`() {
        for (days in listOf(0, 3, 14, 30, 90)) {
            for (demand in listOf(0, 4, 9)) {
                val ladder = OfferLadderRules.ladder(Money.of(437), days, demand, Money.of(300))
                assertTrue(ladder.opening <= ladder.target, "opening at $days/$demand")
                assertTrue(ladder.target <= ladder.walkAway, "target at $days/$demand")
                assertTrue(ladder.opening.cents >= 0)
            }
        }
    }

    @Test
    fun `negative inputs are rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            OfferLadderRules.ladder(Money.of(-1), daysListed = 1)
        }
    }
}
