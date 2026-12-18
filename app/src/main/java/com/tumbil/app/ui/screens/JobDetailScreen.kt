package com.tumbil.app.ui.screens

import com.tumbil.app.ui.format.TumbilDates
import com.tumbil.app.ui.theme.tumbilColors

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.tumbil.app.AppContainer
import com.tumbil.app.ui.components.EditStockDialog
import com.tumbil.app.ui.components.EmptyState
import com.tumbil.app.ui.components.MoneyText
import com.tumbil.app.ui.components.ProgressRing
import com.tumbil.app.ui.components.StatusPill
import com.tumbil.app.ui.components.TumbilCard
import com.tumbil.app.ui.theme.Space
import com.tumbil.core.model.Job
import com.tumbil.core.model.Money
import com.tumbil.core.model.StockItem
import com.tumbil.core.rules.FixitRules
import com.tumbil.core.rules.MoneyRules
import com.tumbil.core.rules.PriceDropRules
import com.tumbil.core.rules.PriceConfidence
import com.tumbil.core.rules.StageRules
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

private val tabs = listOf("Overview", "Checklist", "Parts", "Labour", "Photos", "Listing")

/** Job detail with six focused tabs. */
@Composable
fun JobDetailScreen(
    container: AppContainer,
    jobId: String,
    onDeleted: () -> Unit = {},
    onResearch: () -> Unit = {},
) {
    val data by container.repositories.data.collectAsState()
    val job = data.jobs.firstOrNull { it.id == jobId }
    val item = job?.let { current -> data.stock.firstOrNull { it.id == current.stockItemId } }

    if (job == null || item == null) {
        EmptyState("Job not found", "It may have been removed from this workspace.")
        return
    }

    var tab by rememberSaveable { mutableStateOf(0) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val barTitle = container.agentBarTitle
    LaunchedEffect(job.id) { barTitle.set(item.name, job.stage.label) }
    DisposableEffect(job.id) {
        onDispose { barTitle.clearIf(item.name) }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            ScrollableTabRow(
                selectedTabIndex = tab,
                edgePadding = Space.lg,
                containerColor = Color.Transparent,
                divider = {},
            ) {
                tabs.forEachIndexed { index, label ->
                    Tab(
                        selected = tab == index,
                        onClick = { tab = index },
                        text = { Text(label.uppercase(), style = MaterialTheme.typography.labelSmall) },
                    )
                }
            }
            when (tab) {
                0 -> JobOverviewTab(item, job, container, scope, snackbar, onDeleted, onResearch)
                1 -> JobChecklistTab(job, container)
                2 -> JobPartsTab(job, container, scope, snackbar)
                3 -> JobLabourTab(job, container)
                4 -> JobPhotosTab(job, container)
                5 -> JobListingTab(job, container, snackbar)
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}

/** Stage, money, compliance and item facts. */
@Composable
private fun JobOverviewTab(
    item: StockItem,
    job: Job,
    container: AppContainer,
    scope: CoroutineScope,
    snackbar: SnackbarHostState,
    onDeleted: () -> Unit,
    onResearch: () -> Unit,
) {
    var showDelete by rememberSaveable { mutableStateOf(false) }
    val workspace by container.repositories.data.collectAsState()
    var showEdit by rememberSaveable { mutableStateOf(false) }
    val margin = container.jobs.margin(job.id)
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Space.lg),
        verticalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        TumbilCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Stage", style = MaterialTheme.typography.labelSmall)
                    Text(job.stage.label, style = MaterialTheme.typography.headlineMedium)
                }
                ProgressRing(
                    progress = StageRules.progress(job.stage).toFloat(),
                    size = 56.dp,
                    label = "${(StageRules.progress(job.stage) * 100).toInt()}%",
                )
            }
            Spacer(Modifier.height(Space.sm))
            val next = StageRules.next(job.stage)
            if (next != null) {
                Button(
                    onClick = {
                        scope.launch {
                            try {
                                container.jobs.advance(job.id, next)
                            } catch (error: IllegalArgumentException) {
                                snackbar.showSnackbar(error.message ?: "Cannot advance")
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Move to ${next.label}") }
            } else {
                Text("Pipeline complete", style = MaterialTheme.typography.bodyMedium)
            }
        }

        TumbilCard {
            Text("Money", style = MaterialTheme.typography.titleMedium)
            MoneyRow("Asking price", item.salePrice ?: Money.ZERO)
            MoneyRow("Purchase", item.purchaseCost)
            MoneyRow("Parts", MoneyRules.partsCost(job.parts))
            MoneyRow("Labour (${job.laborMinutes} min)", MoneyRules.laborCost(job.laborMinutes))
            HorizontalDivider(Modifier.padding(vertical = Space.xs))
            MoneyRow(
                "Margin",
                margin,
                emphasise = true,
                color = if (margin.cents >= 0) MaterialTheme.tumbilColors().success else MaterialTheme.tumbilColors().danger,
            )
        }

        val suggestion = runCatching { container.pricing.suggestFor(item.id) }.getOrNull()
        if (suggestion != null) {
            TumbilCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Price it", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.weight(1f))
                    StatusPill(
                        suggestion.confidence.name.lowercase(),
                        when (suggestion.confidence) {
                            PriceConfidence.HIGH -> MaterialTheme.tumbilColors().success
                            PriceConfidence.MEDIUM -> MaterialTheme.tumbilColors().info
                            PriceConfidence.LOW -> MaterialTheme.tumbilColors().warning
                            PriceConfidence.NONE -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
                MoneyText(suggestion.suggested, style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Range ${suggestion.low.aud()} \u2013 ${suggestion.high.aud()} \u00b7 ${suggestion.reason}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (item.salePrice != suggestion.suggested) {
                    TextButton(onClick = { container.stock.setSalePrice(item.id, suggestion.suggested) }) {
                        Text("Use ${suggestion.suggested.aud()}")
                    }
                }
            }
        }

        val daysListed = (container.clock.now() - item.createdAt).inWholeDays.toInt()
        val interest = workspace.deals.count { it.stockItemId == item.id }
        val priceDrop = item.salePrice?.let { price ->
            PriceDropRules.suggest(price, daysListed, chats = interest).takeIf { !it.amount.isZero() }
        }
        if (priceDrop != null) {
            TumbilCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Price check", style = MaterialTheme.typography.titleMedium)
                        Text(
                            priceDrop.reason,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        MoneyText(priceDrop.suggested, style = MaterialTheme.typography.titleLarge)
                    }
                    TextButton(onClick = { container.stock.setSalePrice(item.id, priceDrop.suggested) }) {
                        Text("Drop price")
                    }
                }
            }
        }

        TumbilCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Research", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Safety lines and matching notes from your knowledge base.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = {
                    container.researchIntent.open(
                        FixitRules.searchUrl(FixitRules.queryFor(item.name)),
                    )
                    onResearch()
                }) { Text("Repair guides") }
                TextButton(onClick = {
                    runCatching { container.research.research(job.id) }
                        .onSuccess { result ->
                            scope.launch {
                                snackbar.showSnackbar(
                                    if (result.added.isEmpty()) {
                                        "Nothing new to add"
                                    } else {
                                        "${result.added.size} research items added"
                                    },
                                )
                            }
                        }
                        .onFailure { error ->
                            scope.launch { snackbar.showSnackbar(error.message ?: "Research failed") }
                        }
                }) { Text("Research") }
            }
        }

        TumbilCard {
            Text("Compliance (advisory)", style = MaterialTheme.typography.titleMedium)
            Text(
                "These are recorded as advice and never block a listing.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SwitchRow("Electrical test tag", job.electricalTested) {
                container.jobs.setCompliance(job.id, electricalTested = it)
            }
            SwitchRow("Gas licence (oven)", job.gasLicensed) {
                container.jobs.setCompliance(job.id, gasLicensed = it)
            }
            SwitchRow("ACCC recall checked", job.recallChecked) {
                container.jobs.setCompliance(job.id, recallChecked = it)
            }
        }

        TumbilCard {
            Text("Item", style = MaterialTheme.typography.titleMedium)
            InfoRow("Serial", item.serial.ifBlank { "-" })
            InfoRow("Category", item.category.label)
            InfoRow("Condition", item.condition)
            InfoRow("Location", item.location.ifBlank { "-" })
            InfoRow("Status", item.status.label)
            InfoRow("Added", TumbilDates.date(item.createdAt))
        }

        Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
            TextButton(onClick = { showEdit = true }) { Text("Edit stock") }
            TextButton(onClick = { showDelete = true }) {
                Text("Delete stock", color = MaterialTheme.tumbilColors().danger)
            }
        }

        if (showEdit) {
            EditStockDialog(
                item = item,
                onDismiss = { showEdit = false },
                onSave = { updated ->
                    container.stock.update(updated)
                    showEdit = false
                },
            )
        }

        if (showDelete) {
            AlertDialog(
                onDismissRequest = { showDelete = false },
                title = { Text("Delete ${item.name}?") },
                text = { Text("This removes the item, its job, photos and listing drafts. It cannot be undone.") },
                confirmButton = {
                    TextButton(onClick = {
                        showDelete = false
                        container.photos.forJob(job.id).forEach { photo ->
                            container.photoStore.delete(photo.path)
                            container.photos.delete(photo.id)
                        }
                        container.repositories.media.listingsForJob(job.id).forEach { draft ->
                            container.repositories.media.deleteListing(draft.id)
                        }
                        container.stock.delete(item.id)
                        onDeleted()
                    }) { Text("Delete") }
                },
                dismissButton = {
                    TextButton(onClick = { showDelete = false }) { Text("Cancel") }
                },
            )
        }
    }
}

/** Labelled money row. */
@Composable
private fun MoneyRow(
    label: String,
    amount: Money,
    emphasise: Boolean = false,
    color: Color = Color.Unspecified,
) {
    Row(Modifier.fillMaxWidth().padding(vertical = Space.xxs)) {
        Text(
            label,
            style = if (emphasise) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            color = if (emphasise) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.weight(1f))
        MoneyText(amount, color = color)
    }
}

/** Labelled text row. */
@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = Space.xxs)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

/** Label with a trailing switch. */
@Composable
private fun SwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
