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
import androidx.compose.ui.unit.dp
import com.tumbil.app.AppContainer
import com.tumbil.app.ui.components.AddStockDialog
import com.tumbil.app.ui.components.EmptyState
import com.tumbil.app.ui.components.FlowTopBar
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
@Composable
fun JobsScreen(container: AppContainer, onOpenJob: (String) -> Unit, onBack: () -> Unit = {}) {
    val data by container.repositories.data.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    var board by rememberSaveable { mutableStateOf(false) }
    var showAddStock by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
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
            FlowTopBar(
                title = "Jobs",
                subtitle = "${data.jobs.count { it.stage != JobStage.SOLD }} active \u00b7 ${data.stock.size} items",
                onBack = onBack,
            )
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
                FilterChip(selected = !board, onClick = { board = false }, label = { Text("List") })
                FilterChip(selected = board, onClick = { board = true }, label = { Text("Board") })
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
                        JobCard(
                            row = row,
                            container = container,
                            onClick = { onOpenJob(row.job.id) },
                            modifier = Modifier.animateItem(),
                        )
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
    onAdvance: (() -> Unit)? = null,
) {
    val margin = container.jobs.margin(row.job.id)
    TumbilCard(modifier = modifier, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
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
        if (onAdvance != null && StageRules.next(row.job.stage) != null) {
            TextButton(onClick = onAdvance) {
                Text("Move to ${StageRules.next(row.job.stage)!!.label}")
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
                                scope.launch {
                                    try {
                                        container.jobs.advance(row.job.id, StageRules.next(row.job.stage)!!)
                                    } catch (error: IllegalArgumentException) {
                                        snackbar.showSnackbar(error.message ?: "Cannot advance")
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
