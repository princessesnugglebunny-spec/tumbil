package com.tumbil.app.marketplace

/**
 * Pure decisions for the Marketplace browser's site mode.
 *
 * Desktop is the default because the mobile Facebook site kept serving broken
 * or unsupported-browser pages in the WebView. Mobile stays one toggle away.
 */
object MarketplaceMode {

    /** Marketplace on the mobile site. */
    const val MOBILE_HOME = "https://m.facebook.com/marketplace/"

    /** Marketplace on the desktop site. */
    const val DESKTOP_HOME = "https://www.facebook.com/marketplace/"

    /** Facebook's web inbox, which works without the Messenger app. */
    const val MESSAGES = "https://www.facebook.com/messages/"

    /** The Marketplace inbox: buyer and seller chats about listings. */
    const val MARKETPLACE_INBOX = "https://www.facebook.com/marketplace/you/inbox/"

    /** Your listings, used when the inbox renders empty. */
    const val SELLING = "https://www.facebook.com/marketplace/you/selling/"

    /** Home URL for the current mode. */
    fun homeUrl(desktop: Boolean): String = if (desktop) DESKTOP_HOME else MOBILE_HOME

    /** Messenger web URL: always the desktop inbox so no app is required. */
    fun messagesUrl(): String = MESSAGES

    /** Marketplace chats URL. */
    fun marketplaceInboxUrl(): String = MARKETPLACE_INBOX

    /** Fallback when the inbox is blank. */
    fun sellingUrl(): String = SELLING

    /** True when opening chats requires switching to desktop first. */
    fun needsDesktopForChats(desktop: Boolean): Boolean = !desktop
}
