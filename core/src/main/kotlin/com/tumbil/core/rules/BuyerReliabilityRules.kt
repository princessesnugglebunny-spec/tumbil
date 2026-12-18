package com.tumbil.core.rules

/** How much to trust a buyer before releasing an address or holding stock. */
enum class BuyerRisk {
    /** A clean history. */
    TRUSTED,

    /** Nothing wrong yet. */
    OK,

    /** History says confirm more. */
    CAUTION,

    /** History says do not hold stock. */
    RISK,
}

/** A buyer's reliability with the evidence behind it. */
data class BuyerReliability(
    val score: Int,
    val risk: BuyerRisk,
    val reasons: List<String>,
)

/**
 * Scores a buyer from what actually happened in past threads.
 *
 * Completed deals build trust slowly; no-shows cost a lot; cancellations
 * cost a little. A buyer who never replies is a time sink and is marked down
 * even with no deals yet. The score is advice, never a block.
 */
object BuyerReliabilityRules {

    /** Base score for a buyer with no history. */
    const val BASE: Int = 50

    /** Assesses one buyer from their history. */
    fun assess(
        completedDeals: Int = 0,
        noShows: Int = 0,
        cancelledDeals: Int = 0,
        messages: Int = 0,
        replies: Int = 0,
    ): BuyerReliability {
        require(completedDeals >= 0) { "Completed deals cannot be negative" }
        require(noShows >= 0) { "No-shows cannot be negative" }
        require(cancelledDeals >= 0) { "Cancelled deals cannot be negative" }
        require(messages >= 0) { "Messages cannot be negative" }
        require(replies >= 0) { "Replies cannot be negative" }

        var score = BASE + minOf(completedDeals * 8, 32)
        score -= noShows * 20
        score -= cancelledDeals * 6
        val reasons = mutableListOf<String>()
        if (completedDeals > 0) reasons += "$completedDeals completed deal${if (completedDeals == 1) "" else "s"}"
        if (noShows > 0) reasons += "$noShows no-show${if (noShows == 1) "" else "s"}"
        if (cancelledDeals > 0) reasons += "$cancelledDeals cancelled"

        if (messages >= 2) {
            when {
                replies == 0 -> {
                    score -= 12
                    reasons += "never replies"
                }
                replies * 2 >= messages -> {
                    score += 8
                    reasons += "replies to most messages"
                }
            }
        }

        val bounded = score.coerceIn(0, 100)
        val risk = when {
            bounded >= 80 -> BuyerRisk.TRUSTED
            bounded >= 50 -> BuyerRisk.OK
            bounded >= 30 -> BuyerRisk.CAUTION
            else -> BuyerRisk.RISK
        }
        if (reasons.isEmpty()) reasons += "no history yet"
        return BuyerReliability(bounded, risk, reasons)
    }
}
