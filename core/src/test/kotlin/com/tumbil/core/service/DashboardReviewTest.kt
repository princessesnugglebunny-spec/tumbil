package com.tumbil.core.service

import com.tumbil.core.TestWorld
import com.tumbil.core.model.Money
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

/** The dashboard exposes the weekly money read. */
class DashboardReviewTest {

    private val world = TestWorld()

    @Test
    fun `a quiet week has no sales`() {
        val review = world.dashboard.moneyReview()
        assertEquals(0, review.sold)
        assertEquals(Money.ZERO, review.profit)
        assertEquals("No sales this week", review.headline)
    }

    @Test
    fun `a window needs at least one day`() {
        assertThrows(IllegalArgumentException::class.java) { world.dashboard.moneyReview(days = 0) }
    }
}
