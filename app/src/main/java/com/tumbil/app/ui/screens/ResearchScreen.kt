package com.tumbil.app.ui.screens

import android.content.Intent
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.viewinterop.AndroidView
import com.tumbil.app.AppContainer
import com.tumbil.app.ui.components.KnowledgeImportDialog
import com.tumbil.app.ui.theme.Space
import com.tumbil.core.rules.ResearchRules
import kotlinx.coroutines.launch

/**
 * General-purpose appliance research browser.
 *
 * Separate from the Marketplace sandbox: it browses the open web, and the only
 * writes are explicit saves into the local knowledge base.
 */
@Composable
fun ResearchScreen(container: AppContainer) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var address by rememberSaveable { mutableStateOf("") }
    var currentUrl by remember { mutableStateOf("") }
    var pageTitle by remember { mutableStateOf("") }
    var pageText by remember { mutableStateOf("") }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var showSave by remember { mutableStateOf(false) }
    val workspace by container.repositories.data.collectAsState()

    val pending = container.researchIntent.pendingUrl
    LaunchedEffect(pending, webView) {
        val view = webView ?: return@LaunchedEffect
        val url = container.researchIntent.consume() ?: return@LaunchedEffect
        address = url
        view.loadUrl(url)
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = Space.lg, vertical = Space.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.sm),
            ) {
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    placeholder = { Text("Search or paste a link") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = {
                    val text = address.trim()
                    if (text.isEmpty()) return@IconButton
                    val url = if (ResearchRules.isResearchUrl(text)) text else ResearchRules.searchUrl(text)
                    webView?.loadUrl(url)
                }) { Icon(Icons.Outlined.Search, contentDescription = "Go") }
            }
            AndroidView(
                modifier = Modifier.weight(1f),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.userAgentString = settings.userAgentString.replace("; wv", "")
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                        webViewClient = object : WebViewClient() {
                            override fun onPageFinished(view: WebView, url: String) {
                                currentUrl = url
                                address = url
                                view.evaluateJavascript("document.title") { value ->
                                    pageTitle = value.stringResult() ?: ""
                                }
                                view.evaluateJavascript(
                                    "(document.body ? document.body.innerText : '').slice(0, 20000)",
                                ) { value -> pageText = value.stringResult() ?: "" }
                            }
                        }
                        loadUrl(ResearchRules.SEARCH_BASE)
                        webView = this
                    }
                },
                onRelease = { view -> view.destroy() },
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = Space.md),
                horizontalArrangement = Arrangement.spacedBy(Space.sm),
            ) {
                TextButton(enabled = pageText.isNotBlank(), onClick = { showSave = true }) {
                    Text("Save to knowledge")
                }
                TextButton(enabled = currentUrl.isNotBlank(), onClick = {
                    clipboard.setText(AnnotatedString(currentUrl))
                    scope.launch { snackbar.showSnackbar("Link copied") }
                }) { Text("Copy link") }
                TextButton(enabled = pageText.isNotBlank(), onClick = {
                    clipboard.setText(AnnotatedString(pageText.take(2000)))
                    scope.launch { snackbar.showSnackbar("Page text copied") }
                }) { Text("Copy page") }
                TextButton(enabled = pageText.isNotBlank(), onClick = {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, pageTitle.ifBlank { "Research note" })
                        putExtra(Intent.EXTRA_TEXT, pageText.take(5000))
                    }
                    context.startActivity(Intent.createChooser(intent, "Share page"))
                }) { Text("Share") }
                TextButton(enabled = pageText.isNotBlank(), onClick = { webView?.reload() }) {
                    Text("Reload")
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }

    if (showSave) {
        KnowledgeImportDialog(
            defaultTitle = pageTitle.ifBlank { "Research note" },
            text = pageText,
            documents = workspace.knowledge,
            onDismiss = { showSave = false },
            onSave = { title, category, keepBoth ->
                val result = container.knowledge.importDocument(
                    title = title,
                    text = pageText,
                    kind = "web",
                    category = category,
                    sourceUrl = currentUrl,
                    forceNew = keepBoth,
                )
                showSave = false
                val replaced = result.replaced
                scope.launch {
                    snackbar.showSnackbar(
                        if (replaced != null) {
                            "Replaced \"${replaced.title}\""
                        } else {
                            "Saved \"${result.document.title}\""
                        },
                    )
                }
            },
        )
    }
}
