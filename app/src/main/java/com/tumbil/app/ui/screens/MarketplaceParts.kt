package com.tumbil.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tumbil.app.marketplace.MarketplacePageContext
import com.tumbil.app.ui.components.StatusPill
import com.tumbil.app.ui.components.TicketCard
import com.tumbil.app.ui.theme.Space
import com.tumbil.app.ui.theme.tumbilColors
import com.tumbil.core.rules.MarketplaceEvent
import android.webkit.WebView

@Composable
internal fun MarketplaceContextRail(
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
internal fun injectPageScripts(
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
