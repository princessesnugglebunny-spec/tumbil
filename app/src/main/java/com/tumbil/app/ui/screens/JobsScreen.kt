package com.tumbil.app.ui.screens

import com.tumbil.app.ui.theme.tumbilColors

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File
import androidx.compose.ui.unit.dp
import com.tumbil.app.AppContainer
import com.tumbil.app.ui.components.AddStockDialog
import com.tumbil.app.ui.components.EmptyState
import com.tumbil.app.ui.components.MoneyText
import com.tumbil.app.ui.components.ProgressRing
import com.tumbil.app.ui.components.StageChip
import com.tumbil.app.ui.components.StatusPill
import com.tumbil.app.ui.components.TumbilCard
import com.tumbil.app.ui.theme.Space
import com.tumbil.core.model.Job
import com.tumbil.core.model.JobStage
import com.tumbil.core.model.StockItem
import com.tumbil.core.rules.StageRules
import kotlinx.coroutines.launch

/** One stock item joined with its refurb job. */
private data class JobRow(val stock: StockItem, val job: Job)

/** Jobs list and stage board. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JobsScreen(container: AppContainer, onOpenJob: (String) -> Unit) {
    val data by container.repositories.data.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    var board by rememberSaveable { mutableStateOf(false) }
    var showAddStock by rememberSaveable { mutableStateOf(false) }
    var selecting by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val rows = remember(data, query) {
        data.jobs
            .mapNotNull { job ->
                data.stock.firstOrNull { it.id == job.stockItemId }?.let { JobRow(it, job) }
            }
            .filter { query.isBlank() || it.stock.name.contains(query, ignoreCase = true) }
            .sortedByDescending { it.job.updatedAt }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search stock") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = Space.lg),
            )
            Row(
                modifier = Modifier.padding(horizontal = Space.lg, vertical = Space.sm),
                horizontalArrangement = Arrangement.spacedBy(Space.sm),
            ) {
                FilterChip(selected = !board && !selecting, onClick = { board = false; selecting = false }, label = { Text("List") })
                FilterChip(selected = board && !selecting, onClick = { board = true; selecting = false }, label = { Text("Board") })
                TextButton(onClick = {
                    val rows = buildList {
                        add("id,name,category,status,purchase,price,location,serial")
                        data.stock.forEach {
                            add(
                                listOf(
                                    it.id,
                                    it.name.csv(),
                                    it.category.label,
                                    it.status.label,
                                    it.purchaseCost.plain(),
                                    it.salePrice?.plain().orEmpty(),
                                    it.location.csv(),
                                    it.serial.csv(),
                                ).joinToString(","),
                            )
                        }
                    }
                    val directory = File(context.cacheDir, "shared").apply { mkdirs() }
                    val file = File(directory, "stock.csv")
                    file.writeText(rows.joinToString("\n"))
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/csv"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(intent, "Export stock"))
                }) { Text("CSV") }
                FilterChip(
                    selected = selecting,
                    onClick = {
                        selecting = !selecting
                        if (!selecting) selected = emptySet()
                    },
                    label = { Text("Select") },
                )
            }
            if (rows.isEmpty()) {
                EmptyState(
                    title = "No jobs yet",
                    body = "Add a piece of stock and Tumbil opens a refurb job with the right checklist.",
                    actionLabel = "Add stock",
                    onAction = { showAddStock = true },
                )
            } else if (board) {
                JobsBoard(rows, container, scope, snackbar, onOpenJob)
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(Space.lg, Space.sm, Space.lg, Space.bottomInset),
                    verticalArrangement = Arrangement.spacedBy(Space.md),
                ) {
                    items(rows, key = { it.job.id }) { row ->
                        val haptic = LocalHapticFeedback.current
                        val dismissState = rememberSwipeToDismissBoxState(
                            confirmValueChange = { value ->
                                if (value == SwipeToDismissBoxValue.StartToEnd) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    val next = StageRules.next(row.job.stage)
                                    if (next != null) {
                                        runCatching { container.jobs.advance(row.job.id, next) }
                                    }
                                }
                                false
                            },
                        )
                        SwipeToDismissBox(
                            state = dismissState,
                            enableDismissFromEndToStart = false,
                            backgroundContent = {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(MaterialTheme.colorScheme.primaryContainer)
                                        .padding(horizontal = Space.lg),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        "Advance stage",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            },
                            modifier = Modifier.animateItem(),
                        ) {
                            JobCard(
                            row = row,
                            container = container,
                            onClick = {
                                if (selecting) {
                                    selected = if (row.job.id in selected) {
                                        selected - row.job.id
                                    } else {
                                        selected + row.job.id
                                    }
                                } else {
                                    onOpenJob(row.job.id)
                                }
                            },
                            selection = if (selecting) row.job.id in selected else null,
                            )
                        }
                    }
                }
            }
        }
        FloatingActionButton(
            onClick = { showAddStock = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(Space.lg),
        ) {
            Icon(Icons.Outlined.Add, contentDescription = "Add stock")
        }
        if (selecting && selected.isNotEmpty()) {
            TumbilCard(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = Space.lg)
                    .padding(bottom = 88.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${selected.size} selected",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = {
                        val count = selected.size
                        selected.forEach { id ->
                            val job = data.jobs.firstOrNull { it.id == id } ?: return@forEach
                            StageRules.next(job.stage)?.let { next ->
                                runCatching { container.jobs.advance(id, next) }
                            }
                        }
                        selected = emptySet()
                        selecting = false
                        scope.launch {
                            snackbar.showSnackbar("Advanced $count job${if (count == 1) "" else "s"}")
                        }
                    }) { Text("Advance") }
                    TextButton(onClick = {
                        selected = emptySet()
                        selecting = false
                    }) { Text("Clear") }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }

    if (showAddStock) {
        AddStockDialog(
            onDismiss = { showAddStock = false },
            onAdd = { name, cost, category, salePrice, serial ->
                container.stock.add(
                    name = name,
                    purchaseCost = cost,
                    category = category,
                    salePrice = salePrice,
                    serial = serial,
                )
                showAddStock = false
            },
        )
    }
}

/** One job card with its stage ring and margin. */
@Composable
private fun JobCard(
    row: JobRow,
    container: AppContainer,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selection: Boolean? = null,
    onAdvance: (() -> Unit)? = null,
) {
    val margin = container.jobs.margin(row.job.id)
    TumbilCard(modifier = modifier, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (selection != null) {
                Checkbox(checked = selection, onCheckedChange = { onClick() })
            }
            Column(Modifier.weight(1f)) {
                Text(row.stock.name, style = MaterialTheme.typography.titleLarge)
                Text(
                    "${row.stock.category.label} \u00b7 ${row.job.passedChecks()}/${row.job.checklist.size} checks",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            ProgressRing(
                progress = StageRules.progress(row.job.stage).toFloat(),
                size = 44.dp,
                label = "${(StageRules.progress(row.job.stage) * 100).toInt()}%",
            )
        }
        Spacer(Modifier.height(Space.sm))
        Row(verticalAlignment = Alignment.CenterVertically) {
            StageChip(row.job.stage)
            Spacer(Modifier.weight(1f))
            MoneyText(
                margin,
                color = if (margin.cents >= 0) MaterialTheme.tumbilColors().success else MaterialTheme.tumbilColors().danger,
            )
        }
        val next = StageRules.next(row.job.stage)
        if (onAdvance != null && next != null) {
            TextButton(onClick = onAdvance) {
                Text("Move to ${next.label}")
            }
        }
    }
}

/** Horizontal stage board with guarded advance actions. */
@Composable
private fun JobsBoard(
    rows: List<JobRow>,
    container: AppContainer,
    scope: kotlinx.coroutines.CoroutineScope,
    snackbar: SnackbarHostState,
    onOpenJob: (String) -> Unit,
) {
    LazyRow(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(Space.lg, Space.sm, Space.lg, Space.bottomInset),
        horizontalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        items(JobStage.entries) { stage ->
            val stageRows = rows.filter { it.job.stage == stage }
            Column(Modifier.width(260.dp).fillMaxHeight()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stage.label.uppercase(), style = MaterialTheme.typography.labelSmall)
                    Spacer(Modifier.weight(1f))
                    StatusPill("${stageRows.size}")
                }
                Spacer(Modifier.height(Space.sm))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    items(stageRows, key = { it.job.id }) { row ->
                        JobCard(
                            row = row,
                            container = container,
                            onClick = { onOpenJob(row.job.id) },
                            modifier = Modifier.animateItem(),
                            onAdvance = {
                                val next = StageRules.next(row.job.stage)
                                if (next != null) {
                                    scope.launch {
                                        try {
                                            container.jobs.advance(row.job.id, next)
                                        } catch (error: IllegalArgumentException) {
                                            snackbar.showSnackbar(error.message ?: "Cannot advance")
                                        }
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

/** Quotes a CSV field when it needs it. */
private fun String.csv(): String =
    if (contains(',') || contains('"')) "\"" + replace("\"", "\"\"") + "\"" else this
