package com.tumbil.core.rules

import com.tumbil.core.model.Money
import java.util.Locale

/** A delivery price with its parts shown. */
data class DeliveryQuote(
    val fee: Money,
    val base: Money,
    val distanceFee: Money,
    val surcharges: List<String>,
    val reason: String,
)

/**
 * Prices a delivery run from the operator's base.
 *
 * A callout covers the first [INCLUDED_KM], then every kilometre is billed.
 * Stairs and after-hours work are surcharges, not hidden in the rate. The
 * total rounds to the nearest dollar so quotes read like a tradie's quote.
 */
object DeliveryFeeRules {

    /** Callout for the first included kilometres. */
    val BASE: Money = Money(2500)

    /** Kilometres covered by the callout. */
    const val INCLUDED_KM: Double = 5.0

    /** Cents charged per kilometre beyond the callout. */
    const val PER_KM_CENTS: Long = 120

    /** Cents per flight of stairs. */
    const val STAIR_FLIGHT_CENTS: Long = 1000

    /** Cents for an evening or weekend run. */
    const val AFTER_HOURS_CENTS: Long = 1500

    /** Quotes a run of [distanceKm] with [stairFlights] and an after-hours flag. */
    fun quote(distanceKm: Double, stairFlights: Int = 0, afterHours: Boolean = false): DeliveryQuote {
        require(distanceKm >= 0) { "Distance cannot be negative" }
        require(stairFlights >= 0) { "Stair flights cannot be negative" }
        val billableKm = (distanceKm - INCLUDED_KM).coerceAtLeast(0.0)
        val distanceFee = Money(Math.round(billableKm * PER_KM_CENTS))
        val surcharges = buildList {
            if (stairFlights > 0) add("$stairFlights stair flight${if (stairFlights == 1) "" else "s"}")
            if (afterHours) add("after hours")
        }
        val raw = BASE + distanceFee +
            Money(stairFlights * STAIR_FLIGHT_CENTS) +
            Money(if (afterHours) AFTER_HOURS_CENTS else 0)
        val fee = Money(Math.round(raw.cents / 100.0) * 100)
        val km = String.format(Locale.US, "%.1f km", distanceKm)
        val reason = if (surcharges.isEmpty()) km else "$km \u00b7 ${surcharges.joinToString(", ")}"
        return DeliveryQuote(fee, BASE, distanceFee, surcharges, reason)
    }
}
