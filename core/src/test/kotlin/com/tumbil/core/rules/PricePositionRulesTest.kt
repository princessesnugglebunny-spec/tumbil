package com.tumbil.core.rules

import com.tumbil.core.model.Money
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Asking price against the market: band, percentile and reason. */
class PricePositionRulesTest {

    private val market = listOf(100, 200, 300, 400, 500).map { Money.of(it.toLong()) }

    @Test
    fun `a low price is below the band`() {
        val position = PricePositionRules.position(Money.of(50), market)!!
        assertEquals(PricePositionBand.BELOW, position.band)
        assertEquals(0, position.percentile)
        assertTrue(position.reason.contains("room to ask more"))
    }

    @Test
    fun `a middle price is fair`() {
        val position = PricePositionRules.position(Money.of(300), market)!!
        assertEquals(PricePositionBand.FAIR, position.band)
        assertEquals(Money.of(300), position.median)
        assertEquals(Money.of(200), position.low)
        assertEquals(Money.of(400), position.high)
        assertEquals(40, position.percentile)
    }

    @Test
    fun `a high price is above the band`() {
        val position = PricePositionRules.position(Money.of(900), market)!!
        assertEquals(PricePositionBand.ABOVE, position.band)
        assertEquals(100, position.percentile)
        assertTrue(position.reason.contains("fewer messages"))
    }

    @Test
    fun `no comparables is no position`() {
        assertNull(PricePositionRules.position(Money.of(100), emptyList()))
        assertNull(PricePositionRules.position(Money.of(100), listOf(Money.ZERO)))
    }

    @Test
    fun `a negative asking price is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            PricePositionRules.position(Money.of(-1), market)
        }
    }
}
