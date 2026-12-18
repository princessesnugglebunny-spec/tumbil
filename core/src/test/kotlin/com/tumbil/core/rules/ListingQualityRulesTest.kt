package com.tumbil.core.rules

import com.tumbil.core.model.Money
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Listing readiness: photos, copy, price position and the strict gate. */
class ListingQualityRulesTest {

    private val title = "Westinghouse 420L fridge, working"
    private val copy = "Clean and tested fridge. Frost free, all shelves included. " +
        "Delivery available in the metro area. 90 day warranty on the compressor."

    @Test
    fun `a complete listing is ready`() {
        val quality = ListingQualityRules.score(5, true, title, copy, Money.of(450), Money.of(500))
        assertEquals(100, quality.score)
        assertTrue(quality.ready)
        assertTrue(quality.issues.isEmpty())
    }

    @Test
    fun `missing photos and QA hold a listing back`() {
        val quality = ListingQualityRules.score(0, false, title, copy, Money.of(450))
        assertFalse(quality.ready)
        assertTrue(quality.issues.contains("Only 0 of 5 photos"))
        assertTrue(quality.issues.contains("Photo QA has not passed"))
    }

    @Test
    fun `short copy is called out`() {
        val quality = ListingQualityRules.score(5, true, "Fridge", "Works", Money.of(450))
        assertTrue(quality.issues.contains("Title is short"))
        assertTrue(quality.issues.contains("Description is thin"))
        assertFalse(quality.ready)
    }

    @Test
    fun `a price above the market loses points`() {
        val fair = ListingQualityRules.score(5, true, title, copy, Money.of(450), Money.of(500))
        val high = ListingQualityRules.score(5, true, title, copy, Money.of(900), Money.of(500))
        assertTrue(high.score < fair.score)
        assertTrue(high.issues.contains("Price is above the market"))
    }

    @Test
    fun `a missing price is an issue`() {
        val quality = ListingQualityRules.score(5, true, title, copy, null)
        assertTrue(quality.issues.contains("No price"))
    }

    @Test
    fun `the score alone cannot make a listing ready`() {
        val quality = ListingQualityRules.score(5, false, title, copy, Money.of(450))
        assertEquals(90, quality.score)
        assertFalse(quality.ready)
    }
}
