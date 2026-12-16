package com.tumbil.core.rules

import com.tumbil.core.model.Booking
import com.tumbil.core.model.BookingKind
import com.tumbil.core.model.Delivery
import com.tumbil.core.model.DeliveryStatus
import com.tumbil.core.model.FollowUpTask
import kotlin.time.Duration.Companion.days
import kotlinx.datetime.Instant

/** Upcoming deliveries and follow-ups as one timeline. */
object BookingRules {

    /**
     * Returns scheduled deliveries and open follow-ups between [now] and
     * [now] plus [horizonDays], soonest first.
     */
    fun upcoming(
        now: Instant,
        horizonDays: Int = 14,
        deliveries: List<Delivery> = emptyList(),
        followUps: List<FollowUpTask> = emptyList(),
    ): List<Booking> {
        require(horizonDays >= 0) { "Horizon cannot be negative" }
        val horizon = now + horizonDays.days
        val fromDeliveries = deliveries.mapNotNull { delivery ->
            val scheduled = delivery.scheduledAt ?: return@mapNotNull null
            if (delivery.status != DeliveryStatus.SCHEDULED || scheduled !in now..horizon) return@mapNotNull null
            Booking(
                kind = BookingKind.DELIVERY,
                refId = delivery.id,
                title = "${delivery.method.label} handover",
                detail = delivery.address ?: "No address saved",
                at = scheduled,
            )
        }
        val fromFollowUps = followUps
            .filter { !it.done && it.dueAt in now..horizon }
            .map {
                Booking(
                    kind = BookingKind.FOLLOW_UP,
                    refId = it.id,
                    title = it.title,
                    detail = "Follow-up",
                    at = it.dueAt,
                )
            }
        return (fromDeliveries + fromFollowUps).sortedBy { it.at }
    }
}
