package com.tumbil.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Title the current screen wants in the global agent bar.
 *
 * Screens set it while visible and clear it on dispose, so the bar falls back
 * to the route title.
 */
class AgentBarTitle {

    /** Current title, or null when the route title should be used. */
    var title by mutableStateOf<String?>(null)
        private set

    /** Optional second line. */
    var subtitle by mutableStateOf<String?>(null)
        private set

    /** Sets the title (null clears it). */
    fun set(title: String?, subtitle: String? = null) {
        this.title = title
        this.subtitle = subtitle
    }

    /** Clears the title only when it still belongs to [expected]. */
    fun clearIf(expected: String) {
        if (title == expected) set(null)
    }
}
