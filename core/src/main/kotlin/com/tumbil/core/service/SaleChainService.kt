package com.tumbil.core.service

import com.tumbil.core.model.Deal
import com.tumbil.core.model.FollowUpTask
import com.tumbil.core.model.Invoice
import com.tumbil.core.model.InvoiceStatus
import com.tumbil.core.model.Money
import com.tumbil.core.model.Warranty
import com.tumbil.core.support.TimeSource
import kotlin.time.Duration.Companion.days

/** What a closed sale produced. */
data class ClosedSale(
    val deal: Deal,
    val warranty: Warranty,
    val invoice: Invoice,
    val followUp: FollowUpTask,
)

/**
 * Closes a sale in one deterministic chain: sell, warranty, GST invoice,
 * check-in follow-up.
 *
 * Retries are safe: a second sale is refused by the stage guard, and an
 * existing draft invoice for the deal is reused instead of duplicated.
 */
class SaleChainService(
    private val deals: DealService,
    private val invoices: InvoiceService,
    private val time: TimeSource,
) {

    /** Days until the buyer is checked in on. */
    private val checkInDays = 7

    /** Runs the chain and returns everything it created. */
    fun close(dealId: String, saleAmount: Money, abn: String = ""): ClosedSale {
        val warranty = deals.sell(dealId, saleAmount)
        val deal = deals.find(dealId)
            ?: throw IllegalArgumentException("Unknown deal $dealId")
        val invoice = invoices.all()
            .firstOrNull { it.dealId == dealId && it.status == InvoiceStatus.DRAFT }
            ?: invoices.createForDeal(dealId, abn)
        val followUp = deals.addFollowUp(
            title = "Check in with ${deal.buyerName}",
            dueAt = time.now() + checkInDays.days,
            dealId = dealId,
        )
        return ClosedSale(deal, warranty, invoice, followUp)
    }
}
