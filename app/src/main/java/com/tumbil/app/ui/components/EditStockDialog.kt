package com.tumbil.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.tumbil.app.ui.theme.Space
import com.tumbil.core.model.ApplianceCategory
import com.tumbil.core.model.Money
import com.tumbil.core.model.StockItem

/**
 * Edits the stock item's own fields.
 *
 * The refurb job and its checklist are untouched.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditStockDialog(
    item: StockItem,
    onDismiss: () -> Unit,
    onSave: (StockItem) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(item.name) }
    var serial by rememberSaveable { mutableStateOf(item.serial) }
    var price by rememberSaveable { mutableStateOf(item.salePrice?.plain().orEmpty()) }
    var location by rememberSaveable { mutableStateOf(item.location) }
    var condition by rememberSaveable { mutableStateOf(item.condition) }
    var category by remember { mutableStateOf(item.category) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit stock") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true)
                OutlinedTextField(serial, { serial = it }, label = { Text("Serial") }, singleLine = true)
                OutlinedTextField(price, { price = it }, label = { Text("Asking price (A$)") }, singleLine = true)
                OutlinedTextField(location, { location = it }, label = { Text("Location") }, singleLine = true)
                OutlinedTextField(condition, { condition = it }, label = { Text("Condition") }, singleLine = true)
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
            TextButton(enabled = name.isNotBlank(), onClick = {
                onSave(
                    item.copy(
                        name = name.trim(),
                        serial = serial.trim(),
                        salePrice = Money.parse(price),
                        location = location.trim(),
                        condition = condition.trim(),
                        category = category,
                    ),
                )
            }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
