package com.tumbil.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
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
import com.tumbil.app.ui.components.FlowTopBar
import com.tumbil.app.ui.components.MoneyText
import com.tumbil.app.ui.components.Stamp
import com.tumbil.app.ui.components.TicketCard
import com.tumbil.app.ui.components.StatusPill
import com.tumbil.app.ui.components.TumbilCard
import com.tumbil.app.ui.theme.BrandColors
import com.tumbil.app.ui.theme.Space

/** Parts catalogue with low-stock flags and one-tap restock. */
@Composable
fun PartsScreen(container: AppContainer, onBack: () -> Unit) {
    val data by container.repositories.data.collectAsState()
    var showAdd by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        FlowTopBar(
            "Parts",
            subtitle = "${data.catalogParts.count { it.isLowStock() }} low",
            onBack = onBack,
            actions = { TextButton(onClick = { showAdd = true }) { Text("Add") } },
        )
        if (data.catalogParts.isEmpty()) {
            EmptyState(
                title = "No parts yet",
                body = "Add the parts you keep on the shelf so jobs can pull them with one tap.",
                actionLabel = "Add part",
                onAction = { showAdd = true },
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(Space.lg),
                verticalArrangement = Arrangement.spacedBy(Space.sm),
            ) {
                items(data.catalogParts.sortedBy { it.name }, key = { it.id }) { part ->
                    TicketCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(part.name, style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
                                    if (part.isLowStock()) {
                                        Spacer(Modifier.padding(horizontal = Space.xs))
                                        Stamp("low", colour = BrandColors.Warning, rotate = -3f)
                                    }
                                }
                                Text(
                                    listOfNotNull(
                                        part.supplier.ifBlank { null },
                                        part.cost.aud(),
                                        part.partNumber.ifBlank { null },
                                    ).joinToString(" \u00b7 ").ifEmpty { "No supplier" },
                                    style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                                    color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    "${part.stockQty}",
                                    style = androidx.compose.material3.MaterialTheme.typography.headlineMedium,
                                    color = if (part.isLowStock()) BrandColors.Warning else androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    "in stock",
                                    style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                                    color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(onClick = { container.catalog.restock(part.id, 1) }) { Text("+1") }
                        }
                    }
                }
            }
        }
    }
    if (showAdd) {
        var name by rememberSaveable { mutableStateOf("") }
        var cost by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Add catalogue part") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true)
                    OutlinedTextField(cost, { cost = it }, label = { Text("Cost (A$)") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    container.catalog.add(name.trim(), cost = com.tumbil.core.model.Money.parse(cost) ?: com.tumbil.core.model.Money.ZERO)
                    showAdd = false
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } },
        )
    }
}

/** Physical stocktake over the stock list. */
@Composable
fun StocktakeScreen(container: AppContainer, onBack: () -> Unit) {
    val data by container.repositories.data.collectAsState()
    val summary = container.stocktake.summary()
    Column(Modifier.fillMaxSize()) {
        FlowTopBar("Stocktake", subtitle = "Count what is on the shelf", onBack = onBack)
        LazyColumn(
            contentPadding = PaddingValues(Space.lg),
            verticalArrangement = Arrangement.spacedBy(Space.sm),
        ) {
            item {
                TicketCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${summary.counted} counted \u00b7 ${summary.uncounted} to go",
                            style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Stamp("pass", rotate = 3f)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MoneyText(summary.totalValue, style = androidx.compose.material3.MaterialTheme.typography.headlineMedium)
                        Spacer(Modifier.weight(1f))
                        if (summary.missing > 0) {
                            StatusPill("${summary.missing} missing", BrandColors.Danger)
                        }
                    }
                }
            }
            items(data.stock, key = { it.id }) { item ->
                TumbilCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(item.name, style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
                            Text(
                                "${item.location.ifBlank { "no bay" }} \u00b7 ${if (item.lastCountedAt != null) "counted" else "not counted"}",
                                style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                                color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (item.lastCountedAt != null) {
                            Stamp("counted", colour = BrandColors.Success, rotate = -3f)
                            Spacer(Modifier.padding(horizontal = Space.xs))
                        }
                        TextButton(onClick = { container.stocktake.count(item.id) }) { Text("Count") }
                    }
                }
            }
        }
    }
}

/** Customer list with lifetime spend and wants. */
@Composable
fun CustomersScreen(container: AppContainer, onBack: () -> Unit) {
    val data by container.repositories.data.collectAsState()
    Column(Modifier.fillMaxSize()) {
        FlowTopBar("Customers", subtitle = "${data.customers.size} leads", onBack = onBack)
        if (data.customers.isEmpty()) {
            EmptyState(
                title = "No customers yet",
                body = "Capture a lead from a conversation or open a deal and the buyer lands here.",
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(Space.lg),
                verticalArrangement = Arrangement.spacedBy(Space.sm),
            ) {
                items(data.customers, key = { it.id }) { customer ->
                    TumbilCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(customer.name, style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
                                    Spacer(Modifier.padding(horizontal = Space.xs))
                                    Stamp(customer.status, rotate = 0f)
                                }
                                Text(
                                    listOfNotNull(
                                        customer.channel,
                                        customer.wants.takeIf { it.isNotEmpty() }?.joinToString(", "),
                                    ).joinToString(" \u00b7 "),
                                    style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                                    color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            MoneyText(customer.totalSpent)
                        }
                    }
                }
            }
        }
    }
}

/** Knowledge base with search and capture. */
@Composable
fun KnowledgeScreen(container: AppContainer, onBack: () -> Unit) {
    val data by container.repositories.data.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    var showAdd by rememberSaveable { mutableStateOf(false) }
    val hits = if (query.isBlank()) emptyList() else container.knowledge.search(query)
    Column(Modifier.fillMaxSize()) {
        FlowTopBar(
            "Knowledge",
            subtitle = "${data.knowledge.size} documents",
            onBack = onBack,
            actions = { TextButton(onClick = { showAdd = true }) { Text("Add") } },
        )
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search manuals and notes") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = Space.lg),
        )
        LazyColumn(
            contentPadding = PaddingValues(Space.lg),
            verticalArrangement = Arrangement.spacedBy(Space.sm),
        ) {
            if (query.isNotBlank()) {
                item {
                    Text(
                        "${hits.size} match${if (hits.size == 1) "" else "es"}",
                        style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                    )
                }
                items(hits, key = { it.chunkId }) { hit ->
                    TumbilCard {
                        Text(hit.documentTitle, style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
                        Text(
                            hit.text,
                            style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                            color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                items(data.knowledge, key = { it.id }) { document ->
                    TumbilCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                document.title,
                                style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f),
                            )
                            Stamp(document.kind, rotate = 2f)
                        }
                        Text(
                            "${document.category.label} \u00b7 ${document.chunks.size} chunks",
                            style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                            color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
    if (showAdd) {
        var title by rememberSaveable { mutableStateOf("") }
        var text by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Add knowledge") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true)
                    OutlinedTextField(text, { text = it }, label = { Text("Text") }, minLines = 4)
                }
            },
            confirmButton = {
                TextButton(enabled = title.isNotBlank() && text.isNotBlank(), onClick = {
                    container.knowledge.addDocument(title.trim(), text.trim())
                    showAdd = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } },
        )
    }
}
