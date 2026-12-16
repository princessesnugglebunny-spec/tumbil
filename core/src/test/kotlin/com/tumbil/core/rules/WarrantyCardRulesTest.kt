package com.tumbil.core.rules

import com.tumbil.core.Fixtures
import com.tumbil.core.model.ApplianceCategory
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Handover record contents. */
class WarrantyCardRulesTest {

    @Test
    fun `a completed sale fills every line`() {
        val item = Fixtures.stock(
            category = ApplianceCategory.WASHER,
            name = "Fisher and Paykel 8kg",
            serial = "FP-8KG-123",
        )
        val deal = Fixtures.deal(category = ApplianceCategory.WASHER)
        val warranty = com.tumbil.core.model.Warranty(
            id = "w1",
            stockItemId = item.id,
            dealId = deal.id,
            soldAt = Fixtures.at,
            warrantyUntil = WarrantyRules.until(Fixtures.at, ApplianceCategory.WASHER),
        )
        val job = Fixtures.job(category = ApplianceCategory.WASHER)
        val card = WarrantyCardRules.build(item, deal, warranty, job)
        assertEquals("Fisher and Paykel 8kg", card.itemName)
        assertEquals("FP-8KG-123", card.serial)
        assertEquals(90, card.days)
        assertEquals(5, card.checksTotal)
        val lines = card.lines()
        assertTrue(lines.any { it.startsWith("Model:") })
        assertTrue(lines.any { it.startsWith("Serial:") })
        assertTrue(lines.any { it.contains("Warranty: 90 days") })
        assertTrue(lines.any { it.startsWith("Buyer:") })
    }

    @Test
    fun `a sale without a job still makes a card`() {
        val item = Fixtures.stock()
        val deal = Fixtures.deal()
        val warranty = com.tumbil.core.model.Warranty(
            id = "w1",
            stockItemId = item.id,
            dealId = deal.id,
            soldAt = Fixtures.at,
            warrantyUntil = Fixtures.at,
        )
        val card = WarrantyCardRules.build(item, deal, warranty, job = null)
        assertEquals(0, card.checksTotal)
        assertEquals(emptyList<String>(), card.partsFitted)
        assertTrue(card.lines().none { it.startsWith("Bench checks") })
    }
}
