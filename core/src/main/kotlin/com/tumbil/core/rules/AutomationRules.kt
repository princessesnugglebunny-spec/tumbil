package com.tumbil.core.rules

import com.tumbil.core.model.AutomationEffect
import com.tumbil.core.model.AutomationKind
import com.tumbil.core.model.AutomationResult
import com.tumbil.core.model.AutomationSettings
import com.tumbil.core.model.AutomationState
import com.tumbil.core.model.CatalogPart
import com.tumbil.core.model.Conversation
import com.tumbil.core.model.ConversationStatus
import com.tumbil.core.model.Deal
import com.tumbil.core.model.DealStage
import com.tumbil.core.model.Invoice
import com.tumbil.core.model.InvoiceStatus
import com.tumbil.core.model.Job
import com.tumbil.core.model.JobStage
import com.tumbil.core.model.Delivery
import com.tumbil.core.model.DeliveryStatus
import com.tumbil.core.model.Message
import com.tumbil.core.model.MessageDirection
import com.tumbil.core.model.StockItem
import com.tumbil.core.model.StockStatus
import com.tumbil.core.model.Warranty
import com.tumbil.core.model.WarrantyStatus
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlinx.datetime.Instant

/** Everything the automation engine may inspect. */
data class AutomationInputs(
    val deals: List<Deal> = emptyList(),
    val deliveries: List<Delivery> = emptyList(),
    val warranties: List<Warranty> = emptyList(),
    val conversations: List<Conversation> = emptyList(),
    val messages: List<Message> = emptyList(),
    val catalogParts: List<CatalogPart> = emptyList(),
    val stock: List<StockItem> = emptyList(),
    val invoices: List<Invoice> = emptyList(),
    val jobs: List<Job> = emptyList(),
    val staffResponseMinutes: Int = 15,
)

/**
 * Evaluates the built-in automations.
 *
 * Pure: it returns the effects to execute and the new dedupe state, and never
 * touches notifications or storage itself. A rule fires at most once per
 * subject per [cooldown].
 */
object AutomationRules {

