package com.tumbil.core.model

import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable

/** One piece of second-hand whiteware tracked from purchase to sale. */
@Serializable
data class StockItem(
    val id: String,
    val name: String,
    val serial: String = "",
    val purchaseCost: Money,
    val condition: String = "used",
    val category: ApplianceCategory = ApplianceCategory.GENERIC,
    val status: StockStatus = StockStatus.IN_STOCK,
    val salePrice: Money? = null,
    val location: String = "",
    val lastCountedAt: Instant? = null,
    val sourceListingUrl: String? = null,
    val notes: String = "",
    val createdAt: Instant,
) {
    /** Returns a copy marked as counted at [at] in [bay]. */
    fun counted(at: Instant, bay: String = location): StockItem =
        copy(lastCountedAt = at, location = bay)
}

