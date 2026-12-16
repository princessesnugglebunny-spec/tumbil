package com.tumbil.core.rules

import com.tumbil.core.model.CatalogPart
import com.tumbil.core.model.Conversation
import com.tumbil.core.model.ConversationStatus
import com.tumbil.core.model.Deal
import com.tumbil.core.model.DealStage
import com.tumbil.core.model.Delivery
import com.tumbil.core.model.Message
import com.tumbil.core.model.MessageDirection
import com.tumbil.core.model.StockItem
import com.tumbil.core.model.StockStatus
import com.tumbil.core.model.Warranty
import com.tumbil.core.model.WarrantyClaim
import com.tumbil.core.model.WarrantyStatus
import kotlin.time.Duration.Companion.days
import kotlinx.datetime.Instant

/** What a nudge is about. */
enum class NudgeKind {
    HANDOVER,
    BUYER_WAITING,
    WARRANTY_CLAIM,
    STALE_LISTING,
    LOW_PARTS,
    AGING_STOCK,
}

/** One prioritized suggestion for the operator. */
data class Nudge(
    val kind: NudgeKind,
    val refId: String,
    val title: String,
    val detail: String,
    val priority: Int,
)

/**
 * Builds the "what needs me" list.
 *
 * Deterministic and read-only: the app maps each kind to a screen.
 */
object NudgeRules {

    /** Returns at most [limit] nudges, most urgent first. */
    fun build(
        now: Instant,
        stock: List<StockItem> = emptyList(),
        deals: List<Deal> = emptyList(),
        deliveries: List<Delivery> = emptyList(),
        warranties: List<Warranty> = emptyList(),
        claims: List<WarrantyClaim> = emptyList(),
        conversations: List<Conversation> = emptyList(),
        messages: List<Message> = emptyList(),
        catalogParts: List<CatalogPart> = emptyList(),
        staffResponseMinutes: Int = 15,
        limit: Int = 5,
    ): List<Nudge> {
        require(limit > 0) { "Limit must be positive" }
        val nudges = mutableListOf<Nudge>()

        deals.filter {
            (it.stage == DealStage.DEPOSIT || it.stage == DealStage.RESERVED) &&
                it.deposit != null &&
                deliveries.none { delivery -> delivery.dealId == it.id }
        }.forEach {
            nudges += Nudge(
                NudgeKind.HANDOVER,
                it.id,
                "Handover: ${it.buyerName}",
                "Deposit taken \u2014 book pickup or delivery.",
                100,
            )
        }

        conversations.filter { it.status != ConversationStatus.CLOSED && !it.paused }.forEach { conversation ->
            val last = messages
                .filter { it.conversationId == conversation.id }
                .maxByOrNull { it.at } ?: return@forEach
            if (last.direction == MessageDirection.INBOUND &&
                (now - last.at).inWholeMinutes >= staffResponseMinutes
            ) {
                nudges += Nudge(
                    NudgeKind.BUYER_WAITING,
                    conversation.id,
                    "Reply to ${conversation.customerName}",
                    "\"${last.body.take(60)}\"",
                    90,
                )
            }
        }

        claims.filter { claim ->
            claim.resolution.isBlank() &&
                warranties.firstOrNull { it.id == claim.warrantyId }?.status == WarrantyStatus.CLAIMED
        }.forEach {
            nudges += Nudge(
                NudgeKind.WARRANTY_CLAIM,
                it.id,
                "Resolve warranty claim",
                it.issue.take(80),
                80,
            )
        }

        stock.filter { it.status == StockStatus.LISTED && it.createdAt < now - 14.days }.forEach {
            nudges += Nudge(
                NudgeKind.STALE_LISTING,
                it.id,
                "Relist or drop: ${it.name}",
                "Listed over 14 days ago.",
                60,
            )
        }

        catalogParts.filter { it.isLowStock() }.forEach {
            nudges += Nudge(
                NudgeKind.LOW_PARTS,
                it.id,
                "Low part: ${it.name}",
                "${it.stockQty} left in stock.",
                50,
            )
        }

        stock.filter { it.status == StockStatus.IN_STOCK && it.createdAt < now - 30.days }.forEach {
            nudges += Nudge(
                NudgeKind.AGING_STOCK,
                it.id,
                "Aging stock: ${it.name}",
                "In stock over 30 days.",
                40,
            )
        }

        return nudges
            .sortedWith(compareByDescending<Nudge> { it.priority }.thenBy { it.title })
            .take(limit)
    }
}
