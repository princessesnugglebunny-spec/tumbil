package com.tumbil.core.rules

import com.tumbil.core.model.CatalogPart
import com.tumbil.core.model.Deal
import com.tumbil.core.model.DealStage
import com.tumbil.core.model.StockItem
import com.tumbil.core.model.StockStatus
import com.tumbil.core.model.Warranty
import com.tumbil.core.model.WarrantyStatus
import kotlin.time.Duration.Companion.days
import kotlinx.datetime.Instant

/**
 * Builds the weekly review digest: the few things that quietly cost money if
 * nobody looks at them.
 */
object DigestRules {

    /** Returns up to four summary lines, or an all-clear line. */
    fun build(
        now: Instant,
        stock: List<StockItem> = emptyList(),
        deals: List<Deal> = emptyList(),
        warranties: List<Warranty> = emptyList(),
        catalogParts: List<CatalogPart> = emptyList(),
    ): List<String> {
        val lines = mutableListOf<String>()

        val stale = stock.filter { it.status == StockStatus.IN_STOCK && it.createdAt < now - 30.days }
        if (stale.isNotEmpty()) {
            lines += "${stale.size} item${plural(stale.size)} in stock over 30 days: " +
                stale.take(3).joinToString(", ") { it.name }
        }

        val withMoney = deals.filter {
            (it.stage == DealStage.DEPOSIT || it.stage == DealStage.RESERVED) && it.deposit != null
        }
        if (withMoney.isNotEmpty()) {
            lines += "${withMoney.size} deal${plural(withMoney.size)} hold a deposit and need a handover."
        }

        val horizon = now + 14.days
        val expiring = warranties.filter {
            it.status == WarrantyStatus.ACTIVE && it.warrantyUntil in now..horizon
        }
        if (expiring.isNotEmpty()) {
            lines += "${expiring.size} warrant${if (expiring.size == 1) "y" else "ies"} end in the next fortnight."
        }

        val low = catalogParts.filter { it.isLowStock() }
        if (low.isNotEmpty()) {
            lines += "${low.size} part${plural(low.size)} low: " + low.take(3).joinToString(", ") { it.name }
        }

        return lines.ifEmpty { listOf("Nothing needs attention this week.") }
    }

    /** "s" for counts other than one. */
    private fun plural(count: Int): String = if (count == 1) "" else "s"
}
