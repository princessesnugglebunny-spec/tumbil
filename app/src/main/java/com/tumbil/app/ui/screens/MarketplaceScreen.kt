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
@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun MarketplaceScreen(
    container: AppContainer,
    onCopilot: () -> Unit = {},
    onOpenInbox: () -> Unit = {},
    onOpen: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var fileCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var showDrafts by remember { mutableStateOf(false) }
    var pendingPublish by remember { mutableStateOf<ListingDraft?>(null) }
    var showLog by remember { mutableStateOf(false) }
    var cleanups by remember { mutableStateOf(true) }
    var currentPath by remember { mutableStateOf("") }
    var desktop by remember { mutableStateOf(false) }
    var mobileUa by remember { mutableStateOf("") }
    var fallbackTried by remember { mutableStateOf(false) }
    var bridgeRequest by remember { mutableStateOf<String?>(null) }
    var benchOpen by remember { mutableStateOf(false) }
    var pageLoading by remember { mutableStateOf(false) }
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

    BackHandler {
        val view = webView
        if (view != null && view.canGoBack()) view.goBack() else activity?.finish()
    }

    DisposableEffect(Unit) {
        onDispose {
            CookieManager.getInstance().flush()
            container.pageContext.clear()
        }
    }

    // Pinch zoom only while the photo viewer is open, mirroring the base app.
    LaunchedEffect(webView) {
        val view = webView ?: return@LaunchedEffect
        var viewerOpen = false
        while (isActive) {
            val result = suspendCancellableCoroutine { continuation ->
                view.evaluateJavascript(VIEWER_CHECK_JS) { value ->
                    if (continuation.isActive) continuation.resume(value)
                }
            }
            val open = result == "true"
            if (open != viewerOpen) {
                viewerOpen = open
                view.evaluateJavascript("window.__tbZoom && window.__tbZoom($open)", null)
            }
            delay(500)
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            FlowTopBar(
                title = "Marketplace",
                subtitle = "Just the market, nothing else",
                actions = {
                    SparkButton(SparkState.IDLE, onClick = onCopilot)
                    IconButton(onClick = { webView?.loadUrl(MarketplacePolicy.HOME) }) {
                        Icon(Icons.Outlined.Home, contentDescription = "Marketplace home")
                    }
                    IconButton(onClick = { webView?.reload() }) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Refresh")
                    }
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Outlined.MoreVert, contentDescription = "More actions")
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("Import listing to stock") },
                                onClick = {
                                    menuOpen = false
                                    importListing(webView, scripts, container, scope, snackbar)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Scan with Sniper") },
                                onClick = {
                                    menuOpen = false
                                    scanWithSniper(webView, scripts, container, scope, snackbar)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Sync chats") },
                                onClick = {
                                    menuOpen = false
                                    syncThreads(webView, scripts, container, scope, snackbar)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(if (desktop) "Mobile site" else "Desktop site") },
                                onClick = {
                                    menuOpen = false
                                    desktop = !desktop
                                    val view = webView ?: return@DropdownMenuItem
                                    view.settings.userAgentString = if (desktop) DESKTOP_UA else mobileUa
                                    applyClientHints(view, mobile = !desktop)
                                    view.reload()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(if (cleanups) "Clean-up: on" else "Clean-up: off (raw page)") },
                                onClick = {
                                    menuOpen = false
                                    cleanups = !cleanups
                                    webView?.reload()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Marketplace self-test") },
                                onClick = {
                                    menuOpen = false
                                    webView?.let { view -> runSelfTest(view, scope) }
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Page log") },
                                onClick = {
                                    menuOpen = false
                                    showLog = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Open current page in browser") },
                                onClick = {
                                    menuOpen = false
                                    val url = webView?.url ?: return@DropdownMenuItem
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                    }
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("List an item") },
                                onClick = {
                                    menuOpen = false
                                    val drafts = container.repositories.data.value.listingDrafts
                                    if (drafts.isEmpty()) {
                                        scope.launch {
                                            snackbar.showSnackbar("Generate a listing from a job first")
                                        }
                                    } else {
                                        showDrafts = true
                                    }
                                },
                            )
                        }
                    }
                },
            )
            if (pageLoading) {
                androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            MarketplaceContextRail(
                path = currentPath,
                onImport = { importListing(webView, scripts, container, scope, snackbar) },
                onScan = { scanWithSniper(webView, scripts, container, scope, snackbar) },
                onSync = { syncThreads(webView, scripts, container, scope, snackbar) },
                onFillDraft = { showDrafts = true },
                onCopilot = onCopilot,
                onInbox = onOpenInbox,
                onBench = { benchOpen = true },
            )
            val error = loadError
            if (error != null) {
                Surface(color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(horizontal = Space.lg),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(error, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        TextButton(onClick = {
                            loadError = null
                            webView?.reload()
                        }) { Text("Retry") }
                    }
                }
            }
            AndroidView(
                modifier = Modifier.weight(1f),
                factory = { ctx ->
                    WebView(ctx).apply {
                        with(settings) {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            databaseEnabled = true
                            loadWithOverviewMode = true
                            useWideViewPort = true
                            setSupportMultipleWindows(false)
                            setSupportZoom(true)
                            builtInZoomControls = true
                            displayZoomControls = false
                            userAgentString = userAgentString
                                .replace("; wv", "")
                                .replace(Regex("""Version/\d+\.\d+\s"""), "")
                        }
                        if (WebViewFeature.isFeatureSupported(WebViewFeature.REQUESTED_WITH_HEADER_ALLOW_LIST)) {
                            WebSettingsCompat.setRequestedWithHeaderOriginAllowList(settings, emptySet())
                        }
                        mobileUa = settings.userAgentString
                        applyClientHints(this, mobile = true)
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                        webViewClient = MarketplaceClient(
                            context = ctx,
                            policy = policy,
                            rootUntil = rootUntil,
                            scripts = scripts,
                            onUrlChanged = { url -> currentPath = runCatching { URI(url).path }.getOrNull() ?: currentPath },
                            onLoading = { loading -> pageLoading = loading },
                            isDesktop = { desktop },
                            onEmptyMarketplace = {
                                if (!fallbackTried && !desktop) {
                                    fallbackTried = true
                                    webView?.let { view ->
                                        desktop = true
                                        view.settings.userAgentString = DESKTOP_UA
                                        applyClientHints(view, mobile = false)
                                        PageLog.record("AUTO", "no listings on the mobile page; trying the desktop site")
                                        view.loadUrl("https://www.facebook.com/marketplace/")
                                    }
                                }
                            },
                            onPageReady = { view, url ->
                                currentPath = runCatching { URI(url).path }.getOrNull() ?: currentPath
                                injectPageScripts(view, url, scripts, container, cleanups)
                                view.evaluateJavascript(
                                    "(document.body ? document.body.innerText : '').slice(0, 2000)",
                                ) { text -> container.pageContext.update(url, text.stringResult()) }
                                val draft = pendingPublish
                                if (draft != null && url.contains("/marketplace/create")) {
                                    pendingPublish = null
                                    fillListing(view, scripts, container, draft, scope, snackbar)
                                }
                            },
                            onError = { message -> loadError = message },
                        )
                        webChromeClient = object : WebChromeClient() {
                            override fun onConsoleMessage(message: ConsoleMessage): Boolean {
                                if (message.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                                    PageLog.record("JS", "${message.message()} @${message.lineNumber()}")
                                }
                                return false
                            }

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
                        val browser = this
                        addJavascriptInterface(
                            TumbilBridge { name -> browser.post { bridgeRequest = name } },
                            "TumbilBridge",
                        )
                        loadUrl(MarketplacePolicy.HOME)
                        webView = this
                    }
                },
                update = { view -> webView = view },
                onRelease = { view -> view.destroy() },
            )
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }

    val request = bridgeRequest
    if (request != null) {
        AlertDialog(
            onDismissRequest = { bridgeRequest = null },
            title = { Text("From the page") },
            text = {
                Text(
                    "The Tumbil panel asked to run \"${
                        when (request) {
                            "import" -> "Import listing"
                            "scan" -> "Scan with Sniper"
                            "sync" -> "Sync chats"
                            else -> request
                        }
                    }\". Run it?",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    bridgeRequest = null
                    when (request) {
                        "import" -> importListing(webView, scripts, container, scope, snackbar)
                        "scan" -> scanWithSniper(webView, scripts, container, scope, snackbar)
                        "sync" -> syncThreads(webView, scripts, container, scope, snackbar)
                    }
                }) { Text("Run") }
            },
            dismissButton = {
                TextButton(onClick = { bridgeRequest = null }) { Text("Cancel") }
            },
        )
    }

    if (showDrafts) {
        val drafts = container.repositories.data.value.listingDrafts.sortedByDescending { it.createdAt }
        AlertDialog(
            onDismissRequest = { showDrafts = false },
            title = { Text("List an item") },
            text = {
                Column {
                    Text(
                        "Tumbil fills the form and stops before Publish.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    drafts.forEach { draft ->
                        TextButton(onClick = {
                            showDrafts = false
                            pendingPublish = draft
                            webView?.loadUrl(CREATE_URL)
                        }) { Text(draft.title.take(60)) }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showDrafts = false }) { Text("Cancel") }
            },
        )
    }

    if (showLog) {
        val clipboard = LocalClipboardManager.current
        val lines = PageLog.lines()
        AlertDialog(
            onDismissRequest = { showLog = false },
            title = { Text("Page log") },
            text = {
                if (lines.isEmpty()) {
                    Text("No events yet.")
                } else {
                    LazyColumn(Modifier.heightIn(max = 360.dp)) {
                        items(lines) { line ->
                            Text(line, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    clipboard.setText(AnnotatedString(lines.joinToString("\n")))
                }) { Text("Copy") }
            },
            dismissButton = {
                TextButton(onClick = { PageLog.clear(); showLog = false }) { Text("Clear") }
            },
        )
    }

    if (benchOpen) {
        ModalBottomSheet(onDismissRequest = { benchOpen = false }) {
            BenchSheet(container) { route ->
                benchOpen = false
                onOpen(route)
            }
        }
    }
}

/** Marketplace's create-listing entry point. */
private const val CREATE_URL = "https://m.facebook.com/marketplace/create/"

/** Desktop Chrome UA used by the "Desktop site" escape hatch. */
private const val DESKTOP_UA =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

/** Check whether the photo viewer is open (address "/" with a big photo). */
private const val VIEWER_CHECK_JS =
    "(location.pathname==='/'&&[].some.call(document.querySelectorAll('.hscroller img')," +
        "function(i){return i.getBoundingClientRect().height>150}))"

/** Context actions for whatever Marketplace page is open. */
@Composable
private fun MarketplaceContextRail(
    path: String,
    onImport: () -> Unit,
    onScan: () -> Unit,
    onSync: () -> Unit,
    onFillDraft: () -> Unit,
    onCopilot: () -> Unit,
    onInbox: () -> Unit,
    onBench: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = Space.lg, vertical = Space.sm),
        horizontalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        when {
            path.startsWith("/marketplace/create") -> {
                AssistChip(onClick = onFillDraft, label = { Text("Fill from draft") })
                AssistChip(onClick = onCopilot, label = { Text("Ask") })
            }
            path.startsWith("/marketplace/item") -> {
                AssistChip(onClick = onImport, label = { Text("Import") })
                AssistChip(onClick = onCopilot, label = { Text("Ask") })
            }
            path.startsWith("/marketplace") -> {
                AssistChip(onClick = onScan, label = { Text("Scan results") })
                AssistChip(onClick = onCopilot, label = { Text("Ask") })
            }
            path.startsWith("/messages") || path.startsWith("/messenger") -> {
                AssistChip(onClick = onSync, label = { Text("Sync chats") })
                AssistChip(onClick = onInbox, label = { Text("Open inbox") })
            }
            else -> AssistChip(onClick = onCopilot, label = { Text("Ask Tumbil") })
        }
        AssistChip(onClick = onBench, label = { Text("Bench") })
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
}

