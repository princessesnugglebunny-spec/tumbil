package com.tumbil.app

import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tumbil.core.model.Money
import com.tumbil.core.rules.MarketplaceRules
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Runs the real Marketplace page scripts against a synthetic page.
 *
 * This exercises the WebView bridge (inject, extract, JSON) and the Kotlin
 * parsing without needing a Facebook session.
 */
@RunWith(AndroidJUnit4::class)
class MarketplaceBridgeTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    /** Loads [html], runs [script] and returns the raw `evaluateJavascript` result. */
    private fun evaluate(html: String, script: String): String {
        val latch = CountDownLatch(1)
        var result = ""
        instrumentation.runOnMainSync {
            val webView = WebView(context)
            webView.settings.javaScriptEnabled = true
            webView.webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView, url: String?) {
                    view.evaluateJavascript(script) { value ->
                        result = value
                        latch.countDown()
                    }
                }
            }
            webView.loadDataWithBaseURL("https://www.facebook.com/", html, "text/html", "UTF-8", null)
        }
        assertTrue("timed out running page script", latch.await(15, TimeUnit.SECONDS))
        return result
    }

    /** Reads one of the bundled page scripts. */
    private fun script(name: String): String =
        context.assets.open("marketplace/$name.js").bufferedReader().use { it.readText() }

    /** Unwraps the JSON string literal a JS `JSON.stringify` result comes back as. */
    private fun unwrap(raw: String): String = JSONTokener(raw).nextValue() as String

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
        val raw = evaluate(html, "${script("extract")}; JSON.stringify(window.__tbExtractCards())")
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
        val raw = evaluate(html, "${script("extract")}; JSON.stringify(window.__tbExtractListing())")
        val json = JSONObject(unwrap(raw))
        assertEquals("Fisher and Paykel 8kg washer", json.optString("title"))
        assertEquals(Money.of(400), MarketplaceRules.parsePrice(json.optString("text")))
        val city = json.optString("text").lines().firstNotNullOfOrNull { MarketplaceRules.parseCity(it) }
        assertEquals("Traralgon, VIC", city?.let { "${it.name}, ${it.state}" })
    }

    @Test
    fun unsupportedPageIsDetected() {
        val html = "<h1>This browser is not supported</h1><p>Please use the app.</p>"
        val raw = evaluate(html, "${script("extract")}; JSON.stringify(window.__tbExtractListing())")
        val json = JSONObject(unwrap(raw))
        assertTrue(MarketplaceRules.isUnsupportedPage(json.optString("title")))
    }
}
