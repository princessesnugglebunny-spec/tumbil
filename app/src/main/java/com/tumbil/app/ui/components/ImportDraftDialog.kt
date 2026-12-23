package com.tumbil.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.tumbil.app.ui.theme.Space
import com.tumbil.core.model.ApplianceCategory
import com.tumbil.core.model.Money
import com.tumbil.core.rules.ImportDraft

/**
 * Reviews an imported listing before it becomes stock.
 *
 * Fields come from the deterministic extraction and, when a model is
 * configured, from the agent's read of the page; everything stays editable.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ImportDraftDialog(
    draft: ImportDraft,
    onDismiss: () -> Unit,
    onSave: (ImportDraft) -> Unit,
) {
    var title by rememberSaveable(draft.title) { mutableStateOf(draft.title) }
    var price by rememberSaveable(draft.price) { mutableStateOf(draft.price?.plain().orEmpty()) }
    var location by rememberSaveable(draft.location) { mutableStateOf(draft.location) }
    var model by rememberSaveable(draft.model) { mutableStateOf(draft.model) }
    var condition by rememberSaveable(draft.condition) { mutableStateOf(draft.condition) }
    var category by remember(draft.category) { mutableStateOf(draft.category) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Import listing") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Space.sm),
            ) {
                Text(
                    "Review before it becomes stock.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = price,
                    onValueChange = { price = it },
                    label = { Text("Asking price (A$)") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("Location") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = model,
                    onValueChange = { model = it },
                    label = { Text("Model") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = condition,
                    onValueChange = { condition = it },
                    label = { Text("Condition") },
                    singleLine = true,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                    ApplianceCategory.entries.forEach { option ->
                        FilterChip(
                            selected = category == option,
                            onClick = { category = option },
                            label = { Text(option.label) },
                            modifier = Modifier.testTag("category-${option.name}"),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = title.isNotBlank(), onClick = {
                onSave(
                    draft.copy(
                        title = title.trim(),
                        price = Money.parse(price),
                        category = category,
                        location = location.trim(),
                        model = model.trim(),
                        condition = condition.trim(),
                    ),
                )
            }) { Text("Save stock") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
        modifier = Modifier,
    )
}
