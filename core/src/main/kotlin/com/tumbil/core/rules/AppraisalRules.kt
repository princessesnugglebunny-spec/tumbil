package com.tumbil.core.rules

import com.tumbil.core.model.Money

/** How a listing looks after the numbers are done. */
enum class AppraisalVerdict {
    /** You lose money at the asking price. */
    PASS,

    /** Profitable, but below a healthy margin. */
    THIN,

    /** Meets the target margin. */
    BUY,

    /** Meets the target and the buyer demand is there. */
    STRONG,
}

/** What one listing is worth to the business before buying it. */
data class Appraisal(
    val askingPrice: Money,
    val expectedResale: Money,
    val partsCost: Money,
    val labourCost: Money,
    val deliveryCost: Money,
    val totalCost: Money,
    val expectedProfit: Money,
    val marginPercent: Int,
    val maxOffer: Money,
    val headroom: Money,
    val flipScore: Int,
    val verdict: AppraisalVerdict,
    val reason: String,
)

/**
 * The buy box: what a flip is worth before any money leaves the account.
 *
 * Everything here is deterministic and in cents. The asking price and the
 * expected resale are the only required inputs; parts, labour and delivery
 * default to zero so a quick appraisal is one call.
 */
object AppraisalRules {

    /** Margin the business wants before it calls a flip a good one. */
    const val DEFAULT_TARGET_MARGIN_PERCENT: Int = 30

    /**
     * Appraises a listing.
     *
     * [demandScore] is 0..20 evidence that buyers want this category now
     * (wants, saved searches, chats); it lifts the flip score, never the price.
     * [maxOffer] is the highest price that still leaves the target margin.
     */
    fun appraise(
        askingPrice: Money,
        expectedResale: Money,
        partsCost: Money = Money.ZERO,
        labourCost: Money = Money.ZERO,
        deliveryCost: Money = Money.ZERO,
        targetMarginPercent: Int = DEFAULT_TARGET_MARGIN_PERCENT,
        demandScore: Int = 0,
    ): Appraisal {
        require(askingPrice.cents >= 0) { "Asking price cannot be negative" }
        require(expectedResale.cents >= 0) { "Expected resale cannot be negative" }
        require(partsCost.cents >= 0) { "Parts cost cannot be negative" }
        require(labourCost.cents >= 0) { "Labour cost cannot be negative" }
        require(deliveryCost.cents >= 0) { "Delivery cost cannot be negative" }
        require(targetMarginPercent in 0..90) { "Target margin must be 0..90" }

        val extraCost = partsCost + labourCost + deliveryCost
        val totalCost = askingPrice + extraCost
        val profit = expectedResale - totalCost
        val marginPercent = if (expectedResale.cents > 0) {
            ((profit.cents * 100) / expectedResale.cents).toInt()
        } else {
            0
        }
        val targetProfit = expectedResale.scaledBy(targetMarginPercent / 100.0)
        val maxOffer = (expectedResale - extraCost - targetProfit).atLeast(Money.ZERO)
        val headroom = maxOffer - askingPrice

        val marginPoints = marginPercent.coerceIn(0, 60)
        val demandPoints = demandScore.coerceIn(0, 20)
        val headroomPoints = when {
            headroom >= Money.of(50) -> 20
            headroom.cents >= 0 -> 10
            headroom >= Money.of(-50) -> 0
            else -> -10
        }
        val flipScore = (marginPoints + demandPoints + headroomPoints).coerceIn(0, 100)

        val verdict = when {
            profit.cents <= 0 -> AppraisalVerdict.PASS
            marginPercent < 15 -> AppraisalVerdict.THIN
            marginPercent < targetMarginPercent -> AppraisalVerdict.BUY
            demandScore >= 10 -> AppraisalVerdict.STRONG
            else -> AppraisalVerdict.BUY
        }

        val reason = when {
            profit.cents <= 0 -> "At ${askingPrice.aud()} you lose ${profit.negate().aud()} after costs"
            headroom.cents < 0 -> "You clear ${profit.aud()} (${marginPercent}%) but pay ${headroom.negate().aud()} over the max offer"
            else -> "You clear ${profit.aud()} (${marginPercent}%) with ${headroom.aud()} headroom"
        }

        return Appraisal(
            askingPrice = askingPrice,
            expectedResale = expectedResale,
            partsCost = partsCost,
            labourCost = labourCost,
            deliveryCost = deliveryCost,
            totalCost = totalCost,
            expectedProfit = profit,
            marginPercent = marginPercent,
            maxOffer = maxOffer,
            headroom = headroom,
            flipScore = flipScore,
            verdict = verdict,
            reason = reason,
        )
    }
}
