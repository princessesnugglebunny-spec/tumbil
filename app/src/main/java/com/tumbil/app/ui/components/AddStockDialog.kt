package com.tumbil.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.tumbil.core.model.ApplianceCategory
import com.tumbil.core.model.Money
import com.tumbil.core.rules.MarketplaceRules

/** Dialog that collects the minimum needed to take a stock item in. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddStockDialog(
    onDismiss: () -> Unit,
    onAdd: (name: String, cost: Money, category: ApplianceCategory, salePrice: Money?, serial: String) -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    val shared = remember {
        clipboard.getText()?.text?.let { text -> MarketplaceRules.listingFromSharedText(text) }
    }
    var name by rememberSaveable { mutableStateOf(shared?.title.orEmpty()) }
    var cost by rememberSaveable { mutableStateOf("") }
    var sale by rememberSaveable { mutableStateOf(shared?.price?.plain().orEmpty()) }
    var serial by rememberSaveable { mutableStateOf("") }
    var category by remember {
        mutableStateOf(
            shared?.title?.let { MarketplaceRules.categoryFromTitle(it) } ?: ApplianceCategory.FRIDGE,
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add stock") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    label = { Text("Purchase cost (A$)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = sale,
                    onValueChange = { sale = it },
                    label = { Text("Asking price (optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = serial,
                    onValueChange = { serial = it },
                    label = { Text("Serial (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Category")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
            TextButton(
                enabled = name.isNotBlank(),
                onClick = {
                    onAdd(name.trim(), Money.parse(cost) ?: Money.ZERO, category, Money.parse(sale), serial.trim())
                },
            ) { Text("Add") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
