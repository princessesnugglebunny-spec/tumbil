package com.tumbil.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** A URL the Marketplace WebView should open next (e.g. from a Sniper match). */
class MarketplaceIntent {

    /** Pending URL, observed by the Marketplace screen. */
    var pendingUrl by mutableStateOf<String?>(null)
        private set

    /** Whether the page should be imported once it loads. */
    var pendingImport by mutableStateOf(false)
        private set

    /** Asks the browser to open [url], optionally importing it after load. */
    fun open(url: String, importAfterLoad: Boolean = false) {
        pendingUrl = url
        pendingImport = importAfterLoad
    }

    /** Takes and clears the import flag. */
    fun consumeImport(): Boolean {
        val value = pendingImport
        pendingImport = false
        return value
    }

    /** Takes the pending URL and clears it. */
    fun consume(): String? {
        val url = pendingUrl
        pendingUrl = null
        return url
    }
}
