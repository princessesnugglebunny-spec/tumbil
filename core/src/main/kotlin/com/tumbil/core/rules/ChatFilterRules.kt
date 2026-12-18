package com.tumbil.core.rules


/**
 * Decides whether a Messenger thread row looks like a Marketplace chat.
 *
 * Keeps personal conversations out of the CRM when syncing the visible
 * thread list: a row counts when it names known stock, customer or buyer, or
 * when it reads like a listing conversation.
 */
object ChatFilterRules {

    private val signals = listOf(
        "marketplace",
        "still available",
        "is this available",
        "listing",
        "pick up",
        "pickup",
        "deliver",
        "deposit",
        "price",
        "fridge",
        "washer",
        "washing machine",
        "dryer",
        "dishwasher",
        "oven",
        "freezer",
    )

    private val price = Regex("""\$\s?\d""")

    /** True when [preview] looks like a buyer or seller chat. */
    fun isMarketplaceThread(preview: ThreadPreview, knownNames: Set<String> = emptySet()): Boolean {
        val text = "${preview.sender} ${preview.lastMessage}".lowercase()
        if (knownNames.any { it.isNotBlank() && text.contains(it.lowercase()) }) return true
        if (signals.any { it in text }) return true
        return price.containsMatchIn(text)
    }
}
