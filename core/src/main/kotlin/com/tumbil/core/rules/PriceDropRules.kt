package com.tumbil.core.rules

import com.tumbil.core.model.Money

/** How much a price drop matters today. */
enum class PriceUrgency {
    /** Nothing to do yet. */
    NONE,

    /** Keep an eye on it. */
    WATCH,

    /** Drop it this week. */
    ACT,

    /** Drop it now; the stock is eating cash. */
    URGENT,
}

/** A suggested price cut with its evidence. */
data class PriceDrop(
    val current: Money,
    val suggested: Money,
    val amount: Money,
    val urgency: PriceUrgency,
    val reason: String,
)

/**
 * Ages stock out of the shed with a price cut instead of a shrug.
 *
 * The band is a function of days listed, softened when buyers are chatting
 * and sharpened when nobody is looking. A comparable median caps the
 * suggestion so the item never prices itself out of the market, and [floor]
 * (usually the money already in the item) stops it going below cost.
 */
object PriceDropRules {

    /** Days before the first cut is considered. */
    const val FIRST_DROP_DAYS: Int = 7

    /** Cuts per band, in percent. */
    private val BANDS = listOf(7 to 5, 14 to 10, 30 to 15, 60 to 20)

    /**
     * Suggests a cut for an item listed [ageDays] ago at [current].
     *
     * [comparableMedian] is the observed market price when known;
     * [chats] is inbound buyer interest; [views] is page views when known;
     * [floor] is the lowest acceptable price.
     */
    fun suggest(
        current: Money,
        ageDays: Int,
        comparableMedian: Money? = null,
        chats: Int = 0,
        views: Int = 0,
        floor: Money = Money.ZERO,
    ): PriceDrop {
        require(ageDays >= 0) { "Age cannot be negative" }
        require(chats >= 0) { "Chats cannot be negative" }
        require(views >= 0) { "Views cannot be negative" }
        require(current.cents >= 0) { "Price cannot be negative" }
        require(floor.cents >= 0) { "Floor cannot be negative" }

        if (current.isZero() || ageDays < FIRST_DROP_DAYS) {
            return PriceDrop(current, current, Money.ZERO, PriceUrgency.NONE, "Too fresh to discount")
        }

        var percent = BANDS.last { ageDays >= it.first }.second
        if (chats > 0) percent -= 5
        if (chats >= 3) percent -= 5
        if (ageDays >= 14 && views in 1..5) percent += 5
        percent = percent.coerceIn(0, 30)

        var suggested = current - current.scaledBy(percent / 100.0)
        if (comparableMedian != null && comparableMedian.cents > 0 && suggested > comparableMedian) {
            suggested = comparableMedian
        }
        suggested = suggested.atLeast(floor)
        if (suggested > current) suggested = current

        val amount = current - suggested
        val base = when {
            amount.isZero() -> PriceUrgency.NONE
            ageDays < 14 -> PriceUrgency.WATCH
            ageDays < 30 -> PriceUrgency.ACT
            else -> PriceUrgency.URGENT
        }
        val urgency = if (chats >= 3) lower(base) else base
        val interest = when {
            chats >= 3 -> "$chats chats"
            chats > 0 -> "$chats chat${if (chats == 1) "" else "s"}"
            else -> "no chats"
        }
        val market = comparableMedian?.let { ", market ${it.aud()}" }.orEmpty()
        val reason = if (amount.isZero()) {
            "$ageDays days listed, $interest$market \\u2014 already at the floor"
        } else {
            "$ageDays days listed, $interest$market \\u2014 cut ${percent}%"
        }
        return PriceDrop(current, suggested, amount, urgency, reason)
    }

    private fun lower(urgency: PriceUrgency): PriceUrgency = when (urgency) {
        PriceUrgency.URGENT -> PriceUrgency.ACT
        PriceUrgency.ACT -> PriceUrgency.WATCH
        PriceUrgency.WATCH, PriceUrgency.NONE -> PriceUrgency.NONE
    }
}
