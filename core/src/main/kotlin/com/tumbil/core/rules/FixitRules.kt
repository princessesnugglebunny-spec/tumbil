package com.tumbil.core.rules

import java.net.URLEncoder

/** Opens iFixit searches for an appliance or symptom. */
object FixitRules {

    /** iFixit's human search page. */
    const val SEARCH_BASE: String = "https://www.ifixit.com/Search?query="

    /** Search URL for [query]. */
    fun searchUrl(query: String): String =
        SEARCH_BASE + URLEncoder.encode(query.trim(), "UTF-8")

    /**
     * Query for an item: its name without a trailing price.
     *
     * "Westinghouse 350L fridge A$250" becomes "Westinghouse 350L fridge".
     */
    fun queryFor(itemName: String): String =
        itemName.replace(Regex("""\s*A?\$\s?\d[\d,]*(\.\d{1,2})?"""), "").trim()
}
