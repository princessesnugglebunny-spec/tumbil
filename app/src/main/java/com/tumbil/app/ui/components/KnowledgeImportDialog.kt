package com.tumbil.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.tumbil.app.ui.theme.Space
import com.tumbil.core.model.ApplianceCategory
import com.tumbil.core.model.KnowledgeDocument
import com.tumbil.core.rules.KnowledgeRules

/**
 * Confirms a knowledge import.
 *
 * Shows whether the text will replace an existing document (at least half
 * similar) or be added, and lets the operator keep both.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KnowledgeImportDialog(
    defaultTitle: String,
    text: String,
    documents: List<KnowledgeDocument>,
    onDismiss: () -> Unit,
    onSave: (title: String, category: ApplianceCategory, keepBoth: Boolean) -> Unit,
) {
    var title by rememberSaveable(defaultTitle) { mutableStateOf(defaultTitle) }
    var category by remember { mutableStateOf(ApplianceCategory.GENERIC) }
    var keepBoth by rememberSaveable { mutableStateOf(false) }
    val match = remember(text, documents) { KnowledgeRules.bestMatch(text, documents) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Save to knowledge") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    when {
                        match == null -> "New document (${text.length} characters)."
                        keepBoth ->
                            "Adding beside \"${match.document.title}\" (${(match.score * 100).toInt()}% similar)."
                        else ->
                            "Replaces \"${match.document.title}\" (${(match.score * 100).toInt()}% similar)."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (match != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Keep both", modifier = Modifier.weight(1f))
                        Switch(checked = keepBoth, onCheckedChange = { keepBoth = it })
                    }
                }
                Text("Category", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                    ApplianceCategory.entries.forEach { option ->
                        FilterChip(
                            selected = category == option,
                            onClick = { category = option },
                            label = { Text(option.label) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = title.isNotBlank(), onClick = {
                onSave(title.trim(), category, keepBoth)
            }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
