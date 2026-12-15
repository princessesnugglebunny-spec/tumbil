package com.tumbil.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/** Money arithmetic, parsing and formatting. */
class MoneyTest {

    @Test
    fun `adds and subtracts cents without drift`() {
        assertEquals(Money(300), Money(100) + Money(200))
        assertEquals(Money(100), Money(300) - Money(200))
    }

    @Test
    fun `scales by integer quantity`() {
        assertEquals(Money(1050), Money(350) * 3)
    }

    @Test
    fun `scales by rate with half-up rounding`() {
        assertEquals(Money(1250), Money.of(25).scaledBy(0.5))
        assertEquals(Money(833), Money.of(10).scaledBy(0.83333))
    }

    @Test
    fun `formats AUD with grouping and two decimals`() {
        assertEquals("A$0.00", Money.ZERO.aud())
        assertEquals("A$1,234.56", Money(123456).aud())
        assertEquals("-A$5.00", Money(-500).aud())
    }

    @Test
    fun `parses common price shapes`() {
        assertEquals(Money(123456), Money.parse("A$1,234.56"))
        assertEquals(Money(123456), Money.parse("$1234.56"))
        assertEquals(Money(12000), Money.parse("120"))
        assertEquals(Money(12050), Money.parse("AUD 120.50"))
        assertNull(Money.parse("no price"))
    }

    @Test
    fun `compares amounts`() {
        assertEquals(Money(100).atLeast(Money(200)), Money(200))
        assertEquals(Money(300).atLeast(Money(200)), Money(300))
    }
}
