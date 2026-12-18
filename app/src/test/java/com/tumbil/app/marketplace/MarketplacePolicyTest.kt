package com.tumbil.app.marketplace

import java.net.URI
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** The Marketplace allowlist and bounce policy. */
class MarketplacePolicyTest {

    private fun policy(
        loggedIn: Boolean = true,
        allowMessages: Boolean = true,
        rootUntil: Long = 0L,
    ) = MarketplacePolicy(
        allowMessages = allowMessages,
        loggedIn = { loggedIn },
        allowRootUntil = { rootUntil },
        now = { 1_000L },
    )

    @Test
    fun `marketplace, search, photo and login paths are allowed`() {
        val policy = policy()
        listOf(
            "https://m.facebook.com/marketplace/",
            "https://m.facebook.com/marketplace/item/123/",
            "https://m.facebook.com/search/?q=fridge",
            "https://m.facebook.com/photo/?fbid=1",
            "https://m.facebook.com/login/?next=x",
            "https://m.facebook.com/checkpoint/1",
            "https://m.facebook.com/consent/1",
            "https://www.facebook.com/marketplace/you/inbox/",
            "https://m.facebook.com/two_step_verification/1",
        ).forEach { url ->
            assertTrue(policy.isAllowed(URI(url)), url)
        }
    }

    @Test
    fun `feed, reels and groups bounce`() {
        val policy = policy()
        listOf(
            "https://m.facebook.com/",
            "https://m.facebook.com/home.php",
            "https://m.facebook.com/reel/1",
            "https://m.facebook.com/groups/1",
            "https://m.facebook.com/watch/",
            "https://m.facebook.com/friends/",
        ).forEach { url ->
            assertFalse(policy.isAllowed(URI(url)), url)
        }
    }

    @Test
    fun `logged-out root and next handoff are allowed`() {
        assertTrue(policy(loggedIn = false).isAllowed(URI("https://m.facebook.com/")))
        assertTrue(policy().isAllowed(URI("https://m.facebook.com/?next=https://m.facebook.com/marketplace/")))
    }

    @Test
    fun `loop guard allows the root for a short window`() {
        assertFalse(policy(rootUntil = 0L).isAllowed(URI("https://m.facebook.com/")))
        assertTrue(policy(rootUntil = 5_000L).isAllowed(URI("https://m.facebook.com/")))
    }

    @Test
    fun `messages follow the switch`() {
        val url = URI("https://m.facebook.com/messages/t/1")
        assertTrue(policy(allowMessages = true).isAllowed(url))
        assertFalse(policy(allowMessages = false).isAllowed(url))
    }

    @Test
    fun `non-facebook hosts are not facebook hosts`() {
        val policy = policy()
        assertTrue(policy.isFacebookHost(URI("https://www.facebook.com/marketplace")))
        assertTrue(policy.isFacebookHost(URI("https://fb.me/abc")))
        assertTrue(policy.isFacebookHost(URI("https://www.messenger.com/t/1")))
        assertTrue(policy.isAllowed(URI("https://www.messenger.com/t/1")))
        assertFalse(policy.isFacebookHost(URI("https://example.com/")))
        assertTrue(policy.isAllowed(URI("https://cdn.example.com/app.js")))
    }

    @Test
    fun `query parameter reads the next target`() {
        val uri = URI("https://m.facebook.com/?next=https%3A%2F%2Fm.facebook.com%2Fmarketplace%2F&other=1")
        assertEquals("https%3A%2F%2Fm.facebook.com%2Fmarketplace%2F", policy().queryParameter(uri, "next"))
    }

    @Test
    fun `login interstitial is redirected twice then allowed`() {
        val uri = URI("https://m.facebook.com/unified/login_via/app/?next=https%3A%2F%2Fm.facebook.com%2Fmarketplace%2F")
        val policy = policy()
        assertEquals(
            "https://m.facebook.com/?next=https%3A%2F%2Fm.facebook.com%2Fmarketplace%2F",
            policy.loginRedirect(uri),
        )
        assertEquals(
            "https://m.facebook.com/login/?next=https%3A%2F%2Fm.facebook.com%2Fmarketplace%2F",
            policy.loginRedirect(uri),
        )
        assertEquals(null, policy.loginRedirect(uri))
        assertEquals(null, policy.loginRedirect(URI("https://m.facebook.com/marketplace/")))
    }
}
