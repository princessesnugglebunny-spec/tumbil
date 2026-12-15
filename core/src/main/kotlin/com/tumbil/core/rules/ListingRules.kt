package com.tumbil.core.rules

import com.tumbil.core.model.Job
import com.tumbil.core.model.Money
import com.tumbil.core.model.StockItem

/** Title, description and price generated for a Marketplace listing. */
data class ListingContent(
    val title: String,
    val description: String,
    val price: Money?,
)

/** Builds a Marketplace listing from stock and job state. */
object ListingRules {

    /**
     * Generates listing copy.
     *
     * The tested/partially-tested/untested wording and the repaired/fitted lines
     * are behavioural invariants carried over from myCRM.
     */
    fun generate(stock: StockItem, job: Job): ListingContent {
        val priceText = stock.salePrice?.aud() ?: "Price on request"
        val total = job.checklist.size
        val passed = job.passedChecks()
        val tested = when {
            total > 0 && passed == total -> "Tested"
            passed > 0 -> "Partially tested ($passed/$total)"
            else -> "Untested"
        }
        val title = listOf(
            stock.name,
            stock.condition.titleCase(),
            stock.category.label.titleCase(),
            "$tested ($priceText)",
        ).joinToString(" | ")

        val lines = mutableListOf(
            "${stock.name} (${stock.category.label}) \u2014 ${stock.condition}, serial ${stock.serial}.",
            "Checked $passed of $total items pass.",
        )
        val fixes = job.fixes()
        if (fixes.isNotEmpty()) lines += "Repaired: ${fixes.joinToString(", ")}."
        val fitted = job.fittedParts()
        if (fitted.isNotEmpty()) lines += "Parts fitted: ${fitted.joinToString(", ")}."
        lines += "${job.laborMinutes} min refurbishment logged. Collection only."
        return ListingContent(title = title, description = lines.joinToString("\n"), price = stock.salePrice)
    }

    /** Capitalises the first letter of every word. */
    private fun String.titleCase(): String =
        split(" ").joinToString(" ") { word -> word.replaceFirstChar(Char::uppercase) }
}
