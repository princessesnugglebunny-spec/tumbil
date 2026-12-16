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
/**
 * WebView client enforcing the Marketplace policy and injecting page fixes.
 *
 * Mirrors the base app: bounce disallowed navigations, but let in-page overlay
 * URLs through after checking whether the feed is actually on screen.
 */
internal class MarketplaceClient(
    private val context: Context,
    private val policy: MarketplacePolicy,
    private val rootUntil: AtomicLong,
    private val scripts: Map<String, String>,
    private val onUrlChanged: (String) -> Unit,
    private val onLoading: (Boolean) -> Unit,
    private val isDesktop: () -> Boolean,
    private val onEmptyMarketplace: () -> Unit,
    private val onPageReady: (WebView, String) -> Unit,
    private val onError: (String) -> Unit,
) : WebViewClient() {

    private var lastBounce = ""
    private var lastBounceAt = 0L
    private var lastAutoTestUrl = ""
    private var lastItemCheckUrl = ""
    private val recentBounces = ArrayDeque<Long>()

    override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
        super.onPageStarted(view, url, favicon)
        PageLog.record("START", url)
        onUrlChanged(url)
        onLoading(true)
        val uri = url.toUriOrNull() ?: return
        if (!policy.isFacebookHost(uri) || policy.loginRedirect(uri) != null) return
        if (!policy.isAllowed(uri)) bounce(view, url)
    }

    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
        val url = request.url
        val scheme = url.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") {
            if (!policy.isLoggedIn()) bounce(view, url.toString(), MarketplacePolicy.LOGIN)
            return true
        }
        val target = url.toString().toUriOrNull() ?: return true
        if (!policy.isFacebookHost(target)) {
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, url)) }
            return true
        }
        policy.loginRedirect(target)?.let { return bounce(view, url.toString(), it) }
        if (policy.isAllowed(target)) return false
        return bounce(view, url.toString())
    }

    override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
        PageLog.record("ADDR", url)
        onUrlChanged(url)
        val uri = url.toUriOrNull() ?: return
        if (!policy.isFacebookHost(uri)) return
        policy.loginRedirect(uri)?.let { target ->
            bounce(view, url, target)
            return
        }
        if (policy.isAllowed(uri)) {
            if (Regex("/marketplace/item|/photo|/media").containsMatchIn(uri.path.orEmpty())) {
                view.postDelayed({ view.evaluateJavascript(scripts.getValue("photo"), null) }, 600)
            }
            return
        }
        view.postDelayed({
            val current = view.url?.toUriOrNull() ?: return@postDelayed
            if (policy.isAllowed(current)) return@postDelayed
            view.evaluateJavascript(scripts.getValue("overlay_check")) { result ->
                if (result.contains("feed")) {
                    bounce(view, current.toString())
                } else {
                    PageLog.record("OVERLAY", "kept ${current.path}")
                }
            }
        }, 350)
    }

    override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
        if (request.isForMainFrame) {
            PageLog.record("ERROR", "${error.errorCode} ${request.url}")
            onError("Load error ${error.errorCode}: ${request.url}")
        }
    }

    override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: WebResourceResponse) {
        if (request.isForMainFrame) {
            PageLog.record("HTTP", "${response.statusCode} ${request.url}")
            onError("HTTP ${response.statusCode}: ${request.url}")
        }
    }

    override fun onPageFinished(view: WebView, url: String) {
        super.onPageFinished(view, url)
        PageLog.record("DONE", url)
        onLoading(false)
        onPageReady(view, url)
        // Some Facebook pages render white until the view is invalidated.
        view.postDelayed({ view.invalidate() }, 400)
        // If the mobile Marketplace page renders no listings, fall back to the desktop site once.
        if (url.contains("/marketplace") && url != lastItemCheckUrl && !isDesktop()) {
            lastItemCheckUrl = url
            view.postDelayed({
                view.evaluateJavascript(
                    "document.querySelectorAll('a[href*=\"/marketplace/item/\"]').length",
                ) { value ->
                    val count = value?.trim('"')?.toIntOrNull() ?: -1
                    PageLog.record("AUTO", "item links: $count")
                    if (count == 0) onEmptyMarketplace()
                }
            }, 7000)
        }
        // Record what Marketplace actually rendered once per URL.
        if (url.contains("/marketplace") && url != lastAutoTestUrl) {
            lastAutoTestUrl = url
            view.postDelayed({
                view.evaluateJavascript(SELF_TEST_JS) { value ->
                    PageLog.record("AUTO", value.stringResult() ?: value)
                }
            }, 6000)
        }
    }

    /** Sends the page home. Returns false when the loop guard lets it load instead. */
    private fun bounce(view: WebView, from: String, target: String = MarketplacePolicy.HOME): Boolean {
        val now = System.currentTimeMillis()
        if (from == lastBounce && now - lastBounceAt < 1000) return true
        lastBounce = from
        lastBounceAt = now
        recentBounces.addLast(now)
        while (recentBounces.isNotEmpty() && now - recentBounces.first() > 10_000) recentBounces.removeFirst()
        if (target == MarketplacePolicy.HOME && recentBounces.size >= 3) {
            recentBounces.clear()
            rootUntil.set(now + 60_000)
            PageLog.record("LOOP", "stop bouncing, allowing the root for 60s")
            return false
        }
        PageLog.record("BOUNCE", "${from.take(120)} -> $target")
        view.post {
            view.stopLoading()
            view.loadUrl(target)
        }
        return true
    }
}

/** Makes WebView client hints look like Chrome instead of "Android WebView". */
internal fun applyClientHints(webView: WebView, mobile: Boolean) {
    if (!WebViewFeature.isFeatureSupported(WebViewFeature.USER_AGENT_METADATA)) return
    val major = Regex("""Chrome/(\d+)""").find(webView.settings.userAgentString)?.groupValues?.get(1) ?: "131"
    val brands = listOf("Chromium", "Google Chrome", "Not_A Brand").map { brand ->
        val version = if (brand == "Not_A Brand") "24" else major
        UserAgentMetadata.BrandVersion.Builder()
            .setBrand(brand)
            .setMajorVersion(version)
            .setFullVersion("$version.0.0.0")
            .build()
    }
    val metadata = UserAgentMetadata.Builder()
        .setBrandVersionList(brands)
        .setPlatform(if (mobile) "Android" else "Windows")
        .setPlatformVersion(if (mobile) "15.0.0" else "10.0.0")
        .setMobile(mobile)
        .build()
    WebSettingsCompat.setUserAgentMetadata(webView.settings, metadata)
}

/** Reads the bundled page-fix scripts once. */
internal fun loadScripts(context: Context): Map<String, String> = listOf(
    "unclip",
    "chrome",
    "photo",
    "zoom",
    "declutter",
    "extract",
    "overlay_check",
    "sync_threads",
    "publish_fill",
    "panel",
).associateWith { name ->
    context.assets.open("marketplace/$name.js").bufferedReader().use { it.readText() }
}

