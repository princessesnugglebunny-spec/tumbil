package com.tumbil.core.rules

import com.tumbil.core.model.Money

/** The three numbers to take into a negotiation. */
data class OfferLadder(
    val opening: Money,
    val target: Money,
    val walkAway: Money,
    val discountPercent: Int,
    val reason: String,
)

/**
 * Builds an offer ladder from the buyer's side of a Marketplace listing.
 *
 * The longer an item sits, the more room the seller has. Demand tightens the
 * ladder again. [maxOffer] is the ceiling the business can pay and still make
 * its margin; when given, it caps both the target and the walk-away.
 *
 * Opening ≤ target ≤ walk-away always holds.
 */
object OfferLadderRules {

    /** Discount from asking at each age band, in percent. */
    private val BANDS = listOf(60 to 25, 30 to 20, 14 to 15, 3 to 10)

    /** Floor discount for a fresh listing. */
    private const val FRESH_DISCOUNT = 5

    /**
     * Builds a ladder for [askingPrice] listed [daysListed] ago.
     *
     * [demand] is 0..10 buyer interest; [maxOffer] is the most the business
     * may pay.
     */
    fun ladder(
        askingPrice: Money,
        daysListed: Int,
        demand: Int = 0,
        maxOffer: Money? = null,
    ): OfferLadder {
        require(askingPrice.cents >= 0) { "Asking price cannot be negative" }
        require(daysListed >= 0) { "Days listed cannot be negative" }
        require(demand >= 0) { "Demand cannot be negative" }
        require(maxOffer == null || maxOffer.cents >= 0) { "Max offer cannot be negative" }

        var discount = BANDS.firstOrNull { daysListed >= it.first }?.second ?: FRESH_DISCOUNT
        if (demand >= 3) discount -= 5
        if (demand >= 6) discount -= 5
        discount = discount.coerceIn(0, 40)

        var target = askingPrice.scaledBy(1 - discount / 100.0)
        val walkAway = maxOffer ?: target.scaledBy(1.10)
        if (target > walkAway) target = walkAway
        val opening = target.scaledBy(0.90)

        val reason = buildString {
            append("$daysListed days listed")
            if (demand > 0) append(", demand $demand")
            append(" \u2014 open ${opening.aud()}, target ${target.aud()}, walk away ${walkAway.aud()}")
        }
        return OfferLadder(
            opening = opening,
            target = target,
            walkAway = walkAway,
            discountPercent = discount,
            reason = reason,
        )
    }
}
