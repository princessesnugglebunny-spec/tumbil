package com.tumbil.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.tumbil.core.rules.DeepLink

/** A record link the app should open next. */
class DeepLinkIntent {

    /** Pending link, observed by the navigation host. */
    var pending by mutableStateOf<DeepLink?>(null)
        private set

    /** Queues [link]. */
    fun open(link: DeepLink) {
        pending = link
    }

    /** Takes the pending link and clears it. */
    fun consume(): DeepLink? {
        val link = pending
        pending = null
        return link
    }
}
