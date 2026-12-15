package com.tumbil.core.model

import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable

/** A part held in the workshop catalogue. */
@Serializable
data class CatalogPart(
    val id: String,
    val name: String,
    val partNumber: String = "",
    val category: ApplianceCategory = ApplianceCategory.GENERIC,
    val cost: Money = Money.ZERO,
    val supplier: String = "",
    val stockQty: Int = 0,
    val leadDays: Int = 3,
    val fitsModels: List<String> = emptyList(),
) {
    /** Returns true when stock is at or below [threshold]. */
    fun isLowStock(threshold: Int = 2): Boolean = stockQty <= threshold
}

/** One physical count of a stock item during a stocktake. */
@Serializable
data class StocktakeEntry(
    val id: String,
    val stockItemId: String,
    val countedAt: Instant,
    val bay: String = "",
    val found: Boolean = true,
)

/** Result of a stocktake pass. */
@Serializable
data class StocktakeSummary(
    val counted: Int,
    val missing: Int,
    val uncounted: Int,
    val totalValue: Money,
)
