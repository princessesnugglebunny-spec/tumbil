package com.tumbil.core.rules

import com.tumbil.core.Fixtures
import com.tumbil.core.model.CatalogPart
import com.tumbil.core.model.DealStage
import com.tumbil.core.model.Money
import com.tumbil.core.model.StockStatus
import com.tumbil.core.model.Warranty
import com.tumbil.core.model.WarrantyStatus
import kotlin.time.Duration.Companion.days
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** The weekly review digest. */
class DigestRulesTest {

    private val now = Fixtures.at

    @Test
    fun `an empty workspace is all clear`() {
        assertEquals(listOf("Nothing needs attention this week."), DigestRules.build(now))
    }

    @Test
    fun `stale stock is named`() {
        val old = Fixtures.stock(name = "Old fridge").copy(createdAt = now - 31.days)
        val fresh = Fixtures.stock(id = "s2", name = "New washer").copy(createdAt = now - 2.days)
        val sold = Fixtures.stock(id = "s3", name = "Sold oven").copy(createdAt = now - 40.days, status = StockStatus.SOLD)
        val lines = DigestRules.build(now, stock = listOf(old, fresh, sold))
        assertEquals(1, lines.size)
        assertTrue(lines.first().contains("1 item"))
        assertTrue(lines.first().contains("Old fridge"))
    }

    @Test
    fun `deposits and expiring warranties are counted`() {
        val deal = Fixtures.deal().copy(stage = DealStage.DEPOSIT, deposit = Money.of(100))
        val warranty = Warranty(
            "w1", "s1", "d1", soldAt = now - 89.days, warrantyUntil = now + 1.days, status = WarrantyStatus.ACTIVE,
        )
        val expired = warranty.copy(id = "w2", status = WarrantyStatus.EXPIRED)
        val lines = DigestRules.build(now, deals = listOf(deal), warranties = listOf(warranty, expired))
        assertTrue(lines.any { it.contains("deposit") })
        assertTrue(lines.any { it.contains("1 warranty") })
    }

    @Test
    fun `low parts are listed`() {
        val lines = DigestRules.build(now, catalogParts = listOf(CatalogPart("p1", "Seal", stockQty = 0)))
        assertTrue(lines.any { it.contains("1 part low") && it.contains("Seal") })
    }
}
