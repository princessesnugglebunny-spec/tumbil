package com.tumbil.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import com.tumbil.app.AppContainer
import com.tumbil.app.ui.components.SectionTitle
import com.tumbil.app.ui.components.TumbilCard
import com.tumbil.app.ui.theme.Space
import com.tumbil.core.model.Job
import com.tumbil.core.model.Money
import com.tumbil.core.rules.MoneyRules
import com.tumbil.core.rules.PartRules
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Parts tab: procurement status, catalogue adds and manual parts. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JobPartsTab(
    job: Job,
    container: AppContainer,
    scope: CoroutineScope,
    snackbar: SnackbarHostState,
) {
    val data by container.repositories.data.collectAsState()
    var showAdd by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(Space.lg),
        verticalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Parts", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { showAdd = true }) { Text("Add part") }
            }
        }
        if (job.parts.isEmpty()) {
            item {
                Text(
                    "No parts yet. Add from the catalogue below or enter one manually.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(job.parts, key = { it.id }) { part ->
            TumbilCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(part.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${part.status.label} \u00b7 ${(part.actualCost ?: part.estimatedCost).aud()}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    val next = PartRules.next(part.status)
                    if (next != null) {
                        TextButton(
                            onClick = {
                                try {
                                    container.jobs.setPartStatus(job.id, part.id, next)
                                } catch (error: IllegalArgumentException) {
                                    scope.launch { snackbar.showSnackbar(error.message ?: "Cannot advance") }
                                }
                            },
                        ) { Text(next.label) }
                    }
                }
            }
        }
        item {
            Spacer(Modifier.height(Space.sm))
            SectionTitle("Catalogue")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                data.catalogParts.filter { it.stockQty > 0 }.forEach { part ->
                    AssistChip(
                        onClick = {
                            try {
                                container.jobs.addPartFromCatalog(job.id, part.id)
                            } catch (error: IllegalArgumentException) {
                                scope.launch { snackbar.showSnackbar(error.message ?: "Cannot add") }
                            }
                        },
                        label = { Text("${part.name} (${part.stockQty})") },
                    )
                }
                if (data.catalogParts.none { it.stockQty > 0 }) {
                    Text(
                        "Catalogue is empty \u2014 add parts in More \u2192 Parts.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    if (showAdd) {
        AddPartDialog(
            onDismiss = { showAdd = false },
            onAdd = { name, cost ->
                container.jobs.addPart(job.id, name, cost)
                showAdd = false
            },
        )
    }
}

/** Small dialog for a manually sourced part. */
@Composable
private fun AddPartDialog(onDismiss: () -> Unit, onAdd: (String, Money) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var cost by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add part") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = cost,
                    onValueChange = { cost = it },
                    label = { Text("Cost (A$)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = { onAdd(name.trim(), Money.parse(cost) ?: Money.ZERO) }) {
                Text("Add")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Labour tab: logged minutes and quick logging. */
@Composable
fun JobLabourTab(job: Job, container: AppContainer) {
    Column(
        modifier = Modifier.fillMaxSize().padding(Space.lg),
        verticalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        TumbilCard {
            Text("Labour logged", style = MaterialTheme.typography.labelSmall)
            Text("${job.laborMinutes} min", style = MaterialTheme.typography.displaySmall)
            Text(
                "Counts as ${MoneyRules.laborCost(job.laborMinutes).aud()} against margin",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
            listOf(15, 30, 60).forEach { minutes ->
                Button(
                    onClick = { container.jobs.logLabour(job.id, minutes) },
                    modifier = Modifier.weight(1f),
                ) { Text("+${minutes}m") }
            }
        }
        TumbilCard {
            Text("Rate", style = MaterialTheme.typography.titleMedium)
            Text(
                "A\$25.00 per hour is counted against margin. Change the default in the core MoneyRules when your rate changes.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
