package com.tumbil.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tumbil.app.ui.theme.Space
import com.tumbil.core.model.Invoice
import com.tumbil.core.model.InvoiceLine
import com.tumbil.core.model.Money

/** Edits the lines of a draft invoice. */
@Composable
fun InvoiceLinesDialog(
    invoice: Invoice,
    onDismiss: () -> Unit,
    onSave: (List<InvoiceLine>) -> Unit,
) {
    var lines by remember { mutableStateOf(invoice.lines) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Invoice lines") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                lines.forEachIndexed { index, line ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = line.description,
                            onValueChange = { value ->
                                lines = lines.mapIndexed { i, current ->
                                    if (i == index) current.copy(description = value) else current
                                }
                            },
                            label = { Text("Description") },
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = line.unitPriceIncGst.plain(),
                            onValueChange = { value ->
                                Money.parse(value)?.let { money ->
                                    lines = lines.mapIndexed { i, current ->
                                        if (i == index) current.copy(unitPriceIncGst = money) else current
                                    }
                                }
                            },
                            label = { Text("A$") },
                            modifier = Modifier.width(96.dp),
                        )
                        TextButton(onClick = {
                            lines = lines.filterIndexed { i, _ -> i != index }
                        }) { Text("x") }
                    }
                }
                TextButton(onClick = {
                    lines = lines + InvoiceLine("Item", 1, Money.ZERO)
                }) { Text("Add line") }
            }
        },
        confirmButton = {
            TextButton(enabled = lines.isNotEmpty(), onClick = { onSave(lines) }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
