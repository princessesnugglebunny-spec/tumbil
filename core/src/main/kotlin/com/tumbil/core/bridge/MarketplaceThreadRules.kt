package com.tumbil.core.bridge

/**
 * Decides whether a Messenger thread is a Marketplace conversation.
 *
 * Meta gives no clean flag to rely on, so the decision is evidence based:
 * a Marketplace marker or a known stock name is strong, an appliance word
 * together with a price is medium, and anything else is excluded. Tumbil only
 * wants the marketplace; a personal chat that mentions money must not enter
 * the CRM.
 */
object MarketplaceThreadRules {

    private val MARKERS = listOf("marketplace", "buy and sell", "listed on marketplace")

    private val APPLIANCES = listOf(
        "fridge", "washing machine", "washer", "dryer", "dishwasher",
        "oven", "freezer", "microwave",
    )

    private val PRICE = Regex("""(?:\$|A\$)\s?\d""")

    /**
     * True when [threadTitle] and [lastMessage] look like a Marketplace chat.
     *
     * [stockNames] are the operator's current stock titles; a match is strong
     * evidence that this is a buyer asking about one of them.
     */
    fun isMarketplace(
        threadTitle: String,
        lastMessage: String = "",
        stockNames: List<String> = emptyList(),
    ): Boolean {
        val haystack = "$threadTitle $lastMessage".lowercase()
        if (MARKERS.any { it in haystack }) return true
        if (matchesStock(haystack, stockNames)) return true
        return APPLIANCES.any { it in haystack } && PRICE.containsMatchIn(haystack)
    }

    /**
     * True when the thread names a stock item.
     *
     * A buyer rarely types the full title, so two significant words from it
     * are enough; a one-word title must be at least five characters and hit.
     */
    private fun matchesStock(haystack: String, stockNames: List<String>): Boolean =
        stockNames.any { name ->
            val tokens = name.lowercase()
                .split(Regex("[^a-z0-9]+"))
                .filter { it.length >= 3 }
            val hits = tokens.count { it in haystack }
            hits >= 2 || (tokens.size == 1 && tokens[0].length >= 5 && hits == 1)
        }
}
