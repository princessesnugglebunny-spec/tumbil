package com.tumbil.app.ui.screens

import android.webkit.WebView
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.tumbil.app.AppContainer
import com.tumbil.app.marketplace.CityTables
import com.tumbil.app.marketplace.PageLog
import com.tumbil.core.model.ListingDraft
import com.tumbil.core.model.MessageSource
import com.tumbil.core.rules.ChatFilterRules
import com.tumbil.core.rules.ImportDraft
import com.tumbil.core.rules.MarketplaceRules
import com.tumbil.core.rules.StockDraftRules
import com.tumbil.core.rules.PublishRules
import com.tumbil.core.rules.ThreadPreviewParser
import java.net.URI
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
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
    onDraft: (ImportDraft) -> Unit,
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
        val text = json.optString("text")
        val url = json.optString("url")
        val price = MarketplaceRules.parsePrice(text)
        val title = MarketplaceRules.bestListingTitle(
            candidates = listOf(
                json.optString("title"),
                json.optString("ogTitle"),
                MarketplaceRules.listingTitleFromDocumentTitle(json.optString("documentTitle")).orEmpty(),
            ),
            text = text,
            url = url,
        )
        if (title == null ||
            MarketplaceRules.isUnsupportedPage(text.take(400)) ||
            !MarketplaceRules.looksLikeListing(url, price, title)
        ) {
            PageLog.record("IMPORT", "refused: not a listing page")
            scope.launch { snackbar.showSnackbar("Open a single Marketplace listing first") }
            return@evaluateJavascript
        }
        val alreadyImported = url.takeIf { it.isNotBlank() }?.let { source ->
            container.repositories.data.value.stock.firstOrNull { it.sourceListingUrl == source }
        }
        if (alreadyImported != null) {
            PageLog.record("IMPORT", "skipped: already imported as ${alreadyImported.name.take(30)}")
            scope.launch { snackbar.showSnackbar("Already imported: ${alreadyImported.name.take(30)}") }
            return@evaluateJavascript
        }
        val city = text.lines().firstNotNullOfOrNull { MarketplaceRules.parseCity(it) }
        PageLog.record(
            "IMPORT",
            "title=${title.take(40)} price=${price?.aud() ?: "-"} city=${city?.name ?: "-"}",
        )
        val fallback = ImportDraft(
            title = title,
            price = price,
            category = MarketplaceRules.categoryFromTitle(title),
            location = city?.let { "${it.name}, ${it.state}" }.orEmpty(),
            notes = "Imported from Marketplace",
            sourceUrl = url.ifBlank { null },
        )
        if (container.llm.isConfigured()) {
            scope.launch {
                val reply = container.llm.complete(
                    "You extract structured listings from Facebook Marketplace pages.",
                    StockDraftRules.prompt(text),
                ).getOrNull()
                onDraft(if (reply != null) StockDraftRules.fromAgentReply(reply, fallback) else fallback)
            }
        } else {
            onDraft(fallback)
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
        PageLog.record("SCAN", "cards=${cards.size} matches=${matches.size}")
        scope.launch {
            snackbar.showSnackbar("Scanned ${cards.size} cards \u00b7 ${matches.size} new matches")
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
        var skipped = 0
        val knownNames = container.repositories.data.value.let { data ->
            data.stock.map { it.name } +
                data.deals.map { it.buyerName } +
                data.customers.map { it.name }
        }.toSet()
        for (index in 0 until array.length()) {
            val entry = array.optJSONObject(index) ?: continue
            val preview = ThreadPreviewParser.parse(entry.optString("text")) ?: continue
            if (!ChatFilterRules.isMarketplaceThread(preview, knownNames)) {
                skipped += 1
                continue
            }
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
            val extra = buildString {
                if (duplicates > 0) append(" \u00b7 $duplicates already known")
                if (skipped > 0) append(" \u00b7 $skipped personal skipped")
            }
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
    context: android.content.Context,
    requestPhotos: (List<android.net.Uri>) -> Unit,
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
    val photoUris = photos.mapNotNull { path ->
        runCatching {
            androidx.core.content.FileProvider.getUriForFile(
                context,
                "${context.packageName}.files",
                java.io.File(path),
            )
        }.getOrNull()
    }
    if (photoUris.isNotEmpty()) requestPhotos(photoUris)
    val script = scripts.getValue("publish_fill") +
        "; JSON.stringify(window.__tbFillListing ? window.__tbFillListing(${PublishRules.toJson(payload)}) : null)"
    view.evaluateJavascript(script) { value ->
        val raw = value.stringResult()
        val report = raw?.let { runCatching { JSONObject(it) }.getOrNull() }
        val filled = report?.optJSONArray("filled")?.joinStrings().orEmpty()
        val missing = report?.optJSONArray("missing")?.joinStrings().orEmpty()
        val photosAttached = report?.optBoolean("photoInput") == true && photoUris.isNotEmpty()
        scope.launch {
            snackbar.showSnackbar(
                when {
                    report == null -> "Could not fill the form on this page"
                    missing.isBlank() -> "Filled $filled. Review and publish in Facebook."
                    else -> "Filled $filled. Fill by hand: $missing"
                } + if (photosAttached) " Photos handed to the uploader." else " Add photos by hand.",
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
