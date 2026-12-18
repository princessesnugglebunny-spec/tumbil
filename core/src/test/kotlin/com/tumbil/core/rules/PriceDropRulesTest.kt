package com.tumbil.core.rules

import com.tumbil.core.model.Money
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Suggested price drops for sitting stock. */
class PriceDropRulesTest {

    @Test
    fun `no drop before two weeks`() {
        assertNull(PriceDropRules.suggest(13, Money.of(500)))
        assertNull(PriceDropRules.suggest(14, null))
        assertNull(PriceDropRules.suggest(14, Money.ZERO))
    }

    @Test
    fun `interest blocks the suggestion`() {
        assertNull(PriceDropRules.suggest(40, Money.of(500), interest = 1))
    }

    @Test
    fun `ten percent at two weeks and fifteen at a month`() {
        val first = PriceDropRules.suggest(14, Money.of(500))!!
        assertEquals(Money.of(450), first.suggested)
        val second = PriceDropRules.suggest(30, Money.of(500))!!
        assertEquals(Money.of(425), second.suggested)
        assertTrue(second.reason.contains("30 days"))
    }

    @Test
    fun `odd amounts round to the cent`() {
        val drop = PriceDropRules.suggest(20, Money(19999))!!
        assertEquals(Money(17999), drop.suggested)
    }
}
