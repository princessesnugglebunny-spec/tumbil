package com.tumbil.app.ui.screens

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.UserAgentMetadata
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.tumbil.app.AppContainer
import com.tumbil.app.marketplace.CityTables
import com.tumbil.app.marketplace.MarketplacePolicy
import com.tumbil.app.marketplace.TumbilBridge
import com.tumbil.app.marketplace.PageLog
import com.tumbil.app.ui.components.FlowTopBar
import com.tumbil.app.ui.components.SparkButton
import com.tumbil.app.ui.components.SparkState
import com.tumbil.app.ui.theme.Space
import com.tumbil.core.model.ListingDraft
import com.tumbil.core.model.MessageSource
import com.tumbil.core.model.Money
import com.tumbil.core.rules.MarketplaceRules
import com.tumbil.core.rules.PublishRules
import com.tumbil.core.rules.ThreadPreviewParser
import java.net.URI
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.resume
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

/**
 * Marketplace-only browser.
 *
 * Ports the Marketplace allowlist, bounce, login repair, page clean-up and
 * photo-viewer behaviour of the base app, and adds Tumbil's listing import and
 * Sniper scan on top of the logged-in session.
 */
/** Imports the open listing as a stock item. */
internal fun importListing(
    webView: WebView?,
    scripts: Map<String, String>,
    container: AppContainer,
    scope: CoroutineScope,
    snackbar: SnackbarHostState,
) {
    webView ?: return
    webView.evaluateJavascript(
        "${scripts.getValue("extract")}; window.__tbExtractListing ? JSON.stringify(window.__tbExtractListing()) : null",
    ) { value ->
        val raw = value.stringResult()
        if (raw == null) {
            scope.launch { snackbar.showSnackbar("Open a Marketplace listing first") }
            return@evaluateJavascript
        }
        val json = runCatching { JSONObject(raw) }.getOrNull() ?: return@evaluateJavascript
        val title = json.optString("title").trim().ifBlank { "Marketplace item" }
        val text = json.optString("text")
        val url = json.optString("url")
        val price = MarketplaceRules.parsePrice(text)
        container.stock.add(
            name = title.take(80),
            purchaseCost = Money.ZERO,
            salePrice = price,
            sourceListingUrl = url,
        )
        scope.launch {
            snackbar.showSnackbar(
                "Imported ${title.take(40)}${if (price != null) " at ${price.aud()}" else ""}",
            )
        }
    }
}

/** Scans visible Marketplace cards against the saved Sniper searches. */
internal fun scanWithSniper(
    webView: WebView?,
    scripts: Map<String, String>,
    container: AppContainer,
    scope: CoroutineScope,
    snackbar: SnackbarHostState,
) {
    webView ?: return
    webView.evaluateJavascript(
        "${scripts.getValue("extract")}; window.__tbExtractCards ? JSON.stringify(window.__tbExtractCards()) : null",
    ) { value ->
        val raw = value.stringResult()
        if (raw == null) {
            scope.launch { snackbar.showSnackbar("Open a Marketplace results page first") }
            return@evaluateJavascript
        }
        val array = runCatching { JSONArray(raw) }.getOrNull() ?: return@evaluateJavascript
        val cards = (0 until array.length()).mapNotNull { index ->
            val entry = array.optJSONObject(index) ?: return@mapNotNull null
            MarketplaceRules.parseCard(entry.optString("text"), entry.optString("url"))
        }
        val wanted = container.repositories.data.value.deals.map { it.wantedCategory }.toSet()
        val matches = container.sniper.recordCards(
            cards = cards,
            wantedCategories = wanted,
            center = container.repositories.settings.centerCity(),
            index = CityTables.load(webView.context),
        )
        scope.launch {
            snackbar.showSnackbar("Scanned ${cards.size} cards \u00b7 ${matches.size} new matches")
        }
    }
}

/**
 * Loads Marketplace and records what the WebView actually got.
 *
 * The result lands in the Page log: URL, title, text length, listing links and
 * how many elements the clean-up hid.
 */
internal fun runSelfTest(view: WebView, scope: CoroutineScope) {
    val packageInfo = WebViewCompat.getCurrentWebViewPackage(view.context)
    PageLog.record("SELF", "webview ${packageInfo?.versionName ?: "?"}")
    PageLog.record("SELF", "ua ${view.settings.userAgentString.take(140)}")
    view.loadUrl(MarketplacePolicy.HOME)
    scope.launch {
        delay(8000)
        view.evaluateJavascript(SELF_TEST_JS) { value ->
            PageLog.record("SELF", value.stringResult() ?: value)
        }
    }
}

