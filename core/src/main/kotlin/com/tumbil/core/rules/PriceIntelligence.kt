package com.tumbil.core.rules

import com.tumbil.core.model.Money

/** How much evidence stands behind a price suggestion. */
enum class PriceConfidence { HIGH, MEDIUM, LOW, NONE }

/** A suggested asking price with its range and evidence. */
data class PriceSuggestion(
    val suggested: Money,
    val low: Money,
    val high: Money,
    val sampleSize: Int,
    val confidence: PriceConfidence,
    val reason: String,
)

/**
 * Median-based asking-price suggestion.
 *
 * Comparables are observed prices for the same appliance category (sold deals
 * and current Marketplace matches). The suggestion never drops below the money
 * already in the item.
 */
object PriceIntelligence {

    /** Comparables needed for high confidence. */
    const val HIGH_SAMPLES: Int = 5

    /** Comparables needed for medium confidence. */
    const val MEDIUM_SAMPLES: Int = 3

    /**
     * Suggests a price from [cost] already in the item and [comparables].
     *
     * Without comparables it falls back to a cost-plus starting point.
     */
    fun suggest(cost: Money, comparables: List<Money>): PriceSuggestion {
        val sorted = comparables.filter { it.cents > 0 }.sorted()
        if (sorted.isEmpty()) {
            val fallback = (cost * 2).atLeast(cost + Money.of(40))
            return PriceSuggestion(
                suggested = fallback,
                low = cost,
                high = fallback,
                sampleSize = 0,
                confidence = PriceConfidence.NONE,
                reason = "No comparables yet \u2014 cost-plus starting point",
            )
        }
        val median = percentile(sorted, 0.5)
        val low = percentile(sorted, 0.25).atLeast(cost)
        val high = percentile(sorted, 0.75)
        val suggested = median.atLeast(cost)
        val confidence = when {
            sorted.size >= HIGH_SAMPLES -> PriceConfidence.HIGH
            sorted.size >= MEDIUM_SAMPLES -> PriceConfidence.MEDIUM
            else -> PriceConfidence.LOW
        }
        return PriceSuggestion(
            suggested = suggested,
            low = low,
            high = high,
            sampleSize = sorted.size,
            confidence = confidence,
            reason = "From ${sorted.size} comparable price${if (sorted.size == 1) "" else "s"}",
        )
    }

    /** Nearest-rank [fraction] of an already sorted non-empty list. */
    fun percentile(sorted: List<Money>, fraction: Double): Money {
        require(sorted.isNotEmpty()) { "No values to rank" }
        require(fraction in 0.0..1.0) { "Fraction must be between 0 and 1" }
        val index = ((sorted.size - 1) * fraction).toInt()
        return sorted[index]
    }
}
