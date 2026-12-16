package com.tumbil.core.model

import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable

/** A buyer enquiry tracking what they want and what they paid. */
@Serializable
data class Deal(
    val id: String,
    val buyerName: String,
    val channel: String = "marketplace",
    val wantedCategory: ApplianceCategory = ApplianceCategory.GENERIC,
    val wantedModel: String? = null,
    val wantedSerial: String? = null,
    val conversationId: String? = null,
    val stockItemId: String? = null,
    val stage: DealStage = DealStage.ENQUIRY,
    val deposit: Money? = null,
    val depositAt: Instant? = null,
    val depositMethod: String? = null,
    val pickupAt: Instant? = null,
    val saleAmount: Money? = null,
    val soldAt: Instant? = null,
    val lostReason: String? = null,
    val tradeInStockId: String? = null,
    val createdAt: Instant,
)

/** A pickup or delivery arrangement for a deal. */
@Serializable
data class Delivery(
    val id: String,
    val dealId: String,
    val method: DeliveryMethod = DeliveryMethod.PICKUP,
    val address: String? = null,
    val scheduledAt: Instant? = null,
    val cost: Money = Money.ZERO,
    val status: DeliveryStatus = DeliveryStatus.SCHEDULED,
    val proofPath: String? = null,
    val stairs: Boolean = false,
    val removeOldUnit: Boolean = false,
)

/** After-sale warranty for one sold item. */
@Serializable
data class Warranty(
    val id: String,
    val stockItemId: String,
    val dealId: String,
    val soldAt: Instant,
    val warrantyUntil: Instant,
    val terms: String = "90-day parts and labour",
    val status: WarrantyStatus = WarrantyStatus.ACTIVE,
)

/** One claim against a warranty. */
@Serializable
data class WarrantyClaim(
    val id: String,
    val warrantyId: String,
    val at: Instant,
    val issue: String,
    val resolution: String = "",
    val cost: Money = Money.ZERO,
)

/** A manual follow-up task, optionally tied to a deal. */
@Serializable
data class FollowUpTask(
    val id: String,
    val title: String,
    val dueAt: Instant,
    val done: Boolean = false,
    val dealId: String? = null,
)
