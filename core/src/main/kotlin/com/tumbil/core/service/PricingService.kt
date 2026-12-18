package com.tumbil.core.service

import com.tumbil.core.model.DealStage
import com.tumbil.core.model.Money
import com.tumbil.core.model.StockItem
import com.tumbil.core.rules.MoneyRules
import com.tumbil.core.rules.PriceIntelligence
import com.tumbil.core.rules.PricePosition
import com.tumbil.core.rules.PricePositionRules
import com.tumbil.core.rules.PriceSuggestion

/**
 * Builds price suggestions for a stock item from the app's own evidence:
 * sold deals of the same category and current Sniper matches.
 */
class PricingService(
    private val stock: StockRepository,
    private val sales: SalesRepository,
    private val jobs: JobRepository,
    private val sniper: SniperRepository,
) {

    /**
     * Suggests an asking price for [stockId].
     *
     * Cost basis is purchase + parts + labour. Comparables are sold deal
     * amounts and Sniper match prices for the same appliance category.
     */
    fun suggestFor(stockId: String): PriceSuggestion {
        val item = stock.find(stockId) ?: throw IllegalArgumentException("Unknown stock item $stockId")
        val job = jobs.findByStock(stockId)
        val cost = item.purchaseCost +
            MoneyRules.partsCost(job?.parts ?: emptyList()) +
            MoneyRules.laborCost(job?.laborMinutes ?: 0)
        return PriceIntelligence.suggest(cost, comparables(item))
    }

    /**
     * Where [stockId]'s asking price sits against the same evidence.
     *
     * Returns null when the item has no asking price or nothing to compare
     * against.
     */
    fun positionFor(stockId: String): PricePosition? {
        val item = stock.find(stockId) ?: throw IllegalArgumentException("Unknown stock item $stockId")
        val asking = item.salePrice ?: return null
        return PricePositionRules.position(asking, comparables(item))
    }

    /** Sold-deal amounts and Sniper prices for the item's category. */
    private fun comparables(item: StockItem): List<Money> {
        val soldPrices = sales.deals()
            .filter { it.stage == DealStage.SOLD }
            .mapNotNull { deal ->
                val amount = deal.saleAmount ?: return@mapNotNull null
                val category = deal.stockItemId?.let(stock::find)?.category ?: return@mapNotNull null
                if (category == item.category) amount else null
            }
        val searches = sniper.searches().associateBy { it.id }
        val marketPrices = sniper.matches()
            .filter { match -> searches[match.searchId]?.category == item.category }
            .mapNotNull { it.price }
        return soldPrices + marketPrices
    }

    /** Returns the median of the current comparables for [stockId], or null. */
    fun medianComparable(stockId: String): Money? {
        val suggestion = suggestFor(stockId)
        return if (suggestion.sampleSize == 0) null else suggestion.suggested
    }
}
