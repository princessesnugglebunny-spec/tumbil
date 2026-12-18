package com.tumbil.core.rules

import com.tumbil.core.model.ApplianceCategory
import com.tumbil.core.model.Money

/** One sold item's money, already resolved to a category. */
data class SoldLine(val category: ApplianceCategory, val revenue: Money, val profit: Money)

/** A week of money in one read. */
data class MoneyReview(
    val sold: Int,
    val revenue: Money,
    val profit: Money,
    val gstSetAside: Money,
    val deadStockValue: Money,
    val byCategory: Map<ApplianceCategory, Money>,
    val bestCategory: ApplianceCategory?,
    val headline: String,
)

/**
 * Reads a week of sales like a bookkeeper would: revenue, profit, the GST
 * that is not yours, and the cash still sitting in unsold stock.
 *
 * Prices are GST-inclusive, so the set-aside is one eleventh of revenue.
 */
object MoneyReviewRules {

    /** GST share of a GST-inclusive amount: 1/11. */
    const val GST_DIVISOR: Int = 11

    /** Builds the review from sold [lines] and the value of [deadStockValue]. */
    fun review(lines: List<SoldLine>, deadStockValue: Money = Money.ZERO): MoneyReview {
        require(deadStockValue.cents >= 0) { "Dead stock value cannot be negative" }
        val revenue = lines.fold(Money.ZERO) { sum, line -> sum + line.revenue }
        val profit = lines.fold(Money.ZERO) { sum, line -> sum + line.profit }
        val gst = Money((revenue.cents + GST_DIVISOR / 2) / GST_DIVISOR)
        val byCategory = lines.groupBy { it.category }
            .mapValues { (_, group) -> group.fold(Money.ZERO) { sum, line -> sum + line.profit } }
            .toSortedMap()
        val best = byCategory.entries
            .sortedWith(compareByDescending<Map.Entry<ApplianceCategory, Money>> { it.value }.thenBy { it.key.name })
            .firstOrNull()
            ?.key
        val headline = if (lines.isEmpty()) {
            "No sales this week"
        } else {
            "${lines.size} sold, ${profit.aud()} profit, ${gst.aud()} GST set aside"
        }
        return MoneyReview(
            sold = lines.size,
            revenue = revenue,
            profit = profit,
            gstSetAside = gst,
            deadStockValue = deadStockValue,
            byCategory = byCategory,
            bestCategory = best,
            headline = headline,
        )
    }
}
