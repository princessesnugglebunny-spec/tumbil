package com.tumbil.core.rules

import com.tumbil.core.model.Money

/** Where an asking price sits against the market. */
enum class PricePositionBand {
    /** Under the bottom quarter. */
    BELOW,

    /** Inside the middle band. */
    FAIR,

    /** Over the top quarter. */
    ABOVE,
}

/** A price's position with the band it came from. */
data class PricePosition(
    val band: PricePositionBand,
    val percentile: Int,
    val median: Money,
    val low: Money,
    val high: Money,
    val reason: String,
)

/**
 * Places an asking price in the market it is competing in.
 *
 * Comparables are the same evidence the price suggestion uses (sold deals
 * and current Marketplace matches). The band is the interquartile range:
 * below it means money is being left on the table, above it means fewer
 * messages. Null when there is nothing to compare against.
 */
object PricePositionRules {

    /** Positions [asking] against [comparables], or null without evidence. */
    fun position(asking: Money, comparables: List<Money>): PricePosition? {
        require(asking.cents >= 0) { "Asking price cannot be negative" }
        val sorted = comparables.filter { it.cents > 0 }.sorted()
        if (sorted.isEmpty()) return null
        val median = PriceIntelligence.percentile(sorted, 0.5)
        val low = PriceIntelligence.percentile(sorted, 0.25)
        val high = PriceIntelligence.percentile(sorted, 0.75)
        val below = sorted.count { it < asking }
        val percentile = below * 100 / sorted.size
        val band = when {
            asking < low -> PricePositionBand.BELOW
            asking > high -> PricePositionBand.ABOVE
            else -> PricePositionBand.FAIR
        }
        val reason = when (band) {
            PricePositionBand.BELOW ->
                "${asking.aud()} is under the ${low.aud()} quarter \u2014 room to ask more"
            PricePositionBand.FAIR ->
                "${asking.aud()} sits in the ${low.aud()}..${high.aud()} band"
            PricePositionBand.ABOVE ->
                "${asking.aud()} is over the ${high.aud()} quarter \u2014 expect fewer messages"
        }
        return PricePosition(band, percentile, median, low, high, reason)
    }
}
