package com.tumbil.core.rules

import com.tumbil.core.model.ActionProposal
import com.tumbil.core.model.Conversation
import com.tumbil.core.model.ConversationStatus
import com.tumbil.core.model.Deal
import com.tumbil.core.model.DealStage
import com.tumbil.core.model.Delivery
import com.tumbil.core.model.Message
import com.tumbil.core.model.MessageDirection
import com.tumbil.core.model.ProposalStatus
import com.tumbil.core.model.Warranty
import com.tumbil.core.model.WarrantyClaim
import com.tumbil.core.model.WarrantyStatus
import kotlin.time.Duration.Companion.days
import kotlinx.datetime.Instant

/** A mutating tool the agent wants to run on its own initiative. */
data class ProposedAction(
    val toolName: String,
    val summary: String,
    val arguments: Map<String, String>,
)

/**
 * Turns waiting work into agent proposals.
 *
 * Deterministic and read-only; the caller decides whether to queue them as
 * approval tickets or run them under autopilot.
 */
object ProactiveRules {

    /** Returns at most [limit] proposals, most urgent first. */
    fun build(
        now: Instant,
        deals: List<Deal> = emptyList(),
        deliveries: List<Delivery> = emptyList(),
        warranties: List<Warranty> = emptyList(),
        claims: List<WarrantyClaim> = emptyList(),
        conversations: List<Conversation> = emptyList(),
        messages: List<Message> = emptyList(),
        staffResponseMinutes: Int = 15,
        limit: Int = 3,
    ): List<ProposedAction> {
        require(limit > 0) { "Limit must be positive" }
        val actions = mutableListOf<ProposedAction>()

        deals
            .filter { it.stage == DealStage.DEPOSIT && deliveries.none { delivery -> delivery.dealId == it.id } }
            .forEach { deal ->
                actions += ProposedAction(
                    toolName = "followup.create",
                    summary = "Book handover for ${deal.buyerName}",
                    arguments = mapOf(
                        "title" to "Book handover for ${deal.buyerName}",
                        "dueAt" to (now + 1.days).toString(),
                        "dealId" to deal.id,
                    ),
                )
            }

        claims
            .filter { claim ->
                claim.resolution.isBlank() &&
                    warranties.firstOrNull { it.id == claim.warrantyId }?.status == WarrantyStatus.CLAIMED
            }
            .forEach { claim ->
                val title = "Resolve claim: ${claim.issue.take(40)}"
                actions += ProposedAction(
                    toolName = "followup.create",
                    summary = title,
                    arguments = mapOf("title" to title, "dueAt" to (now + 1.days).toString()),
                )
            }

        conversations
            .filter { it.status != ConversationStatus.CLOSED && !it.paused }
            .forEach { conversation ->
                val last = messages
                    .filter { it.conversationId == conversation.id }
                    .maxByOrNull { it.at } ?: return@forEach
                if (last.direction == MessageDirection.INBOUND &&
                    (now - last.at).inWholeMinutes >= staffResponseMinutes
                ) {
                    val title = "Reply to ${conversation.customerName}"
                    actions += ProposedAction(
                        toolName = "followup.create",
                        summary = title,
                        arguments = mapOf("title" to title, "dueAt" to now.toString()),
                    )
                }
            }

        return actions.distinctBy { it.summary }.take(limit)
    }

    /**
     * Drops actions that are already queued as pending proposals.
     *
     * The daily pass runs repeatedly, so the same action must not stack up.
     */
    fun pending(
        actions: List<ProposedAction>,
        proposals: List<ActionProposal>,
    ): List<ProposedAction> = actions.filter { action ->
        proposals.none {
            it.status == ProposalStatus.PENDING &&
                it.toolName == action.toolName &&
                it.arguments == action.arguments
        }
    }
}