/** JSON summary of the loaded page. */
internal const val SELF_TEST_JS =
    """(function(){var t=(document.body&&document.body.innerText)||'';return JSON.stringify({url:location.href,title:document.title,text:t.length,items:document.querySelectorAll('a[href*="/marketplace/item/"]').length,hidden:[].filter.call(document.querySelectorAll('*'),function(e){return e.style&&e.style.display==='none'}).length,sample:t.slice(0,160).replace(/\s+/g,' ')});})()"""

/**
 * Imports the latest visible message of each Messenger thread row.
 *
 * Only rows visible on the web chat list are read; full history would need
 * opening every thread.
 */
internal fun syncThreads(
    webView: WebView?,
    scripts: Map<String, String>,
    container: AppContainer,
    scope: CoroutineScope,
    snackbar: SnackbarHostState,
) {
    webView ?: return
    webView.evaluateJavascript(
        "${scripts.getValue("sync_threads")}; window.__tbExtractThreads ? JSON.stringify(window.__tbExtractThreads()) : null",
    ) { value ->
        val raw = value.stringResult()
        if (raw == null) {
            scope.launch { snackbar.showSnackbar("Open your Messenger chats first") }
            return@evaluateJavascript
        }
        val array = runCatching { JSONArray(raw) }.getOrNull() ?: return@evaluateJavascript
        var captured = 0
        var duplicates = 0
        for (index in 0 until array.length()) {
            val entry = array.optJSONObject(index) ?: continue
            val preview = ThreadPreviewParser.parse(entry.optString("text")) ?: continue
            val result = container.inbox.captureInbound(
                sender = preview.sender,
                body = preview.lastMessage,
                source = MessageSource.WEBVIEW,
                channel = "messenger",
            )
            when {
                result == null -> Unit
                result.duplicate -> duplicates += 1
                else -> captured += 1
            }
        }
        scope.launch {
            val extra = if (duplicates > 0) " \u00b7 $duplicates already known" else ""
            snackbar.showSnackbar("Captured $captured chats$extra")
        }
    }
}

/**
 * Pre-fills the create-listing form for [draft] in the open WebView.
 *
 * Stops before Publish: the operator reviews and submits in Facebook's UI.
 */
internal fun fillListing(
    view: WebView,
    scripts: Map<String, String>,
    container: AppContainer,
    draft: ListingDraft,
    scope: CoroutineScope,
    snackbar: SnackbarHostState,
) {
    val photos = container.repositories.data.value.photos
        .filter { it.jobId == draft.jobId }
        .map { it.path }
    val payload = try {
        PublishRules.build(draft, photos)
    } catch (error: IllegalArgumentException) {
        scope.launch { snackbar.showSnackbar(error.message ?: "Cannot fill the listing") }
        return
    }
    val problems = PublishRules.validate(payload)
    if (problems.isNotEmpty()) {
        scope.launch { snackbar.showSnackbar(problems.joinToString(" \u00b7 ")) }
        return
    }
    val script = scripts.getValue("publish_fill") +
        "; JSON.stringify(window.__tbFillListing ? window.__tbFillListing(${PublishRules.toJson(payload)}) : null)"
    view.evaluateJavascript(script) { value ->
        val raw = value.stringResult()
        val report = raw?.let { runCatching { JSONObject(it) }.getOrNull() }
        val filled = report?.optJSONArray("filled")?.joinStrings().orEmpty()
        val missing = report?.optJSONArray("missing")?.joinStrings().orEmpty()
        scope.launch {
            snackbar.showSnackbar(
                when {
                    report == null -> "Could not fill the form on this page"
                    missing.isBlank() -> "Filled $filled. Review and publish in Facebook."
                    else -> "Filled $filled. Fill by hand: $missing"
                },
            )
        }
    }
}

/** Joins a JSON string array for a snackbar. */
private fun JSONArray.joinStrings(): String =
    (0 until length()).joinToString(", ") { optString(it) }

/** Parses the JSON-encoded string returned by `evaluateJavascript`. */
internal fun String.stringResult(): String? {
    if (this == "null") return null
    return JSONTokener(this).nextValue() as? String
}

/** Parses a URL into a URI without throwing. */
internal fun String.toUriOrNull(): URI? = runCatching { URI(this) }.getOrNull()
