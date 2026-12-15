package com.tumbil.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.unit.dp
import com.tumbil.app.AppContainer
import com.tumbil.app.ui.theme.Space

/** One entry in the command palette. */
private data class CommandItem(
    val title: String,
    val subtitle: String,
    val route: String? = null,
    val run: (() -> Unit)? = null,
)

/**
 * One field that finds a record or runs an action.
 *
 * The agent entry routes free text to the Copilot, so the palette doubles as
 * the agent's front door.
 */
@Composable
fun CommandPalette(
    container: AppContainer,
    onDismiss: () -> Unit,
    onNavigate: (String) -> Unit,
    onCopilot: (String?) -> Unit,
) {
    val data by container.repositories.data.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }

    val items = buildList {
        add(CommandItem("Add stock", "Open the stock list", Routes.JOBS))
        add(CommandItem("Browse Marketplace", "Import or scan a listing", Routes.MARKETPLACE))
        add(CommandItem("Sniper", "Saved searches and matches", Routes.SNIPER))
        add(CommandItem("Inbox", "Buyer conversations", Routes.INBOX))
        add(CommandItem("Invoices", "GST and BAS", Routes.INVOICES))
        add(CommandItem("Parts", "Catalogue", Routes.PARTS))
        add(CommandItem("Stocktake", "Count the shelf", Routes.STOCKTAKE))
        add(CommandItem("Settings", "Agent, backup, permissions", Routes.SETTINGS))
        add(
            CommandItem(
                "Ask Copilot",
                "Route the question to the agent",
                run = { onCopilot(query.ifBlank { null }) },
            ),
        )
        data.stock.forEach { item ->
            val job = data.jobs.firstOrNull { it.stockItemId == item.id }
            if (job != null) {
                add(CommandItem(item.name, "Stock \u00b7 ${item.status.label}", Routes.job(job.id)))
            }
        }
        data.deals.forEach {
            add(CommandItem(it.buyerName, "Deal \u00b7 ${it.stage.label}", Routes.deal(it.id)))
        }
        data.invoices.forEach {
            add(CommandItem(it.number, "Invoice \u00b7 ${it.buyerName}", Routes.invoice(it.id)))
        }
        data.conversations.forEach {
            add(CommandItem(it.customerName, "Inbox \u00b7 ${it.status.label}", Routes.conversation(it.id)))
        }
    }
    val filtered = items
        .filter { query.isBlank() || it.title.contains(query, true) || it.subtitle.contains(query, true) }
        .take(14)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Command") },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Find or do\u2026") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(Space.sm))
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(filtered) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onDismiss()
                                    val run = item.run
                                    if (run != null) run() else item.route?.let(onNavigate)
                                }
                                .padding(vertical = Space.sm),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(item.title, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    item.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                "\u21b5",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}
