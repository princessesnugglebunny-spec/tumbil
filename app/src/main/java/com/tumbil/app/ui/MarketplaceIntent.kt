package com.tumbil.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** A URL the Marketplace WebView should open next (e.g. from a Sniper match). */
class MarketplaceIntent {

    /** Pending URL, observed by the Marketplace screen. */
    var pendingUrl by mutableStateOf<String?>(null)
        private set

    /** Asks the browser to open [url]. */
    fun open(url: String) {
        pendingUrl = url
    }

    /** Takes the pending URL and clears it. */
    fun consume(): String? {
        val url = pendingUrl
        pendingUrl = null
        return url
    }
}