    /** Returns the effects due at [now] and the state with them recorded. */
    fun evaluate(
        now: Instant,
        settings: AutomationSettings,
        state: AutomationState,
        inputs: AutomationInputs,
        cooldown: Duration = settings.cooldownHours.hours,
    ): AutomationResult {
        val fired = mutableMapOf<String, Instant>()
        val effects = mutableListOf<AutomationEffect>()

        fun offer(effect: AutomationEffect) {
            val key = "${effect.ruleId}:${effect.subjectId}"
            val last = state.lastFired[key]
            if (last != null && now - last < cooldown) return
            fired[key] = now
            effects += effect
        }

        if (settings.isEnabled(AutomationKind.DEPOSIT_PICKUP)) {
            inputs.deals
                .filter { it.stage == DealStage.DEPOSIT || it.stage == DealStage.RESERVED }
                .filter { deal -> inputs.deliveries.none { it.dealId == deal.id } }
                .forEach { deal ->
                    offer(
                        AutomationEffect(
                            ruleId = AutomationKind.DEPOSIT_PICKUP.id,
                            ruleTitle = AutomationKind.DEPOSIT_PICKUP.title,
                            subjectId = deal.id,
                            title = "Deposit waiting pickup: ${deal.buyerName}",
                            body = "Book the pickup or delivery for this deal.",
                            createFollowUp = true,
                            dealId = deal.id,
                        ),
                    )
                }
        }

        if (settings.isEnabled(AutomationKind.WARRANTY_EXPIRING)) {
            val horizon = now + settings.threshold(AutomationKind.WARRANTY_EXPIRING).days
            inputs.warranties
                .filter { it.status == WarrantyStatus.ACTIVE && it.warrantyUntil in now..horizon }
                .forEach { warranty ->
                    offer(
                        AutomationEffect(
                            ruleId = AutomationKind.WARRANTY_EXPIRING.id,
                            ruleTitle = AutomationKind.WARRANTY_EXPIRING.title,
                            subjectId = warranty.id,
                            title = "Warranty ending",
                            body = "Warranty ${warranty.id.take(8)} ends ${warranty.warrantyUntil.toString().take(10)}.",
                        ),
                    )
                }
        }

        if (settings.isEnabled(AutomationKind.BUYER_WAITING)) {
            inputs.conversations
                .filter { it.status != ConversationStatus.CLOSED && !it.paused }
                .forEach { conversation ->
                    val last = inputs.messages
                        .filter { it.conversationId == conversation.id }
                        .maxByOrNull { it.at }
                        ?: return@forEach
                    if (last.direction != MessageDirection.INBOUND) return@forEach
                    if ((now - last.at).inWholeMinutes < inputs.staffResponseMinutes) return@forEach
                    offer(
                        AutomationEffect(
                            ruleId = AutomationKind.BUYER_WAITING.id,
                            ruleTitle = AutomationKind.BUYER_WAITING.title,
                            subjectId = conversation.id,
                            title = "Buyer waiting: ${conversation.customerName}",
                            body = "No reply yet: \"${last.body.take(80)}\"",
                        ),
                    )
                }
        }

        if (settings.isEnabled(AutomationKind.LOW_PARTS)) {
            inputs.catalogParts
                .filter { it.isLowStock(settings.threshold(AutomationKind.LOW_PARTS)) }
                .forEach { part ->
                    offer(
                        AutomationEffect(
                            ruleId = AutomationKind.LOW_PARTS.id,
                            ruleTitle = AutomationKind.LOW_PARTS.title,
                            subjectId = part.id,
                            title = "Low part: ${part.name}",
                            body = "${part.stockQty} left \u2014 reorder from ${part.supplier.ifBlank { "your supplier" }}.",
                        ),
                    )
                }
        }

        if (settings.isEnabled(AutomationKind.AGING_STOCK)) {
            val cutoff = now - settings.threshold(AutomationKind.AGING_STOCK).days
            inputs.stock
                .filter { it.status == StockStatus.IN_STOCK && it.createdAt < cutoff }
                .forEach { item ->
                    val ageDays = (now - item.createdAt).inWholeDays.toInt()
                    val drop = item.salePrice?.let { price ->
                        PriceDropRules.suggest(price, ageDays, floor = item.purchaseCost)
                    }
                    val hint = drop?.takeIf { !it.amount.isZero() }?.let {
                        " Try ${it.suggested.aud()} (${it.amount.aud()} off)."
                    }.orEmpty()
                    offer(
                        AutomationEffect(
                            ruleId = AutomationKind.AGING_STOCK.id,
                            ruleTitle = AutomationKind.AGING_STOCK.title,
                            subjectId = item.id,
                            title = "Aging stock: ${item.name}",
                            body = "In stock since ${item.createdAt.toString().take(10)} \u2014 list it or let it go.$hint",
                        ),
                    )
                }
        }

        if (settings.isEnabled(AutomationKind.DELIVERY_DUE)) {
            val horizon = now + settings.threshold(AutomationKind.DELIVERY_DUE).days
            inputs.deliveries
                .filter { it.status == DeliveryStatus.SCHEDULED && it.scheduledAt != null && it.scheduledAt in now..horizon }
                .forEach { delivery ->
                    offer(
                        AutomationEffect(
                            ruleId = AutomationKind.DELIVERY_DUE.id,
                            ruleTitle = AutomationKind.DELIVERY_DUE.title,
                            subjectId = delivery.id,
                            title = "Handover due",
                            body = "${delivery.method.label} at ${delivery.scheduledAt.toString().take(16)}.",
                        ),
                    )
                }
        }

        if (settings.isEnabled(AutomationKind.STALE_LISTING)) {
            val days = settings.threshold(AutomationKind.STALE_LISTING)
            inputs.jobs
                .filter { it.stage == JobStage.LISTED && it.updatedAt <= now - days.days }
                .forEach { job ->
                    offer(
                        AutomationEffect(
                            ruleId = AutomationKind.STALE_LISTING.id,
                            ruleTitle = AutomationKind.STALE_LISTING.title,
                            subjectId = job.id,
                            title = "Stale listing",
                            body = "Listed for over $days days - consider a price drop or new photos.",
                        ),
                    )
                }
        }

        if (settings.isEnabled(AutomationKind.INVOICE_OVERDUE)) {
            val days = settings.threshold(AutomationKind.INVOICE_OVERDUE)
            inputs.invoices
                .filter { it.status == InvoiceStatus.ISSUED }
                .filter { invoice -> invoice.issuedAt?.let { it <= now - days.days } == true }
                .forEach { invoice ->
                    offer(
                        AutomationEffect(
                            ruleId = AutomationKind.INVOICE_OVERDUE.id,
                            ruleTitle = AutomationKind.INVOICE_OVERDUE.title,
                            subjectId = invoice.id,
                            title = "Invoice overdue: ${invoice.number}",
                            body = "${invoice.buyerName} owes ${invoice.totalIncGst().aud()}.",
                            dealId = invoice.dealId,
                        ),
                    )
                }
        }

        if (settings.isEnabled(AutomationKind.POST_SALE_FOLLOW_UP)) {
            val days = settings.threshold(AutomationKind.POST_SALE_FOLLOW_UP)
            inputs.deals
                .filter { it.stage == DealStage.SOLD && it.soldAt != null }
                .forEach { deal ->
                    val age = now - deal.soldAt!!
                    // One window, so a follow-up does not nag forever.
                    if (age < days.days || age >= (days + 7).days) return@forEach
                    offer(
                        AutomationEffect(
                            ruleId = AutomationKind.POST_SALE_FOLLOW_UP.id,
                            ruleTitle = AutomationKind.POST_SALE_FOLLOW_UP.title,
                            subjectId = deal.id,
                            title = "Follow up with ${deal.buyerName}",
                            body = "Ask how the appliance is going and for a review.",
                            createFollowUp = true,
                            dealId = deal.id,
                        ),
                    )
                }
        }

        return AutomationResult(
            effects = effects,
            state = AutomationState(lastFired = state.lastFired + fired),
        )
    }
}
