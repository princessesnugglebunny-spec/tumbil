package com.tumbil.core.service

import com.tumbil.core.model.ApplianceCategory
import com.tumbil.core.model.ChecklistEntry
import com.tumbil.core.model.IdGenerator
import com.tumbil.core.model.Job
import com.tumbil.core.model.Money
import com.tumbil.core.model.StockItem
import com.tumbil.core.model.StockStatus
import com.tumbil.core.model.XpEventType
import com.tumbil.core.rules.ChecklistTemplates
import com.tumbil.core.support.ActivitySink
import com.tumbil.core.support.NoopActivitySink
import com.tumbil.core.support.TimeSource

/** Creates and maintains stock items together with their one-to-one refurb job. */
class StockService(
    private val stock: StockRepository,
    private val jobs: JobRepository,
    private val ids: IdGenerator,
    private val time: TimeSource,
    private val activity: ActivitySink = NoopActivitySink,
) {

    /**
     * Adds a stock item and opens its refurb job with the category checklist.
     *
     * Returns the stored item.
     */
    fun add(
        name: String,
        purchaseCost: Money,
        serial: String = "",
        condition: String = "used",
        category: ApplianceCategory = ApplianceCategory.GENERIC,
        location: String = "",
        salePrice: Money? = null,
        sourceListingUrl: String? = null,
        notes: String = "",
    ): StockItem {
        require(name.isNotBlank()) { "Stock name is required" }
        require(purchaseCost.cents >= 0) { "Purchase cost cannot be negative" }
        val now = time.now()
        val item = StockItem(
            id = ids.next(),
            name = name.trim(),
            serial = serial.trim(),
            purchaseCost = purchaseCost,
            condition = condition.trim(),
            category = category,
            location = location.trim(),
            salePrice = salePrice,
            sourceListingUrl = sourceListingUrl,
            notes = notes,
            createdAt = now,
        )
        stock.save(item)
        val checklist = ChecklistTemplates.forCategory(category).map { label ->
            ChecklistEntry(id = ids.next(), label = label)
        }
        jobs.save(
            Job(
                id = ids.next(),
                stockItemId = item.id,
                checklist = checklist,
                createdAt = now,
                updatedAt = now,
            ),
        )
        activity.record(XpEventType.STOCK_ADDED, item.name)
        return item
    }

    /** Returns every stock item. */
    fun all(): List<StockItem> = stock.all()

    /** Returns the item with [id], or null. */
    fun find(id: String): StockItem? = stock.find(id)

    /** Replaces [item]; the item must already exist. */
    fun update(item: StockItem) {
        require(stock.find(item.id) != null) { "Unknown stock item ${item.id}" }
        stock.save(item)
    }

    /** Sets the asking price of [id] and returns the updated item. */
    fun setSalePrice(id: String, price: Money): StockItem {
        val item = requireItem(id)
        val updated = item.copy(salePrice = price)
        stock.save(updated)
        return updated
    }

    /** Sets the lifecycle status of [id] and returns the updated item. */
    fun setStatus(id: String, status: StockStatus): StockItem {
        val item = requireItem(id)
        val updated = item.copy(status = status)
        stock.save(updated)
        return updated
    }

    /** Removes [id] from stock together with its refurb job. */
    fun delete(id: String) {
        jobs.findByStock(id)?.let { jobs.delete(it.id) }
        stock.delete(id)
    }

    /** Returns the item with [id] or throws [IllegalArgumentException]. */
    private fun requireItem(id: String): StockItem =
        stock.find(id) ?: throw IllegalArgumentException("Unknown stock item $id")
}
