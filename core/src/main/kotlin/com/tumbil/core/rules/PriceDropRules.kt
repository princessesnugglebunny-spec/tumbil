package com.tumbil.core.rules

import com.tumbil.core.model.Money

/** A price-drop suggestion for aging stock. */
data class PriceDrop(
    val daysListed: Int,
    val current: Money,
    val suggested: Money,
    val reason: String,
)

/** Suggests price drops when stock sits without interest. */
object PriceDropRules {

    /** Days before the first drop. */
    const val FIRST_DAYS: Int = 14

    /** Days before the second, bigger drop. */
    const val SECOND_DAYS: Int = 30

    private const val FIRST_DROP = 0.10

    private const val SECOND_DROP = 0.15

    /**
     * Suggests a drop for [price] after [days] with no [interest]
     * (matches, views or deals), or null.
     */
    fun suggest(days: Int, price: Money?, interest: Int = 0): PriceDrop? {
        if (price == null || price.cents <= 0) return null
        if (interest > 0) return null
        val (threshold, fraction) = when {
            days >= SECOND_DAYS -> SECOND_DAYS to SECOND_DROP
            days >= FIRST_DAYS -> FIRST_DAYS to FIRST_DROP
            else -> return null
        }
        return PriceDrop(
            daysListed = days,
            current = price,
            suggested = price - price.scaledBy(fraction),
            reason = "$days days listed, no interest (${(fraction * 100).toInt()}% off)",
        )
    }
}
