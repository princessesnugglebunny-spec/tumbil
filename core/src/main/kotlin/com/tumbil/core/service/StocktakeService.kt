package com.tumbil.core.service

import com.tumbil.core.model.IdGenerator
import com.tumbil.core.model.Money
import com.tumbil.core.model.StocktakeEntry
import com.tumbil.core.model.StocktakeSummary
import com.tumbil.core.support.TimeSource
import kotlinx.datetime.Instant

/** Counts physical stock and summarises a stocktake pass. */
class StocktakeService(
    private val stock: StockRepository,
    private val catalog: CatalogRepository,
    private val ids: IdGenerator,
    private val time: TimeSource,
) {

    /**
     * Records a count of [stockItemId] in [bay].
     *
     * A found item is also stamped as counted on the stock record.
     */
    fun count(stockItemId: String, bay: String = "", found: Boolean = true): StocktakeEntry {
        val item = stock.find(stockItemId)
            ?: throw IllegalArgumentException("Unknown stock item $stockItemId")
        val entry = StocktakeEntry(
            id = ids.next(),
            stockItemId = stockItemId,
            countedAt = time.now(),
            bay = bay.ifBlank { item.location },
            found = found,
        )
        catalog.saveStocktakeEntry(entry)
        if (found) stock.save(item.counted(entry.countedAt, entry.bay))
        return entry
    }

    /**
     * Summarises counts at or after [since].
     *
     * Counted is the number of distinct found items; missing is failed counts;
     * uncounted is stock with no found count; totalValue is purchase cost of
     * the counted items.
     */
    fun summary(since: Instant? = null): StocktakeSummary {
        val entries = catalog.stocktakeEntries().filter { since == null || it.countedAt >= since }
        val countedIds = entries.filter { it.found }.map { it.stockItemId }.toSet()
        val missing = entries.count { !it.found }
        val all = stock.all()
        val uncounted = all.count { it.id !in countedIds }
        val value = all.filter { it.id in countedIds }
            .fold(Money.ZERO) { sum, item -> sum + item.purchaseCost }
        return StocktakeSummary(
            counted = countedIds.size,
            missing = missing,
            uncounted = uncounted,
            totalValue = value,
        )
    }
}
