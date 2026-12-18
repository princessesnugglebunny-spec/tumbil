package com.tumbil.core.agent

import com.tumbil.core.model.AgentIntent
import com.tumbil.core.model.AgentReply
import com.tumbil.core.model.DeliveryMethod
import com.tumbil.core.model.KnowledgeHit
import com.tumbil.core.model.Money
import com.tumbil.core.model.StockStatus
import kotlinx.datetime.Instant

/** Data the rule provider may use when answering. */
data class AgentFacts(
    val stockName: String? = null,
    val salePrice: Money? = null,
    val stockStatus: StockStatus? = null,
    val warrantyDays: Int? = null,
    val deliveryMethod: DeliveryMethod? = null,
    val pickupAt: Instant? = null,
    val knowledge: List<KnowledgeHit> = emptyList(),
)

/**
 * Deterministic first-pass agent: intent classification and a grounded reply.
 *
 * Always available, needs no key, and is the fallback when a network provider
 * fails. It never mutates data.
 */
class RuleProvider {

    /** Classifies [message] into an [AgentIntent] by keyword. */
    fun classify(message: String): AgentIntent {
        val text = message.lowercase()
        return when {
            listOf("price", "how much", "cost", "discount", "cheaper").any { it in text } ->
                AgentIntent.PRICE
            "deliver" in text -> AgentIntent.DELIVERY
            listOf("pickup", "pick up", "pick it up", "collect").any { it in text } -> AgentIntent.PICKUP
            listOf("warranty", "guarantee").any { it in text } -> AgentIntent.WARRANTY
            listOf("available", "still have", "in stock", "sold").any { it in text } ->
                AgentIntent.AVAILABILITY
            else -> AgentIntent.GENERAL
        }
    }

    /** Returns an intent, a grounded reply and follow-up suggestions. */
    fun respond(message: String, facts: AgentFacts = AgentFacts()): AgentReply {
        val intent = classify(message)
        val text = when (intent) {
            AgentIntent.PRICE -> facts.salePrice?.let { "It's listed at ${it.aud()}." }
                ?: "There's no price on it yet."
            AgentIntent.AVAILABILITY -> when (facts.stockStatus) {
                StockStatus.SOLD -> "That one has sold."
                null -> "I can't see that item right now."
                else -> "Yes, it's still available."
            }
            AgentIntent.WARRANTY -> facts.warrantyDays?.let {
                "It comes with a $it-day parts and labour warranty."
            } ?: "Warranty depends on the appliance type."
            AgentIntent.DELIVERY -> "Delivery can be arranged."
            AgentIntent.PICKUP -> "Pickup is available from the workshop."
            AgentIntent.GENERAL -> facts.knowledge.firstOrNull()?.let {
                "From your notes: ${it.text.take(160)}"
            } ?: "I can help with price, availability, delivery, pickup or warranty."
        }
        return AgentReply(intent = intent, text = text, suggestions = suggestionsFor(intent))
    }

    /** Returns short next-step suggestions for [intent]. */
    private fun suggestionsFor(intent: AgentIntent): List<String> = when (intent) {
        AgentIntent.PRICE -> listOf("Compare similar sold prices", "Draft a listing")
        AgentIntent.AVAILABILITY -> listOf("Open the job", "Mark as sold")
        AgentIntent.WARRANTY -> listOf("Open the warranty", "Create an invoice")
        AgentIntent.DELIVERY -> listOf("Schedule delivery", "Send the address")
        AgentIntent.PICKUP -> listOf("Schedule pickup", "Share directions")
        AgentIntent.GENERAL -> listOf("Show today's brief", "Search knowledge")
    }
}
