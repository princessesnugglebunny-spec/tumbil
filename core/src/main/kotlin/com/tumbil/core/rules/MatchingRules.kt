package com.tumbil.core.rules

import com.tumbil.core.model.Deal
import com.tumbil.core.model.DealStage
import com.tumbil.core.model.StockItem

/** Matches stock to buyers who are already looking for it. */
object MatchingRules {

    /**
     * Returns deals that want [stock].
     *
     * A deal matches when its wanted serial equals the stock serial, or when the
     * wanted category equals the stock category and the wanted model (if any)
     * appears in the stock name. Sold and lost deals are ignored.
     */
    fun matchingDeals(stock: StockItem, deals: List<Deal>): List<Deal> = deals.filter { deal ->
        val open = deal.stage != DealStage.SOLD && deal.stage != DealStage.LOST
        open && when {
            !deal.wantedSerial.isNullOrBlank() && deal.wantedSerial == stock.serial -> true
            deal.wantedCategory == stock.category ->
                deal.wantedModel.isNullOrBlank() ||
                    stock.name.lowercase().contains(deal.wantedModel.lowercase())
            else -> false
        }
    }
}
