package com.tumbil.app.ui.screens

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.tumbil.app.AppContainer
import com.tumbil.app.marketplace.CityTables
import com.tumbil.app.marketplace.MarketplacePolicy
import com.tumbil.app.ui.components.FlowTopBar
import com.tumbil.core.model.Money
import com.tumbil.core.rules.MarketplaceRules
import java.net.URI
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

/**
 * Marketplace-only browser.
 *
 * Ports the Marketplace-only allowlist, bounce, login repair and page clean-up
 * behaviour, and adds listing import and Sniper scan on top of the logged-in
 * session.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun MarketplaceScreen(container: AppContainer) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var fileCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    val rootUntil = remember { AtomicLong(0L) }
    val scripts = remember { loadScripts(context) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        fileCallback?.onReceiveValue(if (uri != null) arrayOf(uri) else arrayOf())
        fileCallback = null
    }

    val policy = remember {
        MarketplacePolicy(
            loggedIn = {
                CookieManager.getInstance()
                    .getCookie("https://www.facebook.com")
                    ?.contains("c_user=") == true
            },
            allowRootUntil = { rootUntil.get() },
        )
    }

    Column(Modifier.fillMaxSize()) {
        FlowTopBar(
            title = "Marketplace",
            subtitle = "Just the market, nothing else",
            actions = {
                IconButton(onClick = { webView?.loadUrl(MarketplacePolicy.HOME) }) {
                    Icon(Icons.Outlined.Home, contentDescription = "Marketplace home")
                }
                IconButton(onClick = { webView?.reload() }) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Refresh")
                }
                IconButton(onClick = { importListing(webView, container, scope, snackbar) }) {
                    Icon(Icons.Outlined.Download, contentDescription = "Import listing to stock")
                }
                IconButton(onClick = { scanWithSniper(webView, container, scope, snackbar) }) {
                    Icon(Icons.Outlined.Radar, contentDescription = "Scan with Sniper")
                }
            },
        )
        AndroidView(
            modifier = Modifier.weight(1f),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.databaseEnabled = true
                    settings.mediaPlaybackRequiresUserGesture = false
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    webViewClient = MarketplaceClient(
                        context = ctx,
                        policy = policy,
                        rootUntil = rootUntil,
                        onPageReady = { view, url ->
                            injectPageScripts(view, url, scripts, container)
                        },
                    )
                    webChromeClient = object : WebChromeClient() {
                        override fun onShowFileChooser(
                            view: WebView?,
                            callback: ValueCallback<Array<Uri>>?,
                            params: FileChooserParams?,
                        ): Boolean {
                            fileCallback?.onReceiveValue(null)
                            fileCallback = callback
                            filePicker.launch("image/*")
                            return true
                        }
                    }
                    loadUrl(MarketplacePolicy.HOME)
                    webView = this
                }
            },
            update = { view -> webView = view },
        )
    }
    SnackbarHost(snackbar)
}

/** WebView client enforcing the Marketplace policy and injecting page fixes. */
private class MarketplaceClient(
    private val context: Context,
    private val policy: MarketplacePolicy,
    private val rootUntil: AtomicLong,
    private val onPageReady: (WebView, String) -> Unit,
) : WebViewClient() {

    private val bounces = ArrayDeque<Long>()

    override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
        super.onPageStarted(view, url, favicon)
        val uri = url.toUriOrNull() ?: return
        if (!policy.isFacebookHost(uri) || policy.isAllowed(uri)) return
        bounce(view)
    }

    override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
        super.doUpdateVisitedHistory(view, url, isReload)
        val uri = url.toUriOrNull() ?: return
        if (!policy.isFacebookHost(uri) || policy.isAllowed(uri)) return
        bounce(view)
    }

    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
        val uri = request.url
        val scheme = uri.scheme?.lowercase()
        if (scheme == "http" || scheme == "https") {
            val target = uri.toString().toUriOrNull()
            if (target == null) return true
            if (!policy.isFacebookHost(target)) {
                openExternal(uri)
                return true
            }
            if (!policy.isAllowed(target)) {
                bounce(view)
                return true
            }
            return false
        }
        return try {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
            true
        } catch (error: Exception) {
            true
        }
    }

    override fun onPageFinished(view: WebView, url: String) {
        super.onPageFinished(view, url)
        onPageReady(view, url)
    }

    /** Sends the page home unless it keeps bouncing, in which case the root is allowed briefly. */
    private fun bounce(view: WebView) {
        val now = System.currentTimeMillis()
        while (bounces.isNotEmpty() && now - bounces.first() > 10_000) bounces.removeFirst()
        bounces.addLast(now)
        if (bounces.size >= 3) {
            rootUntil.set(now + 10_000)
            return
        }
        if (view.url != MarketplacePolicy.HOME) view.loadUrl(MarketplacePolicy.HOME)
    }

    /** Opens a non-Facebook URL in the user's browser. */
    private fun openExternal(uri: Uri) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
    }
}

