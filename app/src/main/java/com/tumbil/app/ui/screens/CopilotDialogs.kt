package com.tumbil.app.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.tumbil.app.AppContainer

@Composable
internal fun SavePromptDialog(
    initial: String,
    container: AppContainer,
    onDismiss: () -> Unit,
) {
    var title by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Save prompt") },
        text = {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Title") },
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(
                enabled = title.isNotBlank(),
                onClick = {
                    container.promptLibrary.save(title, initial)
                    onDismiss()
                },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
internal fun ManagePromptsDialog(
    snippets: List<com.tumbil.core.model.PromptSnippet>,
    container: AppContainer,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Prompts") },
        text = {
            Column {
                snippets.forEach { snippet ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            snippet.title,
                            modifier = Modifier.weight(1f),
                            style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                        )
                        TextButton(onClick = { container.promptLibrary.delete(snippet.id) }) { Text("Delete") }
                    }
                }
                if (snippets.isEmpty()) Text("No saved prompts.")
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}
