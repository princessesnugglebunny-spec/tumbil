package com.tumbil.core.rules

import java.net.URLEncoder

/** Builds and vets web-research URLs for appliance lookups. */
object ResearchRules {

    /** Keyless search endpoint (DuckDuckGo's HTML page works in a WebView). */
    const val SEARCH_BASE: String = "https://html.duckduckgo.com/html/?q="

    /** URL-encodes [query] into a search URL. */
    fun searchUrl(query: String): String =
        SEARCH_BASE + URLEncoder.encode(query.trim(), "UTF-8")

    /** Search query for an appliance and topic, e.g. "Westinghouse WBB3700 fault code". */
    fun queryFor(appliance: String, topic: String = "specs"): String =
        listOf(appliance.trim(), topic.trim()).filter { it.isNotEmpty() }.joinToString(" ")

    /** True for plain web URLs we are willing to load (http/https only). */
    fun isResearchUrl(url: String): Boolean {
        val lower = url.trim().lowercase()
        return lower.startsWith("https://") || lower.startsWith("http://")
    }
}
