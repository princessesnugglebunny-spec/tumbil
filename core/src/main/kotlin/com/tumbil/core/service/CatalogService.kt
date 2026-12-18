package com.tumbil.core.service

import com.tumbil.core.model.ApplianceCategory
import com.tumbil.core.model.CatalogPart
import com.tumbil.core.model.IdGenerator
import com.tumbil.core.model.Money
import com.tumbil.core.rules.PartsReorderRules
import com.tumbil.core.rules.ReorderSuggestion

/** Maintains the workshop parts catalogue and its stock levels. */
class CatalogService(
    private val catalog: CatalogRepository,
    private val ids: IdGenerator,
) {

    /** Returns every catalogue part. */
    fun parts(): List<CatalogPart> = catalog.parts()

    /** Returns the part with [id], or null. */
    fun find(id: String): CatalogPart? = catalog.findPart(id)

    /** Adds a part to the catalogue. */
    fun add(
        name: String,
        category: ApplianceCategory = ApplianceCategory.GENERIC,
        cost: Money = Money.ZERO,
        supplier: String = "",
        stockQty: Int = 0,
        leadDays: Int = 3,
        partNumber: String = "",
        fitsModels: List<String> = emptyList(),
    ): CatalogPart {
        require(name.isNotBlank()) { "Part name is required" }
        require(stockQty >= 0) { "Stock quantity cannot be negative" }
        val part = CatalogPart(
            id = ids.next(),
            name = name.trim(),
            partNumber = partNumber,
            category = category,
            cost = cost,
            supplier = supplier,
            stockQty = stockQty,
            leadDays = leadDays,
            fitsModels = fitsModels,
        )
        catalog.savePart(part)
        return part
    }

    /** Adds [quantity] units to a part. */
    fun restock(id: String, quantity: Int): CatalogPart {
        require(quantity > 0) { "Quantity must be positive" }
        val part = requirePart(id)
        val updated = part.copy(stockQty = part.stockQty + quantity)
        catalog.savePart(updated)
        return updated
    }

    /** Removes [quantity] units from a part, refusing to go negative. */
    fun decrement(id: String, quantity: Int = 1): CatalogPart {
        require(quantity > 0) { "Quantity must be positive" }
        val part = requirePart(id)
        require(part.stockQty >= quantity) { "Not enough stock for ${part.name}" }
        val updated = part.copy(stockQty = part.stockQty - quantity)
        catalog.savePart(updated)
        return updated
    }

    /** Returns parts at or below [threshold] units. */
    fun lowStock(threshold: Int = 2): List<CatalogPart> = catalog.parts().filter { it.isLowStock(threshold) }

    /** Returns the parts to reorder, most urgent first, topped up to the target. */
    fun reorderSuggestions(threshold: Int = 2): List<ReorderSuggestion> =
        PartsReorderRules.suggest(catalog.parts(), threshold)

    /** Returns the part with [id] or throws. */
    private fun requirePart(id: String): CatalogPart =
        catalog.findPart(id) ?: throw IllegalArgumentException("Unknown catalogue part $id")
}
