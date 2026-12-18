package com.tumbil.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** A URL the research browser should open next. */
class ResearchIntent {

    /** Pending URL, observed by the research screen. */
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
