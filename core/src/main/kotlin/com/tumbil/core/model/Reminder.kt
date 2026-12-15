package com.tumbil.core.model

import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable

/** Kinds of time-based reminder Tumbil can raise. */
enum class ReminderKind(val label: String) {
    FOLLOW_UP("Follow-up"),
    DELIVERY("Delivery"),
    WARRANTY("Warranty"),
}

/** One thing that is due or nearly due. */
@Serializable
data class Reminder(
    val kind: ReminderKind,
    val refId: String,
    val title: String,
    val detail: String,
    val dueAt: Instant,
)
