package com.tumbil.core.rules

import com.tumbil.core.model.Delivery
import com.tumbil.core.model.DeliveryStatus
import com.tumbil.core.model.FollowUpTask
import com.tumbil.core.model.Reminder
import com.tumbil.core.model.ReminderKind
import com.tumbil.core.model.Warranty
import com.tumbil.core.model.WarrantyStatus
import kotlin.time.Duration.Companion.days
import kotlinx.datetime.Instant

/**
 * Builds the reminders that deserve a notification.
 *
 * Everything due before `now + horizonDays` is included, overdue items first,
 * so the same list can drive the Today card and the background worker.
 */
object ReminderRules {

    /** Returns due reminders, sorted by due time. */
    fun due(
        now: Instant,
        horizonDays: Int = 3,
        followUps: List<FollowUpTask> = emptyList(),
        deliveries: List<Delivery> = emptyList(),
        warranties: List<Warranty> = emptyList(),
    ): List<Reminder> {
        require(horizonDays >= 0) { "Horizon cannot be negative" }
        val horizon = now + horizonDays.days
        val reminders = mutableListOf<Reminder>()
        followUps
            .filter { !it.done && it.dueAt <= horizon }
            .forEach { task ->
                reminders += Reminder(
                    kind = ReminderKind.FOLLOW_UP,
                    refId = task.id,
                    title = task.title,
                    detail = if (task.dueAt < now) "Overdue" else "Due ${task.dueAt.toString().take(16)}",
                    dueAt = task.dueAt,
                )
            }
        deliveries.forEach { delivery ->
            val scheduled = delivery.scheduledAt
            if (delivery.status != DeliveryStatus.SCHEDULED || scheduled == null || scheduled > horizon) {
                return@forEach
            }
            reminders += Reminder(
                kind = ReminderKind.DELIVERY,
                refId = delivery.id,
                title = "${delivery.method.label} handover",
                detail = delivery.address ?: "No address saved",
                dueAt = scheduled,
            )
        }
        warranties
            .filter { it.status == WarrantyStatus.ACTIVE && it.warrantyUntil <= horizon }
            .forEach { warranty ->
                reminders += Reminder(
                    kind = ReminderKind.WARRANTY,
                    refId = warranty.id,
                    title = "Warranty ending",
                    detail = "Ends ${warranty.warrantyUntil.toString().take(10)}",
                    dueAt = warranty.warrantyUntil,
                )
            }
        return reminders.sortedBy { it.dueAt }
    }
}
