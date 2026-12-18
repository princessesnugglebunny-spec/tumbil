package com.tumbil.core.rules

import com.tumbil.core.model.ApplianceCategory
import com.tumbil.core.model.Money
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** The weekly money read: totals, GST, categories and dead stock. */
class MoneyReviewRulesTest {

    @Test
    fun `an empty week says so`() {
        val review = MoneyReviewRules.review(emptyList())
        assertEquals(0, review.sold)
        assertEquals(Money.ZERO, review.profit)
        assertEquals("No sales this week", review.headline)
        assertNull(review.bestCategory)
    }

    @Test
    fun `revenue, profit and GST are totalled`() {
        val review = MoneyReviewRules.review(
            listOf(
                SoldLine(ApplianceCategory.FRIDGE, Money.of(500), Money.of(200)),
                SoldLine(ApplianceCategory.WASHER, Money.of(300), Money.of(100)),
            ),
            deadStockValue = Money.of(120),
        )
        assertEquals(2, review.sold)
        assertEquals(Money.of(800), review.revenue)
        assertEquals(Money.of(300), review.profit)
        assertEquals(Money(7273), review.gstSetAside)
        assertEquals(Money.of(120), review.deadStockValue)
        assertEquals(Money.of(200), review.byCategory[ApplianceCategory.FRIDGE])
        assertEquals(ApplianceCategory.FRIDGE, review.bestCategory)
        assertTrue(review.headline.contains("2 sold"))
    }

    @Test
    fun `a tie picks the first category by name`() {
        val review = MoneyReviewRules.review(
            listOf(
                SoldLine(ApplianceCategory.WASHER, Money.of(100), Money.of(50)),
                SoldLine(ApplianceCategory.FRIDGE, Money.of(100), Money.of(50)),
            ),
        )
        assertEquals(ApplianceCategory.FRIDGE, review.bestCategory)
    }

    @Test
    fun `negative dead stock is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            MoneyReviewRules.review(emptyList(), Money.of(-1))
        }
    }
}