/** Reads the bundled page-fix scripts once. */
private fun loadScripts(context: Context): Map<String, String> = listOf(
    "unclip",
    "chrome",
    "photo",
    "declutter",
    "extract",
).associateWith { name ->
    context.assets.open("marketplace/$name.js").bufferedReader().use { it.readText() }
}

/** Injects the right page fixes for [url]. */
private fun injectPageScripts(
    view: WebView,
    url: String,
    scripts: Map<String, String>,
    container: AppContainer,
) {
    val path = runCatching { URI(url).path }.getOrNull() ?: "/"
    val auth = MarketplacePolicy.AUTH_MARKERS.any { path.startsWith(it) }
    if (auth || path == "/" || path == "/home.php") {
        view.evaluateJavascript(scripts.getValue("unclip"), null)
    }
    val marketplacePage = path.startsWith("/marketplace") ||
        path.startsWith("/search") ||
        path.startsWith("/photo") ||
        path == "/" ||
        path == "/home.php"
    if (!marketplacePage || auth) return
    view.evaluateJavascript(scripts.getValue("chrome"), null)
    view.evaluateJavascript(scripts.getValue("photo"), null)
    val filters = container.repositories.settings.filterSettings()
    val filterJson = JSONObject().apply {
        put("blockedWords", JSONArray(filters.blockedWords))
        put("hideSponsored", filters.hideSponsored)
        put("hideShipping", filters.hideShipping)
        put("hideAds", filters.hideAds)
    }
    view.evaluateJavascript("window.__tbFilter = $filterJson;", null)
    view.evaluateJavascript(scripts.getValue("declutter"), null)
    view.evaluateJavascript(scripts.getValue("extract"), null)
}

/** Imports the open listing as a stock item. */
internal fun importListing(
    webView: WebView?,
    container: AppContainer,
    scope: CoroutineScope,
    snackbar: SnackbarHostState,
) {
    webView ?: return
    webView.evaluateJavascript(
        "window.__tbExtractListing ? JSON.stringify(window.__tbExtractListing()) : null",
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
    container: AppContainer,
    scope: CoroutineScope,
    snackbar: SnackbarHostState,
) {
    webView ?: return
    webView.evaluateJavascript(
        "window.__tbExtractCards ? JSON.stringify(window.__tbExtractCards()) : null",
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
        val context = webView.context
        val matches = container.sniper.recordCards(
            cards = cards,
            wantedCategories = wanted,
            center = container.repositories.settings.centerCity(),
            index = CityTables.load(context),
        )
        scope.launch {
            snackbar.showSnackbar("Scanned ${cards.size} cards \u00b7 ${matches.size} new matches")
        }
    }
}

/** Parses the JSON-encoded string returned by `evaluateJavascript`. */
private fun String.stringResult(): String? {
    if (this == "null") return null
    return JSONTokener(this).nextValue() as? String
}

/** Parses a URL into a URI without throwing. */
private fun String.toUriOrNull(): URI? = runCatching { URI(this) }.getOrNull()
