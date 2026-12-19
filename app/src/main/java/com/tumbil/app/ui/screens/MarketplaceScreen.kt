package com.tumbil.app.ui.screens
import com.tumbil.core.model.Money
import com.tumbil.app.ui.components.ImportDraftDialog

import com.tumbil.core.rules.ImportDraft
import com.tumbil.core.rules.MarketplaceRules
import com.tumbil.core.rules.SniperRules

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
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
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.tumbil.app.AppContainer
import com.tumbil.app.marketplace.MarketplaceMode
import com.tumbil.app.marketplace.MarketplacePolicy
import com.tumbil.app.marketplace.TumbilBridge
import com.tumbil.app.marketplace.PageLog
import com.tumbil.app.ui.theme.Space
import com.tumbil.core.model.ListingDraft
import java.net.URI
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.resume
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONArray
import org.json.JSONObject

/**
 * Marketplace-only browser.
 *
 * Ports the Marketplace allowlist, bounce, login repair, page clean-up and
 * photo-viewer behaviour of the base app, and adds Tumbil's listing import and
 * Sniper scan on top of the logged-in session.
 */
@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled", "RestrictedApi") // the requested-with allowlist has no public equivalent
@Composable
fun MarketplaceScreen(
    container: AppContainer,
    onCopilot: () -> Unit = {},
    onOpenInbox: () -> Unit = {},
    onOpen: (String) -> Unit = {},
    onLeave: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var fileCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var showTools by remember { mutableStateOf(false) }
    var showDrafts by remember { mutableStateOf(false) }
    var pendingPublish by remember { mutableStateOf<ListingDraft?>(null) }
    var pendingPhotoUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var photoRequestAt by remember { mutableStateOf(0L) }
    var showLog by remember { mutableStateOf(false) }
    var cleanups by remember { mutableStateOf(false) }
    var currentPath by remember { mutableStateOf("") }
    var desktop by remember { mutableStateOf(false) }
    var mobileUa by remember { mutableStateOf("") }
    var bridgeRequest by remember { mutableStateOf<String?>(null) }
    var selfTestPending by remember { mutableStateOf(false) }
    var inboxFallbackTried by remember { mutableStateOf(false) }
    var pendingImport by remember { mutableStateOf<ImportDraft?>(null) }
    var chatsOpen by remember { mutableStateOf(false) }
    var showSnipe by remember { mutableStateOf(false) }
    var currentUrl by remember { mutableStateOf("") }
    var signedIn by remember { mutableStateOf(false) }
    val workspace by container.repositories.data.collectAsState()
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

    fun captureSelfTest(view: WebView) {
        PageLog.record(
            "SELF",
            "webview ${WebViewCompat.getCurrentWebViewPackage(context)?.versionName ?: "?"}",
        )
        view.evaluateJavascript(SELF_TEST_JS) { value ->
            PageLog.record("SELF", value.stringResult() ?: value)
        }
    }

    val pendingUrl = container.marketplaceIntent.pendingUrl
    LaunchedEffect(pendingUrl, webView) {
        val view = webView ?: return@LaunchedEffect
        val url = container.marketplaceIntent.consume() ?: return@LaunchedEffect
        PageLog.record("CHATS", "open ${url.take(60)}")
        view.loadUrl(url)
    }

    BackHandler {
        val view = webView
        if (view != null && view.canGoBack()) view.goBack() else onLeave()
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
            delay(1500)
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            if (pageLoading) {
                androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            MarketplaceContextRail(
                signedIn = signedIn,
                onChats = { chatsOpen = true },
                onHome = { webView?.loadUrl(MarketplacePolicy.HOME) },
                onRefresh = { webView?.reload() },
                onSnipe = { showSnipe = true },
                onTools = { showTools = true },
                onCopilot = onCopilot,
                onLogin = { webView?.loadUrl(MarketplacePolicy.LOGIN) },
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
            PullToRefreshBox(
                isRefreshing = pageLoading,
                onRefresh = { webView?.reload() },
                modifier = Modifier.weight(1f),
            ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        isNestedScrollingEnabled = true
                        overScrollMode = android.view.View.OVER_SCROLL_NEVER
                        with(settings) {
                            javaScriptEnabled = true
                            domStorageEnabled = true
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
                        if (desktop) {
                            settings.userAgentString = DESKTOP_UA
                            applyClientHints(this, mobile = false)
                        } else {
                            applyClientHints(this, mobile = true)
                        }
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                        webViewClient = MarketplaceClient(
                            context = ctx,
                            policy = policy,
                            rootUntil = rootUntil,
                            scripts = scripts,
                            onUrlChanged = { url ->
                                currentUrl = url
                                currentPath = runCatching { URI(url).path }.getOrNull() ?: currentPath
                            },
                            onLoading = { loading -> pageLoading = loading },
                            onPageReady = { view, url ->
                                currentUrl = url
                                signedIn = CookieManager.getInstance()
                                    .getCookie("https://www.facebook.com")
                                    ?.contains("c_user=") == true
                                currentPath = runCatching { URI(url).path }.getOrNull() ?: currentPath
                                injectPageScripts(view, url, scripts, container, cleanups)
                                view.evaluateJavascript(
                                    "(document.body ? document.body.innerText : '').slice(0, 2000)",
                                ) { text ->
                                    if (selfTestPending) {
                                        selfTestPending = false
                                        view.postDelayed({ captureSelfTest(view) }, 1500)
                                    }
                                    val pageText = text.stringResult()
                                    container.pageContext.update(url, pageText)
                                    if (!desktop && pageText != null &&
                                        MarketplaceRules.isUnsupportedPage(pageText.take(400))
                                    ) {
                                        desktop = true
                                        view.settings.userAgentString = DESKTOP_UA
                                        applyClientHints(view, mobile = false)
                                        PageLog.record("AUTO", "unsupported browser page; switching to the desktop site")
                                        view.reload()
                                    }
                                }
                                if (container.marketplaceIntent.consumeImport()) {
                                    importListing(view, scripts, container, scope, snackbar) { pendingImport = it }
                                }
                                val draft = pendingPublish
                                if (draft != null && url.contains("/marketplace/create")) {
                                    pendingPublish = null
                                    fillListing(view, scripts, container, draft, scope, snackbar, context) { uris ->
                                        pendingPhotoUris = uris
                                        photoRequestAt = System.currentTimeMillis()
                                    }
                                }
                            },
                            onError = { message -> loadError = message },
                        )
                        webChromeClient = object : WebChromeClient() {
                            override fun onConsoleMessage(message: ConsoleMessage): Boolean {
                                val text = message.message()
                                if (message.messageLevel() == ConsoleMessage.MessageLevel.ERROR &&
                                    CONSOLE_NOISE.none { it in text }
                                ) {
                                    PageLog.record("JS", "$text @${message.lineNumber()}")
                                }
                                return false
                            }

                            override fun onShowFileChooser(
                                view: WebView?,
                                callback: ValueCallback<Array<Uri>>?,
                                params: FileChooserParams?,
                            ): Boolean {
                                val photos = pendingPhotoUris
                                if (photos.isNotEmpty() && System.currentTimeMillis() - photoRequestAt < 20_000) {
                                    callback?.onReceiveValue(photos.toTypedArray())
                                    pendingPhotoUris = emptyList()
                                    return true
                                }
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
                        loadUrl(MarketplaceMode.homeUrl(desktop))
                        webView = this
                    }
                },
                update = { view -> webView = view },
                onRelease = { view -> view.destroy() },
            )
            }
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
                        "import" -> importListing(webView, scripts, container, scope, snackbar) { pendingImport = it }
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

    val draftToImport = pendingImport
    if (draftToImport != null) {
        ImportDraftDialog(
            draft = draftToImport,
            onDismiss = { pendingImport = null },
            onSave = { edited ->
                container.stock.add(
                    name = edited.title.take(80),
                    purchaseCost = Money.ZERO,
                    category = edited.category,
                    salePrice = edited.price,
                    location = edited.location,
                    sourceListingUrl = edited.sourceUrl,
                    notes = listOf(edited.model, edited.condition, edited.notes)
                        .filter { it.isNotBlank() }
                        .joinToString(" \u00b7 "),
                )
                pendingImport = null
                scope.launch { snackbar.showSnackbar("Imported ${edited.title.take(40)}") }
            },
        )
    }

    if (showSnipe) {
        ModalBottomSheet(onDismissRequest = { showSnipe = false }) {
            Column(Modifier.fillMaxWidth().padding(horizontal = Space.lg, vertical = Space.sm)) {
                Text("Snipe", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Marketplace actions for this page.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = {
                    showSnipe = false
                    scanWithSniper(webView, scripts, container, scope, snackbar)
                }) { Text("Scan results") }
                TextButton(onClick = {
                    showSnipe = false
                    importListing(webView, scripts, container, scope, snackbar) { pendingImport = it }
                }) { Text("Import listing") }
                TextButton(onClick = {
                    showSnipe = false
                    syncThreads(webView, scripts, container, scope, snackbar)
                }) { Text("Sync chats") }
                TextButton(onClick = {
                    showSnipe = false
                    showDrafts = true
                }) { Text("Fill from draft") }
                TextButton(onClick = {
                    showSnipe = false
                    val seed = SniperRules.searchFromUrl(currentUrl)
                    if (seed == null) {
                        scope.launch { snackbar.showSnackbar("Open a Marketplace search or category first") }
                    } else {
                        container.sniper.addSearch(seed.name, seed.query, category = seed.category)
                        scope.launch { snackbar.showSnackbar("Saved \"${seed.name}\"") }
                    }
                }) { Text("Save this search") }
                TextButton(onClick = {
                    showSnipe = false
                    cleanups = !cleanups
                    webView?.reload()
                }) {
                    Text(if (cleanups) "Turn page clean-up off" else "Turn page clean-up on (experimental)")
                }
                Spacer(Modifier.height(Space.lg))
            }
        }
    }

    if (chatsOpen) {
        ModalBottomSheet(onDismissRequest = { chatsOpen = false }) {
            Column(Modifier.fillMaxWidth().padding(horizontal = Space.lg, vertical = Space.sm)) {
                Text("Chats", style = MaterialTheme.typography.titleMedium)
                Text(
                    "The Marketplace inbox URL redirects home, so open your listings (buyer threads live there), the Messenger inbox, or the local buyer inbox.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = {
                    chatsOpen = false
                    PageLog.record("CHATS", "requested your listings")
                    container.marketplaceIntent.open(MarketplaceMode.sellingUrl())
                }) { Text("Your listings (Marketplace chats)") }
                TextButton(onClick = {
                    chatsOpen = false
                    PageLog.record("CHATS", "requested messenger mobile")
                    webView?.let { view ->
                        if (desktop) {
                            desktop = false
                            view.settings.userAgentString = mobileUa
                            applyClientHints(view, mobile = true)
                        }
                        view.loadUrl(MarketplaceMode.mobileMessagesUrl())
                    }
                }) { Text("Messages (mobile)") }
                TextButton(onClick = {
                    chatsOpen = false
                    PageLog.record("CHATS", "requested messenger desktop")
                    webView?.let { view ->
                        if (MarketplaceMode.needsDesktopForChats(desktop)) {
                            desktop = true
                            view.settings.userAgentString = DESKTOP_UA
                            applyClientHints(view, mobile = false)
                        }
                        view.loadUrl(MarketplaceMode.messagesUrl())
                    }
                }) { Text("All messages (desktop)") }
                TextButton(onClick = {
                    chatsOpen = false
                    PageLog.record("CHATS", "requested buyer inbox")
                    onOpenInbox()
                }) { Text("Buyer inbox in Tumbil") }
                Spacer(Modifier.height(Space.lg))
            }
        }
    }

    if (showDrafts) {
        val drafts = workspace.listingDrafts.sortedByDescending { it.createdAt }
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
                Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    TextButton(onClick = {
                        clipboard.setText(AnnotatedString(lines.joinToString("\n")))
                    }) { Text("Copy") }
                    TextButton(onClick = {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "Tumbil page log")
                            putExtra(Intent.EXTRA_TEXT, lines.joinToString("\n"))
                        }
                        context.startActivity(Intent.createChooser(intent, "Share page log"))
                    }) { Text("Share") }
                }
            },
            dismissButton = {
                TextButton(onClick = { PageLog.clear(); showLog = false }) { Text("Clear") }
            },
        )
    }

    if (showTools) {
        ModalBottomSheet(onDismissRequest = { showTools = false }) {
            Column(Modifier.fillMaxWidth().padding(horizontal = Space.lg, vertical = Space.sm)) {
                Text("Marketplace tools", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = {
                    showTools = false
                    desktop = !desktop
                    val view = webView ?: return@TextButton
                    view.settings.userAgentString = if (desktop) DESKTOP_UA else mobileUa
                    applyClientHints(view, mobile = !desktop)
                    PageLog.record("MODE", if (desktop) "desktop" else "mobile")
                    view.reload()
                }) { Text(if (desktop) "Switch to mobile site" else "Switch to desktop site") }
                TextButton(onClick = {
                    showTools = false
                    webView?.let { view ->
                        if (pageLoading) selfTestPending = true else captureSelfTest(view)
                    }
                }) { Text("Marketplace self-test") }
                TextButton(onClick = {
                    showTools = false
                    showLog = true
                }) { Text("Page log") }
                TextButton(onClick = {
                    showTools = false
                    val view = webView ?: return@TextButton
                    if (MarketplaceMode.needsDesktopForChats(desktop)) {
                        desktop = true
                        view.settings.userAgentString = DESKTOP_UA
                        applyClientHints(view, mobile = false)
                        PageLog.record("MODE", "desktop for chats")
                    }
                    view.loadUrl(MarketplaceMode.messagesUrl())
                }) { Text("Open Messenger (desktop)") }
                TextButton(onClick = {
                    showTools = false
                    val url = webView?.url ?: return@TextButton
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                }) { Text("Open page in browser") }
                TextButton(onClick = {
                    showTools = false
                    if (workspace.listingDrafts.isEmpty()) {
                        scope.launch { snackbar.showSnackbar("Generate a listing from a job first") }
                    } else {
                        showDrafts = true
                    }
                }) { Text("List an item") }
                Spacer(Modifier.height(Space.lg))
            }
        }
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

/** Desktop Chrome UA used for the default desktop experience. */
private const val DESKTOP_UA =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

/** Check whether the photo viewer is open (address "/" with a big photo). */
private const val VIEWER_CHECK_JS =
    "(location.pathname==='/'&&[].some.call(document.querySelectorAll('.hscroller img')," +
        "function(i){return i.getBoundingClientRect().height>150}))"

/** Context actions for whatever Marketplace page is open. */
@Composable
private fun MarketplaceContextRail(
    signedIn: Boolean,
    onChats: () -> Unit,
    onHome: () -> Unit,
    onRefresh: () -> Unit,
    onSnipe: () -> Unit,
    onTools: () -> Unit,
    onCopilot: () -> Unit,
    onLogin: () -> Unit,
    onBench: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = Space.lg, vertical = Space.sm),
        horizontalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        AssistChip(onClick = onChats, label = { Text("Chats") })
        AssistChip(onClick = onHome, label = { Text("Home") })
        AssistChip(onClick = onRefresh, label = { Text("Refresh") })
        AssistChip(onClick = onSnipe, label = { Text("Snipe") })
        AssistChip(onClick = onTools, label = { Text("Tools") })
        AssistChip(onClick = onCopilot, label = { Text("Ask") })
        if (!signedIn) {
            AssistChip(onClick = onLogin, label = { Text("Log in") })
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
    if (isMarketplace && !isCreate) {
        if (cleanups) {
            view.evaluateJavascript(scripts.getValue("chrome"), null)
            view.evaluateJavascript(scripts.getValue("photo"), null)
            view.evaluateJavascript(scripts.getValue("zoom"), null)
        }
        view.evaluateJavascript(scripts.getValue("panel"), null)
        val workspace = container.repositories.data.value
        val owned = workspace.stock.mapNotNull { item ->
            item.sourceListingUrl?.let(MarketplaceRules::itemIdFrom)
        }
        val wanted = workspace.deals
            .filter { it.stage != com.tumbil.core.model.DealStage.SOLD && it.stage != com.tumbil.core.model.DealStage.LOST }
            .map { it.wantedCategory.label }
            .distinct()
        view.evaluateJavascript(
            "window.__tbOwnedIds = ${JSONArray(owned)}; window.__tbWanted = ${JSONArray(wanted)};",
            null,
        )
        view.evaluateJavascript(scripts.getValue("badges"), null)
        val filters = container.repositories.settings.filterSettings()
        val wantsFilter = filters.hideAds || filters.hideSponsored || filters.hideShipping ||
            filters.blockedWords.isNotEmpty()
        if (wantsFilter) {
            val filterJson = JSONObject().apply {
                put("blockedWords", JSONArray(filters.blockedWords))
                put("hideSponsored", filters.hideSponsored)
                put("hideShipping", filters.hideShipping)
                put("hideAds", filters.hideAds)
            }
            view.evaluateJavascript("window.__tbFilter = $filterJson;", null)
            view.evaluateJavascript(scripts.getValue("declutter"), null)
        }
    } else if (isFacebook) {
        val unclip = { view.evaluateJavascript(scripts.getValue("unclip"), null) }
        unclip()
        view.postDelayed(unclip, 800)
        view.postDelayed(unclip, 2500)
    }
}

/** Console messages that are Facebook's own deprecation noise, not failures. */
private val CONSOLE_NOISE = listOf(
    "Permissions policy violation",
    "Deprecated feature used",
    "The deviceorientation",
    "still waiting on run dependencies",
    "Unknown sync trigger",
)
