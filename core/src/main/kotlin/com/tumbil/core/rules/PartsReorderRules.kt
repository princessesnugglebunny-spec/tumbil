package com.tumbil.core.rules

import com.tumbil.core.model.CatalogPart
import com.tumbil.core.model.Money

/** How soon a part needs reordering. */
enum class ReorderUrgency { SOON, NOW, URGENT }

/** One part to reorder with the quantity and the money it costs. */
data class ReorderSuggestion(
    val partId: String,
    val name: String,
    val supplier: String,
    val quantity: Int,
    val cost: Money,
    val leadDays: Int,
    val urgency: ReorderUrgency,
    val reason: String,
)

/**
 * Turns low stock into a purchase list.
 *
 * A part is suggested when it is at or below [threshold]. The quantity tops
 * it up to [TARGET_STOCK] so the list is worth acting on, not just a warning.
 * Urgency blends how empty the shelf is with how long the supplier takes.
 */
object PartsReorderRules {

    /** Units a reorder aims to have on the shelf. */
    const val TARGET_STOCK: Int = 4

    /** Parts in `CatalogPart` order, most urgent first. */
    fun suggest(parts: List<CatalogPart>, threshold: Int = 2): List<ReorderSuggestion> {
        require(threshold >= 0) { "Threshold cannot be negative" }
        return parts
            .filter { it.stockQty <= threshold }
            .map { part ->
                val quantity = (TARGET_STOCK - part.stockQty).coerceAtLeast(1)
                val urgency = when {
                    part.stockQty == 0 -> ReorderUrgency.URGENT
                    part.leadDays >= 7 || part.stockQty <= threshold / 2 -> ReorderUrgency.NOW
                    else -> ReorderUrgency.SOON
                }
                ReorderSuggestion(
                    partId = part.id,
                    name = part.name,
                    supplier = part.supplier,
                    quantity = quantity,
                    cost = part.cost * quantity,
                    leadDays = part.leadDays,
                    urgency = urgency,
                    reason = "${part.stockQty} left, ${part.leadDays} day lead",
                )
            }
            .sortedWith(
                compareByDescending<ReorderSuggestion> { it.urgency.ordinal }
                    .thenByDescending { it.leadDays }
                    .thenBy { it.name },
            )
    }
}
