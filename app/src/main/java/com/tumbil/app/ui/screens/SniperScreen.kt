package com.tumbil.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.tumbil.app.AppContainer
import com.tumbil.app.ui.components.EmptyState
import com.tumbil.app.ui.components.Stamp
import com.tumbil.app.ui.components.TicketCard
import com.tumbil.app.ui.components.TumbilCard
import com.tumbil.app.ui.theme.Space
import com.tumbil.core.model.Money

/** Sniper searches and matches; scanning happens in the Marketplace tab. */
@Composable
fun SniperScreen(container: AppContainer, onScan: () -> Unit) {
    val data by container.repositories.data.collectAsState()
    var showAdd by rememberSaveable { mutableStateOf(false) }
    var showManage by rememberSaveable { mutableStateOf(false) }
    var hideText by rememberSaveable { mutableStateOf("") }
    val matches = data.sniperMatches.filter { !it.dismissed }
    val visible = matches.filter { hideText.isBlank() || !it.title.contains(hideText, ignoreCase = true) }

    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(Space.lg),
            verticalArrangement = Arrangement.spacedBy(Space.sm),
        ) {
            item {
                TumbilCard {
                    Text("Scan Marketplace", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Open Marketplace and tap Scan. Tumbil reads the visible cards with your logged-in session and scores them against these searches.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.padding(top = Space.sm))
                    Button(onClick = onScan) { Text("Open Marketplace") }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Searches", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { showManage = true }) { Text("Manage") }
                    TextButton(onClick = { showAdd = true }) { Text("New search") }
                }
                if (data.sniperSearches.isEmpty()) {
                    Text(
                        "No saved searches yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    data.sniperSearches.forEach { search ->
                        FilterChip(
                            selected = search.enabled,
                            onClick = { container.sniper.toggleSearch(search.id, !search.enabled) },
                            label = { Text(search.name) },
                        )
                    }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Matches", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { hideText = "" }) { Text("Clear") }
                }
                OutlinedTextField(
                    value = hideText,
                    onValueChange = { hideText = it },
                    placeholder = { Text("Hide listings containing\u2026") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (visible.isEmpty()) {
                item {
                    EmptyState(
                        title = "Nothing matched yet",
                        body = "Save a search, then scan a Marketplace page to collect matches and price history.",
                    )
                }
            }
            items(visible, key = { it.id }) { match ->
                TicketCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(match.title, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${match.price?.aud() ?: "No price"} \u00b7 ${match.city ?: "unknown city"}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Stamp("${match.score}", rotate = -4f)
                    }
                    Row {
                        TextButton(onClick = {
                            container.marketplaceIntent.open(match.url, importAfterLoad = true)
                            onScan()
                        }) { Text("Import") }
                        TextButton(onClick = {
                            container.marketplaceIntent.open(match.url)
                            onScan()
                        }) { Text("Show listing") }
                        TextButton(onClick = {
                            container.sniper.recordBuy(match.id, match.price ?: Money.ZERO)
                            container.sniper.dismiss(match.id)
                        }) { Text("Bought it") }
                        TextButton(onClick = { container.sniper.dismiss(match.id) }) { Text("Dismiss") }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var name by rememberSaveable { mutableStateOf("") }
        var query by rememberSaveable { mutableStateOf("") }
        var maxPrice by rememberSaveable { mutableStateOf("") }
        var keywords by rememberSaveable { mutableStateOf("") }
        var excludeKeywords by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("New Sniper search") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true)
                    OutlinedTextField(query, { query = it }, label = { Text("Query") }, singleLine = true)
                    OutlinedTextField(maxPrice, { maxPrice = it }, label = { Text("Max price (optional)") }, singleLine = true)
                    OutlinedTextField(keywords, { keywords = it }, label = { Text("Required keywords, comma separated") }, singleLine = true)
                    OutlinedTextField(excludeKeywords, { excludeKeywords = it }, label = { Text("Exclude keywords, comma separated") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank() && query.isNotBlank(), onClick = {
                    container.sniper.addSearch(
                        name = name.trim(),
                        query = query.trim(),
                        maxPrice = Money.parse(maxPrice),
                        keywords = keywords.split(',').map { it.trim() }.filter { it.isNotEmpty() },
                        excludeKeywords = excludeKeywords.split(',').map { it.trim() }.filter { it.isNotEmpty() },
                    )
                    showAdd = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } },
        )
    }

    if (showManage) {
        AlertDialog(
            onDismissRequest = { showManage = false },
            title = { Text("Saved searches") },
            text = {
                Column {
                    if (data.sniperSearches.isEmpty()) {
                        Text("No saved searches.")
                    }
                    data.sniperSearches.forEach { search ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(search.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    search.query,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(onClick = { container.sniper.deleteSearch(search.id) }) {
                                Text("Delete")
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showManage = false }) { Text("Close") }
            },
        )
    }
}
