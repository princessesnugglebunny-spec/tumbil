package com.tumbil.app.marketplace

/**
 * The page currently open in the Marketplace WebView.
 *
 * The Copilot reads it so questions like "what is this listing?" have an
 * answer. Updated by the WebView, cleared when it is disposed.
 */
class MarketplacePageContext {

    @Volatile
    private var currentUrl: String? = null

    @Volatile
    private var currentText: String? = null

    /** Records the open page and its visible text (capped). */
    fun update(url: String, text: String?) {
        currentUrl = url
        currentText = text?.take(MAX_TEXT)
    }

    /** Forgets the page. */
    fun clear() {
        currentUrl = null
        currentText = null
    }

    /** URL of the open page, or null. */
    fun url(): String? = currentUrl

    /** Visible text of the open page, or null. */
    fun text(): String? = currentText

    private companion object {
        const val MAX_TEXT = 2000
    }
}
