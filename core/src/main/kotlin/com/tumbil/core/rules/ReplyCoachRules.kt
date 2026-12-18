package com.tumbil.core.rules

import com.tumbil.core.model.Money

/** The shape of a drafted reply. */
enum class ReplyKind { AVAILABILITY, PRICE, PICKUP, QUESTION, DECLINE, NUDGE }

/** A reply drafted from facts. The operator still sends it. */
data class ReplyDraft(val kind: ReplyKind, val text: String, val facts: List<String>)

/**
 * Drafts a buyer reply from distilled [ChatFacts] and real workspace values.
 *
 * It never invents a fact: a missing item, price, suburb or pickup day leaves
 * that sentence out. It never sends anything.
 */
object ReplyCoachRules {

    /** Counter-offers land on A$5 steps so they read like prices. */
    private const val STEP_CENTS: Long = 500

    /**
     * Drafts a reply.
     *
     * [itemName], [askingPrice], [suburb] and [pickupWindow] come from the
     * workspace; when absent the draft simply says less.
     */
    fun draft(
        facts: ChatFacts,
        itemName: String? = null,
        askingPrice: Money? = null,
        suburb: String? = null,
        pickupWindow: String? = null,
    ): ReplyDraft {
        val name = itemName?.trim()?.takeIf { it.isNotEmpty() }
        val used = mutableListOf<String>()
        if (name != null) used += name
        if (askingPrice != null) used += askingPrice.aud()
        if (suburb != null) used += suburb
        if (pickupWindow != null) used += pickupWindow
        used += facts.scamSignals

        val kind = when (facts.intent) {
            ChatIntent.AVAILABILITY -> ReplyKind.AVAILABILITY
            ChatIntent.OFFER -> ReplyKind.PRICE
            ChatIntent.PICKUP -> ReplyKind.PICKUP
            ChatIntent.QUESTION -> ReplyKind.QUESTION
            ChatIntent.SCAM -> ReplyKind.DECLINE
            ChatIntent.OTHER -> ReplyKind.NUDGE
        }
        val text = when (kind) {
            ReplyKind.AVAILABILITY -> buildString {
                append("Yes, ${name ?: "it"} is still available.")
                if (askingPrice != null) append(" It is ${askingPrice.aud()}.")
                if (suburb != null) append(" Pickup is in $suburb.")
            }
            ReplyKind.PRICE -> counter(facts.offer, askingPrice, name)
            ReplyKind.PICKUP -> buildString {
                val day = pickupWindow ?: facts.pickup
                if (day != null) {
                    append("${day.replaceFirstChar { it.uppercase() }} works for pickup")
                } else {
                    append("Happy to arrange pickup")
                }
                if (suburb != null) append(" in $suburb")
                append(". What time suits you?")
            }
            ReplyKind.QUESTION ->
                "Happy to help with ${name ?: "it"}. What would you like to know \u2014 condition, size or warranty?"
            ReplyKind.DECLINE -> buildString {
                append("Thanks, but I can only meet in person and take cash or bank transfer at pickup.")
                if (facts.scamSignals.isNotEmpty()) {
                    val plain = facts.scamSignals.joinToString(", ") {
                        it.removePrefix("asks for ").removePrefix("wants ")
                    }
                    append(" I cannot do $plain.")
                }
            }
            ReplyKind.NUDGE ->
                "Thanks for reaching out about ${name ?: "the item"}. " +
                    "Is there anything you would like to know before you come and see it?"
        }
        return ReplyDraft(kind, text, used.distinct())
    }

    /** A counter between the offer and the asking price, in A$5 steps. */
    private fun counter(offer: Money?, asking: Money?, name: String?): String {
        if (offer == null || asking == null) {
            val about = name?.let { " on $it" }.orEmpty()
            return "Thanks for the offer$about. What did you have in mind?"
        }
        val midpoint = Money((offer.cents + asking.cents) / 2)
        val stepped = Money(((midpoint.cents + STEP_CENTS - 1) / STEP_CENTS) * STEP_CENTS)
        val counter = when {
            stepped < offer -> offer
            stepped > asking -> asking
            else -> stepped
        }
        return "Thanks for the ${offer.aud()} offer. I could do ${counter.aud()} if that works."
    }
}
