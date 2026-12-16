package com.tumbil.core.service

import com.tumbil.core.model.ApplianceCategory
import com.tumbil.core.model.Deal
import com.tumbil.core.model.DealStage
import com.tumbil.core.model.Delivery
import com.tumbil.core.model.DeliveryMethod
import com.tumbil.core.model.DeliveryStatus
import com.tumbil.core.model.FollowUpTask
import com.tumbil.core.model.IdGenerator
import com.tumbil.core.model.Money
import com.tumbil.core.model.StockStatus
import com.tumbil.core.model.Warranty
import com.tumbil.core.model.WarrantyStatus
import com.tumbil.core.model.XpEventType
import com.tumbil.core.rules.MoneyRules
import com.tumbil.core.rules.WarrantyRules
import com.tumbil.core.support.ActivitySink
import com.tumbil.core.support.NoopActivitySink
import com.tumbil.core.support.TimeSource
import kotlinx.datetime.Instant

/** Cost breakdown behind one deal. */
data class DealProfit(
    val saleAmount: Money,
    val purchaseCost: Money,
    val partsCost: Money,
    val laborCost: Money,
    val deliveryCost: Money,
) {
    /** Sum of every cost. */
    val totalCost: Money get() = purchaseCost + partsCost + laborCost + deliveryCost

    /** Sale minus total cost. */
    val profit: Money get() = saleAmount - totalCost
}

