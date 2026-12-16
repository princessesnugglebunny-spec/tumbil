package com.tumbil.app.marketplace

import java.net.URI

/**
 * URL policy for the Marketplace-only browser.
 *
 * Only Marketplace, the login/checkpoint flow, search/photo pages and (by
 * default) Messenger threads for listing chats may load. Everything else on a
 * Facebook host bounces back to [HOME]; non-Facebook hosts open elsewhere.
 */
class MarketplacePolicy(
    private val allowMessages: Boolean = true,
    private val loggedIn: () -> Boolean,
    private val allowRootUntil: () -> Long = { 0L },
    private val now: () -> Long = System::currentTimeMillis,
) {

    private val loginRedirects = ArrayDeque<Long>()

    /** Returns true when [uri] belongs to Facebook or one of its short-link/CDN hosts. */
    fun isFacebookHost(uri: URI): Boolean {
        val host = uri.host?.lowercase() ?: return false
        return FACEBOOK_HOSTS.any { host == it || host.endsWith(".$it") }
    }

    /** Returns true when the WebView has a Facebook session cookie. */
    fun isLoggedIn(): Boolean = loggedIn()

    /** Returns true when [uri] may load inside the WebView. */
    fun isAllowed(uri: URI): Boolean {
        val path = uri.path.orEmpty().ifEmpty { "/" }
        if (path == "/" || path == "/home.php") {
            if (!loggedIn()) return true
            if (queryParameter(uri, "next") != null) return true
            if (now() < allowRootUntil()) return true
        }
        if (ALLOWED_PREFIXES.any { path.startsWith(it) }) return true
        if (allowMessages && MESSAGE_PREFIXES.any { path.startsWith(it) }) return true
        val host = uri.host?.lowercase().orEmpty()
        return !host.endsWith("facebook.com") && !host.endsWith("fb.com")
    }

    /**
     * Returns a login URL to use instead of Facebook's app-handoff interstitial.
     *
     * The interstitial is an empty shell in a WebView, so the first attempt goes
     * to the logged-out home page with `next`, the second to the login form, and
     * a third visit within 15 seconds is allowed to load as-is. Returns null when
     * the URL is not the interstitial or the attempts are exhausted.
     */
    fun loginRedirect(uri: URI): String? {
        if (!uri.path.orEmpty().startsWith("/unified/login_via")) return null
        val current = now()
        while (loginRedirects.isNotEmpty() && current - loginRedirects.first() > 15_000) {
            loginRedirects.removeFirst()
        }
        if (loginRedirects.size >= 2) return null
        loginRedirects.addLast(current)
        val next = queryParameter(uri, "next") ?: HOME
        return if (loginRedirects.size == 1) {
            "https://m.facebook.com/?next=$next"
        } else {
            "https://m.facebook.com/login/?next=$next"
        }
    }

    /** Returns the value of query parameter [name], or null. */
    fun queryParameter(uri: URI, name: String): String? =
        uri.rawQuery
            ?.split('&')
            ?.mapNotNull { pair ->
                val parts = pair.split('=', limit = 2)
                if (parts[0] == name) parts.getOrNull(1) else null
            }
            ?.firstOrNull()

    companion object {
        /** Marketplace home. */
        const val HOME = "https://m.facebook.com/marketplace/"

        /** Web login form that returns to [HOME]. */
        const val LOGIN = "https://m.facebook.com/login/?next=$HOME"

        /** Hosts that count as Facebook navigation. */
        val FACEBOOK_HOSTS = listOf(
            "facebook.com", "fb.com", "fb.me", "fb.watch", "fbcdn.net", "fbsbx.com",
            // Messenger web is where listing chats live; keep it in the app.
            "messenger.com",
        )

        /** Path prefixes that may load. */
        val ALLOWED_PREFIXES = listOf(
            "/marketplace",
            "/search",
            "/photo",
            "/login",
            "/checkpoint",
            "/two_step_verification",
            "/recover",
            "/auth",
            "/x/",
            "/unified",
            "/privacy",
            "/cookie",
            "/consent",
            "/security",
            "/legal",
            "/policies",
            "/help",
            "/dialog",
            "/logout",
            "/settings",
        )

        /** Messenger paths allowed for listing chats. */
        val MESSAGE_PREFIXES = listOf("/messages", "/messenger", "/t/")

        /** Paths that hold Facebook's own login/consent UI. */
        val AUTH_MARKERS = listOf("/login", "/checkpoint", "/two_step", "/recover", "/auth", "/unified", "/privacy", "/cookie", "/consent")
    }
}
