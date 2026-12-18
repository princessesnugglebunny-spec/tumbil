package com.tumbil.app.marketplace

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Site-mode decisions for the Marketplace browser. */
class MarketplaceModeTest {

    @Test
    fun `home follows the mode`() {
        assertEquals("https://www.facebook.com/marketplace/", MarketplaceMode.homeUrl(desktop = true))
        assertEquals("https://m.facebook.com/marketplace/", MarketplaceMode.homeUrl(desktop = false))
    }

    @Test
    fun `chats always use the desktop inbox`() {
        assertEquals("https://www.facebook.com/messages/", MarketplaceMode.messagesUrl())
        assertTrue(MarketplaceMode.needsDesktopForChats(desktop = false))
        assertFalse(MarketplaceMode.needsDesktopForChats(desktop = true))
        assertEquals("https://www.facebook.com/marketplace/you/inbox/", MarketplaceMode.marketplaceInboxUrl())
        assertEquals("https://www.facebook.com/marketplace/you/selling/", MarketplaceMode.sellingUrl())
    }
}
