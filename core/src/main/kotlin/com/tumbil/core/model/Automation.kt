package com.tumbil.core.model

import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable

/**
 * Built-in automation that can run on a schedule.
 *
 * [defaultThreshold] and [thresholdUnit] describe the tunable limit; null
 * means the rule has nothing to tune.
 */
enum class AutomationKind(
    val id: String,
    val title: String,
    val description: String,
    val defaultThreshold: Int? = null,
    val thresholdUnit: String? = null,
) {
    DEPOSIT_PICKUP(
        "deposit-pickup",
        "Deposit waiting pickup",
        "A deal has a deposit but no handover booked.",
    ),
    WARRANTY_EXPIRING(
        "warranty-expiring",
        "Warranty ending",
        "A warranty is ending soon.",
        defaultThreshold = 14,
        thresholdUnit = "days",
    ),
    BUYER_WAITING(
        "buyer-waiting",
        "Buyer waiting",
        "A buyer message has waited past the reply SLA.",
    ),
    LOW_PARTS(
        "low-parts",
        "Low parts",
        "A catalogue part is running out.",
        defaultThreshold = 2,
        thresholdUnit = "in stock",
    ),
    AGING_STOCK(
        "aging-stock",
        "Aging stock",
        "Unlisted stock has been sitting too long.",
        defaultThreshold = 30,
        thresholdUnit = "days",
    ),
    DELIVERY_DUE(
        "delivery-due",
        "Delivery due",
        "A handover is coming up.",
        defaultThreshold = 2,
        thresholdUnit = "days",
    ),
    STALE_LISTING(
        "stale-listing",
        "Stale listing",
        "A listed job has not changed in a while.",
        defaultThreshold = 21,
        thresholdUnit = "days",
    ),
    INVOICE_OVERDUE(
        "invoice-overdue",
        "Invoice overdue",
        "An issued invoice is still unpaid.",
        defaultThreshold = 14,
        thresholdUnit = "days",
    ),
    POST_SALE_FOLLOW_UP(
        "post-sale-follow-up",
        "Post-sale follow-up",
        "A sold item is old enough to ask how it went.",
        defaultThreshold = 7,
        thresholdUnit = "days",
    ),
}

/** Which automations are switched on and how sensitive they are. */
@Serializable
data class AutomationSettings(
    val enabledRuleIds: Set<String> = DEFAULT_ENABLED,
    val thresholds: Map<String, Int> = emptyMap(),
    val cooldownHours: Int = DEFAULT_COOLDOWN_HOURS,
) {
    /** Returns true when [kind] may run. */
    fun isEnabled(kind: AutomationKind): Boolean = kind.id in enabledRuleIds

    /** Returns a copy with [kind] switched on or off. */
    fun with(kind: AutomationKind, enabled: Boolean): AutomationSettings = copy(
        enabledRuleIds = if (enabled) enabledRuleIds + kind.id else enabledRuleIds - kind.id,
    )

    /** Current threshold for [kind], falling back to its default. */
    fun threshold(kind: AutomationKind): Int =
        thresholds[kind.id] ?: kind.defaultThreshold ?: 0

    /** Returns a copy with [kind]'s threshold set to [value]. */
    fun withThreshold(kind: AutomationKind, value: Int): AutomationSettings {
        require(kind.defaultThreshold != null) { "${kind.title} has no threshold" }
        return copy(thresholds = thresholds + (kind.id to value.coerceAtLeast(1)))
    }

    /** Returns a copy with a new cooldown. */
    fun withCooldown(hours: Int): AutomationSettings =
        copy(cooldownHours = hours.coerceIn(1, 24 * 30))

    companion object {
        /** Hours a rule stays quiet per subject by default. */
        const val DEFAULT_COOLDOWN_HOURS: Int = 24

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