/** Injects the right page fixes for [url]. */
private fun injectPageScripts(
    view: WebView,
    url: String,
    scripts: Map<String, String>,
    container: AppContainer,
    cleanups: Boolean,
) {
    val uri = runCatching { URI(url) }.getOrNull() ?: return
    val path = uri.path.orEmpty()
    val host = uri.host.orEmpty()
    val isFacebook = host.endsWith("facebook.com") || host.endsWith("fb.com")
    val isMarketplace = path.startsWith("/marketplace") ||
        path.startsWith("/search") ||
        path.startsWith("/photo") ||
        path.startsWith("/media")
    val isCreate = path.startsWith("/marketplace/create")
    if (isMarketplace && !isCreate && cleanups) {
        view.evaluateJavascript(scripts.getValue("chrome"), null)
        view.evaluateJavascript(scripts.getValue("panel"), null)
        view.evaluateJavascript(scripts.getValue("photo"), null)
        view.evaluateJavascript(scripts.getValue("zoom"), null)
        val filters = container.repositories.settings.filterSettings()
        val filterJson = JSONObject().apply {
            put("blockedWords", JSONArray(filters.blockedWords))
            put("hideSponsored", filters.hideSponsored)
            put("hideShipping", filters.hideShipping)
            put("hideAds", filters.hideAds)
        }
        view.evaluateJavascript("window.__tbFilter = $filterJson;", null)
        view.evaluateJavascript(scripts.getValue("declutter"), null)
    } else if (isFacebook) {
        val unclip = { view.evaluateJavascript(scripts.getValue("unclip"), null) }
        unclip()
        view.postDelayed(unclip, 800)
        view.postDelayed(unclip, 2500)
    }
}