/** Runs the buyer pipeline: deals, deposits, deliveries, sales and warranties. */
class DealService(
    private val sales: SalesRepository,
    private val stock: StockRepository,
    private val jobs: JobRepository,
    private val ids: IdGenerator,
    private val time: TimeSource,
    private val activity: ActivitySink = NoopActivitySink,
) {

    /** Opens a deal for a buyer's wanted item. */
    fun create(
        buyerName: String,
        category: ApplianceCategory = ApplianceCategory.GENERIC,
        channel: String = "marketplace",
        model: String? = null,
        serial: String? = null,
        conversationId: String? = null,
    ): Deal {
        require(buyerName.isNotBlank()) { "Buyer name is required" }
        val deal = Deal(
            id = ids.next(),
            buyerName = buyerName.trim(),
            channel = channel,
            wantedCategory = category,
            wantedModel = model,
            wantedSerial = serial,
            conversationId = conversationId,
            createdAt = time.now(),
        )
        sales.saveDeal(deal)
        activity.record(XpEventType.DEAL_CREATED, deal.buyerName)
        return deal
    }

    /** Returns every deal. */
    fun deals(): List<Deal> = sales.deals()

    /** Returns the deal with [id], or null. */
    fun find(id: String): Deal? = sales.findDeal(id)

    /** Links stock to a deal and moves it to negotiation. */
    fun linkStock(dealId: String, stockItemId: String): Deal {
        val deal = requireDeal(dealId)
        require(stock.find(stockItemId) != null) { "Unknown stock item $stockItemId" }
        val updated = deal.copy(stockItemId = stockItemId, stage = DealStage.NEGOTIATING)
        sales.saveDeal(updated)
        return updated
    }

    /** Records a deposit and moves the deal to the deposit stage. */
    fun recordDeposit(
        dealId: String,
        amount: Money,
        method: String = "cash",
        at: Instant = time.now(),
    ): Deal {
        require(amount.cents > 0) { "Deposit must be positive" }
        val deal = requireDeal(dealId)
        require(deal.stage != DealStage.SOLD && deal.stage != DealStage.LOST) { "This deal is closed" }
        val updated = deal.copy(
            deposit = amount,
            depositAt = at,
            depositMethod = method,
            stage = DealStage.DEPOSIT,
        )
        sales.saveDeal(updated)
        activity.record(XpEventType.DEPOSIT_RECORDED, "${deal.buyerName} ${amount.aud()}")
        return updated
    }

    /** Schedules a pickup or delivery for a deal. */
    fun scheduleDelivery(
        dealId: String,
        method: DeliveryMethod = DeliveryMethod.PICKUP,
        address: String? = null,
        scheduledAt: Instant? = null,
        cost: Money = Money.ZERO,
        stairs: Boolean = false,
        removeOldUnit: Boolean = false,
    ): Delivery {
        requireDeal(dealId)
        val delivery = Delivery(
            id = ids.next(),
            dealId = dealId,
            method = method,
            address = address,
            scheduledAt = scheduledAt,
            cost = cost,
            stairs = stairs,
            removeOldUnit = removeOldUnit,
        )
        sales.saveDelivery(delivery)
        return delivery
    }

    /** Moves a delivery to [status]. */
    fun updateDelivery(deliveryId: String, status: DeliveryStatus): Delivery {
        val delivery = sales.findDelivery(deliveryId)
            ?: throw IllegalArgumentException("Unknown delivery $deliveryId")
        val updated = delivery.copy(status = status)
        sales.saveDelivery(updated)
        return updated
    }

    /** Attaches a proof photo path to a delivery. */
    fun attachProof(deliveryId: String, path: String): Delivery {
        val delivery = sales.findDelivery(deliveryId)
            ?: throw IllegalArgumentException("Unknown delivery $deliveryId")
        val updated = delivery.copy(proofPath = path)
        sales.saveDelivery(updated)
        return updated
    }

    /**
     * Completes a sale: marks stock sold, creates the warranty and closes the deal.
     *
     * Throws when no stock is linked or the sale amount is negative.
     */
    fun sell(dealId: String, saleAmount: Money): Warranty {
        require(saleAmount.cents >= 0) { "Sale amount cannot be negative" }
        val deal = requireDeal(dealId)
        require(deal.stage != DealStage.SOLD) { "This deal is already sold" }
        val stockId = deal.stockItemId ?: throw IllegalStateException("Link stock before selling")
        val item = stock.find(stockId) ?: throw IllegalArgumentException("Unknown stock item $stockId")
        val now = time.now()
        stock.save(item.copy(status = StockStatus.SOLD))
        val warranty = Warranty(
            id = ids.next(),
            stockItemId = stockId,
            dealId = dealId,
            soldAt = now,
            warrantyUntil = WarrantyRules.until(now, item.category),
            terms = WarrantyRules.terms(item.category),
        )
        sales.saveWarranty(warranty)
        sales.saveDeal(deal.copy(stage = DealStage.SOLD, saleAmount = saleAmount, soldAt = now))
        activity.record(XpEventType.SALE_COMPLETED, "${deal.buyerName} ${saleAmount.aud()}")
        return warranty
    }

    /**
     * Marks a deal lost with a reason.
     *
     * A sold deal cannot be lost.
     */
    fun lose(dealId: String, reason: String): Deal {
        require(reason.isNotBlank()) { "A reason is required" }
        val deal = requireDeal(dealId)
        require(deal.stage != DealStage.SOLD) { "A sold deal cannot be lost" }
        val updated = deal.copy(stage = DealStage.LOST, lostReason = reason.trim())
        sales.saveDeal(updated)
        return updated
    }

    /** Returns the cost and profit breakdown for a deal. */
    fun profit(dealId: String): DealProfit {
        val deal = requireDeal(dealId)
        val item = deal.stockItemId?.let(stock::find)
        val job = deal.stockItemId?.let(jobs::findByStock)
        val delivery = sales.deliveries(dealId).fold(Money.ZERO) { sum, entry -> sum + entry.cost }
        return DealProfit(
            saleAmount = deal.saleAmount ?: item?.salePrice ?: Money.ZERO,
            purchaseCost = item?.purchaseCost ?: Money.ZERO,
            partsCost = MoneyRules.partsCost(job?.parts ?: emptyList()),
            laborCost = MoneyRules.laborCost(job?.laborMinutes ?: 0),
            deliveryCost = delivery,
        )
    }

    /** Returns every delivery. */
    fun deliveries(): List<Delivery> = sales.deliveries()

    /** Returns every warranty. */
    fun warranties(): List<Warranty> = sales.warranties()

    /** Marks [warrantyId] claimed. */
    fun markWarrantyClaimed(warrantyId: String): Warranty {
        val warranty = sales.warranties().firstOrNull { it.id == warrantyId }
            ?: throw IllegalArgumentException("Unknown warranty $warrantyId")
        val updated = warranty.copy(status = WarrantyStatus.CLAIMED)
        sales.saveWarranty(updated)
        return updated
    }

    /** Adds a manual follow-up task. */
    fun addFollowUp(title: String, dueAt: Instant, dealId: String? = null): FollowUpTask {
        require(title.isNotBlank()) { "Follow-up title is required" }
        val task = FollowUpTask(id = ids.next(), title = title.trim(), dueAt = dueAt, dealId = dealId)
        sales.saveFollowUp(task)
        return task
    }

    /** Returns every follow-up task. */
    fun followUps(): List<FollowUpTask> = sales.followUps()

    /** Marks a follow-up done. */
    fun completeFollowUp(id: String): FollowUpTask {
        val task = sales.followUps().firstOrNull { it.id == id }
            ?: throw IllegalArgumentException("Unknown follow-up $id")
        val updated = task.copy(done = true)
        sales.saveFollowUp(updated)
        return updated
    }

    /** Returns the deal with [id] or throws [IllegalArgumentException]. */
    private fun requireDeal(id: String): Deal =
        sales.findDeal(id) ?: throw IllegalArgumentException("Unknown deal $id")
}
