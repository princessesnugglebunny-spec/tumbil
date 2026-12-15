package com.tumbil.core.model

import com.tumbil.core.rules.MoneyRules
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource

/**
 * Algebraic invariants that must hold for every amount.
 *
 * Amounts are passed as cents because a value class parameter erases to its
 * underlying type in the JUnit engine.
 */
class MoneyPropertyTest {

    companion object {
        /** Amounts spanning cents, dollars, thousands and negatives. */
        @JvmStatic
        fun amounts(): List<Long> =
            listOf(0L, 1L, 99L, 100L, 505L, 10_000L, 110_000L, 123_456L, 999_999L, -505L)
    }

    @ParameterizedTest
    @MethodSource("amounts")
    fun `GST split adds back up to the total`(cents: Long) {
        val amount = Money(cents)
        val split = MoneyRules.gstSplit(amount)
        assertEquals(amount, split.exGst + split.gst)
        assertEquals(amount, split.incGst)
    }

    @ParameterizedTest
    @MethodSource("amounts")
    fun `formatting round-trips through parsing`(cents: Long) {
        val amount = Money(cents)
        assertEquals(amount, Money.parse(amount.aud()))
    }

    @ParameterizedTest
    @MethodSource("amounts")
    fun `margin plus costs returns the sale price`(cents: Long) {
        val amount = Money(cents)
        val purchase = Money(cents / 3)
        val margin = MoneyRules.margin(amount, purchase)
        assertEquals(amount, margin + purchase)
    }

    @ParameterizedTest
    @MethodSource("amounts")
    fun `plain formatting has no symbol or grouping`(cents: Long) {
        val amount = Money(cents)
        val plain = amount.plain()
        assertTrue(!plain.contains("A$") && !plain.contains(","), plain)
        assertEquals(amount, Money.parse(plain))
    }
}
