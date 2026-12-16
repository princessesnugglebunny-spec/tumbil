package com.tumbil.core.model

import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable

/** A named group of customers derived from their records. */
@Serializable
data class Segment(
    val id: String,
    val name: String,
    val customerIds: List<String>,
)

/** Kinds of upcoming commitment. */
enum class BookingKind(val label: String) {
    DELIVERY("Delivery"),
    FOLLOW_UP("Follow-up"),
}

/** One upcoming commitment on the bookings timeline. */
@Serializable
data class Booking(
    val kind: BookingKind,
    val refId: String,
    val title: String,
    val detail: String,
    val at: Instant,
)
