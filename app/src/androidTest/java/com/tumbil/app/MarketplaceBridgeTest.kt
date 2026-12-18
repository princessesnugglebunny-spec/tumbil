package com.tumbil.app

import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.material3.SnackbarHostState
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tumbil.app.ui.screens.importListing
import com.tumbil.app.ui.screens.scanWithSniper
import com.tumbil.core.model.Money
import com.tumbil.core.rules.ImportDraft
import com.tumbil.core.rules.MarketplaceRules
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Runs the real Marketplace page scripts against a synthetic page.
 *
 * Covers the WebView bridge (inject, extract, JSON) and the Kotlin services
 * behind Import listing and Scan with Sniper, without a Facebook session.
 */
@RunWith(AndroidJUnit4::class)
class MarketplaceBridgeTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    /** Loads [html] and returns the WebView once the page finished. */
    private fun loadPage(html: String): WebView {
        val latch = CountDownLatch(1)
        lateinit var webView: WebView
        instrumentation.runOnMainSync {
            webView = WebView(context)
            webView.settings.javaScriptEnabled = true
            webView.webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView, url: String?) {
                    latch.countDown()
                }
            }
            webView.loadDataWithBaseURL("https://www.facebook.com/", html, "text/html", "UTF-8", null)
        }
        assertTrue("page did not load", latch.await(15, TimeUnit.SECONDS))
        return webView
    }

    /** Evaluates [script] on [webView] and returns the raw result. */
    private fun evaluate(webView: WebView, script: String): String {
        val latch = CountDownLatch(1)
        var result = ""
        instrumentation.runOnMainSync {
            webView.evaluateJavascript(script) { value ->
                result = value
                latch.countDown()
            }
        }
        assertTrue("script timed out", latch.await(15, TimeUnit.SECONDS))
        return result
    }

    /** Reads one of the bundled page scripts. */
    private fun script(name: String): String =
        context.assets.open("marketplace/$name.js").bufferedReader().use { it.readText() }

    /** Unwraps the JSON string literal a JS `JSON.stringify` result comes back as. */
    private fun unwrap(raw: String): String = JSONTokener(raw).nextValue() as String

    /** Waits until [condition] holds or ten seconds pass. */
    private fun await(condition: () -> Boolean): Boolean {
        val deadline = System.currentTimeMillis() + 10_000
        while (System.currentTimeMillis() < deadline) {
            if (condition()) return true
            Thread.sleep(100)
        }
        return condition()
    }

    @Test
    fun cardsAreExtractedAndParsed() {
        val html = """
            <div id="grid">
              <div><a href="/marketplace/item/111/?ref=x"><img src="x">
                <div>Westinghouse 350L fridge</div><div>A${'$'}250</div><div>Sydney, NSW</div></a></div>
              <div><a href="/marketplace/item/222/">
                <span>Bosch dishwasher</span><span>${'$'}180</span><span>Melbourne, VIC</span></a></div>
            </div>
        """.trimIndent()
        val raw = evaluate(loadPage(html), "${script("extract")}; JSON.stringify(window.__tbExtractCards())")
        val array = JSONArray(unwrap(raw))
        assertEquals(2, array.length())
        val cards = (0 until array.length()).mapNotNull { index ->
            val entry = array.optJSONObject(index) ?: return@mapNotNull null
            MarketplaceRules.parseCard(entry.optString("text"), entry.optString("url"))
        }
        assertEquals(2, cards.size)
        assertEquals("111", cards[0].itemId)
        assertEquals("Westinghouse 350L fridge", cards[0].title)
        assertEquals(Money.of(250), cards[0].price)
        assertEquals("Sydney, NSW", cards[0].city)
        assertEquals(Money.of(180), cards[1].price)
    }

    @Test
    fun listingExtractionReturnsTitleAndPrice() {
        val html = """
            <h1>Fisher and Paykel 8kg washer</h1>
            <div>A${'$'}400</div>
            <div>Traralgon, VIC</div>
        """.trimIndent()
        val raw = evaluate(loadPage(html), "${script("extract")}; JSON.stringify(window.__tbExtractListing())")
        val json = JSONObject(unwrap(raw))
        assertEquals("Fisher and Paykel 8kg washer", json.optString("title"))
        assertEquals(Money.of(400), MarketplaceRules.parsePrice(json.optString("text")))
        val city = json.optString("text").lines().firstNotNullOfOrNull { MarketplaceRules.parseCity(it) }
        assertEquals("Traralgon, VIC", city?.let { "${it.name}, ${it.state}" })
    }

    @Test
    fun unsupportedPageIsDetected() {
        val html = "<h1>This browser is not supported</h1><p>Please use the app.</p>"
        val raw = evaluate(loadPage(html), "${script("extract")}; JSON.stringify(window.__tbExtractListing())")
        val json = JSONObject(unwrap(raw))
        assertTrue(MarketplaceRules.isUnsupportedPage(json.optString("title")))
    }

    /** Runs the import on [html] and returns the draft (or null). */
    private fun importDraft(html: String): ImportDraft? {
        val container = (context.applicationContext as TumbilApplication).container
        val webView = loadPage(html)
        val scope = CoroutineScope(Dispatchers.Main)
        val scripts = mapOf("extract" to script("extract"))
        var draft: ImportDraft? = null
        instrumentation.runOnMainSync {
            importListing(webView, scripts, container, scope, SnackbarHostState()) { draft = it }
        }
        await { draft != null }
        instrumentation.runOnMainSync { webView.destroy() }
        return draft
    }

    @Test
    fun importBuildsADraftFromThePage() {
        val title = "Bridge washer ${System.currentTimeMillis()}"
        val draft = importDraft(
            """
            <h1>$title</h1>
            <div>A${'$'}275</div>
            <div>Traralgon, VIC</div>
            """.trimIndent(),
        )!!
        assertEquals(title, draft.title)
        assertEquals(Money.of(275), draft.price)
        assertEquals("Traralgon, VIC", draft.location)
    }

    @Test
    fun importResolvesTheTitleWhenTheH1IsChrome() {
        val draft = importDraft(
            """
            <title>(17) Marketplace - high end gaming pc | Facebook</title>
            <h1>Marketplace</h1>
            <div>A${'$'}900</div>
            <div>Traralgon, VIC</div>
            """.trimIndent(),
        )!!
        assertEquals("high end gaming pc", draft.title)
        assertEquals(Money.of(900), draft.price)
    }

    @Test
    fun importPrefersOgTitle() {
        val draft = importDraft(
            """
            <meta property="og:title" content="Bosch dishwasher">
            <h1>Marketplace</h1>
            <div>A${'$'}180</div>
            """.trimIndent(),
        )!!
        assertEquals("Bosch dishwasher", draft.title)
    }

    @Test
    fun scanCreatesMatchesFromThePage() {
        val container = (context.applicationContext as TumbilApplication).container
        val needle = "bridgescan${System.currentTimeMillis()}"
        container.sniper.addSearch("Bridge $needle", needle, maxPrice = Money.of(500))
        val webView = loadPage(
            """
            <div><a href="/marketplace/item/987654/">
              <span>$needle fridge</span><span>A${'$'}220</span><span>Traralgon, VIC</span></a></div>
            """.trimIndent(),
        )
        val scope = CoroutineScope(Dispatchers.Main)
        val scripts = mapOf("extract" to script("extract"))
        instrumentation.runOnMainSync {
            scanWithSniper(webView, scripts, container, scope, SnackbarHostState())
        }
        assertTrue(
            "match was not created",
            await { container.sniper.matches().any { it.title.contains(needle) } },
        )
        val match = container.sniper.matches().first { it.title.contains(needle) }
        assertNotNull(match.price)
        assertTrue(match.score >= 50)
        instrumentation.runOnMainSync { webView.destroy() }
    }
}
