package com.tumbil.core.rules

import com.tumbil.core.model.Money
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Delivery quotes: callout, distance, surcharges and rounding. */
class DeliveryFeeRulesTest {

    @Test
    fun `a short run is the callout`() {
        val quote = DeliveryFeeRules.quote(3.0)
        assertEquals(Money(2500), quote.fee)
        assertEquals(Money.ZERO, quote.distanceFee)
        assertTrue(quote.reason.startsWith("3.0 km"))
    }

    @Test
    fun `kilometres beyond the callout are billed`() {
        val quote = DeliveryFeeRules.quote(15.0)
        assertEquals(Money(1200), quote.distanceFee)
        assertEquals(Money(3700), quote.fee)
    }

    @Test
    fun `stairs and after hours are surcharges`() {
        val stairs = DeliveryFeeRules.quote(3.0, stairFlights = 2)
        assertEquals(Money(4500), stairs.fee)
        assertEquals(listOf("2 stair flights"), stairs.surcharges)

        val evening = DeliveryFeeRules.quote(3.0, afterHours = true)
        assertEquals(Money(4000), evening.fee)
    }

    @Test
    fun `the total rounds to the dollar`() {
        // 5.5 km billable * 120c = 660c, plus 2500c = 3160c -> 3200c
        assertEquals(Money(3200), DeliveryFeeRules.quote(10.5).fee)
    }

    @Test
    fun `negative inputs are rejected`() {
        assertThrows(IllegalArgumentException::class.java) { DeliveryFeeRules.quote(-1.0) }
        assertThrows(IllegalArgumentException::class.java) { DeliveryFeeRules.quote(1.0, stairFlights = -1) }
    }
}
