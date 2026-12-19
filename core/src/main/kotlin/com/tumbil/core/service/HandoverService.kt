package com.tumbil.core.service

import com.tumbil.core.model.ApplianceCategory
import com.tumbil.core.model.Deal
import com.tumbil.core.model.Customer
import com.tumbil.core.model.DealStage
import com.tumbil.core.model.Delivery
import com.tumbil.core.model.DeliveryStatus
import com.tumbil.core.model.IdGenerator
import com.tumbil.core.model.Money
import com.tumbil.core.model.StockItem
import com.tumbil.core.model.WarrantyClaim
import com.tumbil.core.model.WarrantyStatus
import com.tumbil.core.support.TimeSource

/**
 * The handover side of a deal: trade-ins, warranty claims and no-shows.
 *
 * Kept apart from [DealService] so the pipeline logic stays about stages while
 * this service owns what happens when goods change hands.
 */
class HandoverService(
    private val sales: SalesRepository,
    private val stock: StockRepository,
    private val customers: CustomerRepository,
    private val stockService: StockService,
    private val ids: IdGenerator,
    private val time: TimeSource,
) {

    /**
     * Takes in the buyer's old unit as $0 stock linked to the deal.
     *
     * Returns the created stock item.
     */
    fun captureTradeIn(dealId: String, name: String, category: ApplianceCategory): StockItem {
        val deal = requireDeal(dealId)
        val item = stockService.add(
            name = name,
            purchaseCost = Money.ZERO,
            category = category,
            notes = "Trade-in for ${deal.buyerName}",
        )
        sales.saveDeal(deal.copy(tradeInStockId = item.id))
        return item
    }

    /**
     * Marks a delivery delivered.
     *
     * When the run was to remove the old unit and the deal has no trade-in
     * yet, the old unit is taken in as $0 stock and linked to the deal.
     */
    fun completeDelivery(deliveryId: String): Delivery {
        val delivery = sales.findDelivery(deliveryId)
            ?: throw IllegalArgumentException("Unknown delivery $deliveryId")
        val delivered = delivery.copy(status = DeliveryStatus.DELIVERED)
        sales.saveDelivery(delivered)
        if (delivery.removeOldUnit) {
            val deal = sales.findDeal(delivery.dealId)
            if (deal != null && deal.tradeInStockId == null) {
                val item = stockService.add(
                    name = "Old unit from ${deal.buyerName}",
                    purchaseCost = Money.ZERO,
                    notes = "Removed on delivery ${delivery.id}",
                )
                sales.saveDeal(deal.copy(tradeInStockId = item.id))
            }
        }
        return delivered
    }

    /** Records one claim against a warranty. */
    fun recordClaim(
        warrantyId: String,
        issue: String,
        resolution: String = "",
        cost: Money = Money.ZERO,
    ): WarrantyClaim {
        require(issue.isNotBlank()) { "Issue is required" }
        val warranty = sales.warranties().firstOrNull { it.id == warrantyId }
            ?: throw IllegalArgumentException("Unknown warranty $warrantyId")
        val claim = WarrantyClaim(
            id = ids.next(),
            warrantyId = warranty.id,
            at = time.now(),
            issue = issue.trim(),
            resolution = resolution.trim(),
            cost = cost,
        )
        sales.saveClaim(claim)
        if (warranty.status == WarrantyStatus.ACTIVE) {
            sales.saveWarranty(warranty.copy(status = WarrantyStatus.CLAIMED))
        }
        return claim
    }

    /**
     * Marks a deal lost after a no-show and raises the buyer's no-show count.
     *
     * Creates the customer record when the buyer is not known yet.
     */
    fun markNoShow(dealId: String, reason: String = "No-show"): Deal {
        val deal = requireDeal(dealId)
        require(deal.stage != DealStage.SOLD) { "A sold deal cannot be a no-show" }
        val existing = customers.all().firstOrNull { it.name.equals(deal.buyerName, ignoreCase = true) }
        val customer = existing ?: Customer(
            id = ids.next(),
            name = deal.buyerName,
            channel = deal.channel,
        )
        customers.save(customer.copy(noShowCount = customer.noShowCount + 1))
        val lost = deal.copy(stage = DealStage.LOST, lostReason = reason.trim())
        sales.saveDeal(lost)
        return lost
    }

    /** Returns the stock item taken in for [deal], if any. */
    fun tradeInFor(deal: Deal): StockItem? = deal.tradeInStockId?.let(stock::find)

    /** Returns the deal with [id] or throws. */
    private fun requireDeal(id: String): Deal =
        sales.findDeal(id) ?: throw IllegalArgumentException("Unknown deal $id")
}
