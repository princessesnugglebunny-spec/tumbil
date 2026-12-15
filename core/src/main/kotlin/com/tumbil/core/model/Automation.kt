package com.tumbil.core.model

import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable

/** Built-in automation that can run on a schedule. */
enum class AutomationKind(val id: String, val title: String, val description: String) {
    DEPOSIT_PICKUP(
        "deposit-pickup",
        "Deposit waiting pickup",
        "A deal has a deposit but no handover booked.",
    ),
    WARRANTY_EXPIRING(
        "warranty-expiring",
        "Warranty ending",
        "A warranty ends within 14 days.",
    ),
    BUYER_WAITING(
        "buyer-waiting",
        "Buyer waiting",
        "A buyer message has waited past the reply SLA.",
    ),
    LOW_PARTS(
        "low-parts",
        "Low parts",
        "A catalogue part is at or below 2 in stock.",
    ),
    AGING_STOCK(
        "aging-stock",
        "Aging stock",
        "Unlisted stock is over 30 days old.",
    ),
    DELIVERY_DUE(
        "delivery-due",
        "Delivery due",
        "A handover is scheduled within 2 days.",
    ),
}

/** Which automations are switched on. */
@Serializable
data class AutomationSettings(
    val enabledRuleIds: Set<String> = DEFAULT_ENABLED,
) {
    /** Returns true when [kind] may run. */
    fun isEnabled(kind: AutomationKind): Boolean = kind.id in enabledRuleIds

    /** Returns a copy with [kind] switched on or off. */
    fun with(kind: AutomationKind, enabled: Boolean): AutomationSettings = copy(
        enabledRuleIds = if (enabled) enabledRuleIds + kind.id else enabledRuleIds - kind.id,
    )

    companion object {
        /** Informative rules that are on for a new workspace. */
        val DEFAULT_ENABLED: Set<String> = setOf(
            AutomationKind.BUYER_WAITING.id,
            AutomationKind.WARRANTY_EXPIRING.id,
            AutomationKind.LOW_PARTS.id,
        )
    }
}

/** When each rule last fired for a subject, used to stop repeats. */
@Serializable
data class AutomationState(
    val lastFired: Map<String, Instant> = emptyMap(),
)

/** One thing an automation wants done. */
@Serializable
data class AutomationEffect(
    val ruleId: String,
    val ruleTitle: String,
    val subjectId: String,
    val title: String,
    val body: String,
    val createFollowUp: Boolean = false,
    val dealId: String? = null,
)

/** Effects to execute plus the state to persist. */
@Serializable
data class AutomationResult(
    val effects: List<AutomationEffect>,
    val state: AutomationState,
)
