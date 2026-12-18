package com.tumbil.core.rules

import com.tumbil.core.model.Money
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Aging-stock price cuts: bands, interest, market cap and floor. */
class PriceDropRulesTest {

    @Test
    fun `fresh stock is not discounted`() {
        val drop = PriceDropRules.suggest(Money.of(200), ageDays = 3)
        assertEquals(Money.of(200), drop.suggested)
        assertEquals(Money.ZERO, drop.amount)
        assertEquals(PriceUrgency.NONE, drop.urgency)
    }

    @Test
    fun `the first week earns a small cut`() {
        val drop = PriceDropRules.suggest(Money.of(200), ageDays = 7)
        assertEquals(Money.of(190), drop.suggested)
        assertEquals(PriceUrgency.WATCH, drop.urgency)
        assertTrue(drop.reason.contains("7 days"))
    }

    @Test
    fun `a month old item gets a serious cut`() {
        val drop = PriceDropRules.suggest(Money.of(200), ageDays = 30)
        assertEquals(Money.of(170), drop.suggested)
        assertEquals(PriceUrgency.URGENT, drop.urgency)
    }

    @Test
    fun `buyer interest softens the cut`() {
        val drop = PriceDropRules.suggest(Money.of(200), ageDays = 30, chats = 3)
        assertEquals(Money.of(190), drop.suggested)
        assertEquals(PriceUrgency.ACT, drop.urgency)
        assertTrue(drop.reason.contains("3 chats"))
    }

    @Test
    fun `few views sharpen the cut`() {
        val plain = PriceDropRules.suggest(Money.of(200), ageDays = 30)
        val ignored = PriceDropRules.suggest(Money.of(200), ageDays = 30, views = 3)
        assertTrue(ignored.suggested < plain.suggested)
    }

    @Test
    fun `the market caps the price and the floor stops it`() {
        val capped = PriceDropRules.suggest(Money.of(200), ageDays = 30, comparableMedian = Money.of(150))
        assertEquals(Money.of(150), capped.suggested)

        val floored = PriceDropRules.suggest(Money.of(200), ageDays = 60, floor = Money.of(180))
        assertEquals(Money.of(180), floored.suggested)
    }

    @Test
    fun `a floor above the price changes nothing`() {
        val drop = PriceDropRules.suggest(Money.of(100), ageDays = 60, floor = Money.of(200))
        assertEquals(Money.of(100), drop.suggested)
        assertEquals(Money.ZERO, drop.amount)
        assertEquals(PriceUrgency.NONE, drop.urgency)
    }

    @Test
    fun `bad inputs are rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            PriceDropRules.suggest(Money.of(100), ageDays = -1)
        }
    }

    @Test
    fun `a suggestion stays between the floor and the price`() {
        val random = kotlin.random.Random(7)
        repeat(500) {
            val current = Money(random.nextLong(0, 1_000_000))
            val floor = Money(random.nextLong(0, current.cents + 100_000))
            val drop = PriceDropRules.suggest(
                current = current,
                ageDays = random.nextInt(0, 200),
                chats = random.nextInt(0, 10),
                views = random.nextInt(0, 100),
                floor = floor,
            )
            assertTrue(drop.suggested <= current)
            assertTrue(drop.suggested >= minOf(floor, current))
            assertEquals(current - drop.suggested, drop.amount)
        }
    }
}
