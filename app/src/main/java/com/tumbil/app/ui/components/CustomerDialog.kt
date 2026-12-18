package com.tumbil.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.tumbil.app.ui.theme.Space
import com.tumbil.app.ui.theme.tumbilColors
import com.tumbil.core.model.Customer

/** Edits or deletes one customer, with a second step for deletion. */
@Composable
fun CustomerDialog(
    customer: Customer,
    onDismiss: () -> Unit,
    onSave: (Customer) -> Unit,
    onDelete: (Customer) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(customer.name) }
    var phone by rememberSaveable { mutableStateOf(customer.phone) }
    var email by rememberSaveable { mutableStateOf(customer.email) }
    var wants by rememberSaveable { mutableStateOf(customer.wants.joinToString(", ")) }
    var confirmDelete by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Customer") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true)
                OutlinedTextField(phone, { phone = it }, label = { Text("Phone") }, singleLine = true)
                OutlinedTextField(email, { email = it }, label = { Text("Email") }, singleLine = true)
                OutlinedTextField(wants, { wants = it }, label = { Text("Wants (comma separated)") })
                Text(
                    "${customer.totalSpent.aud()} lifetime \u00b7 NPS ${customer.npsScore ?: "-"} \u00b7 " +
                        "${customer.noShowCount} no-show${if (customer.noShowCount == 1) "" else "s"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (confirmDelete) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Delete permanently?", modifier = Modifier.weight(1f))
                        TextButton(onClick = { onDelete(customer) }) {
                            Text("Delete", color = MaterialTheme.tumbilColors().danger)
                        }
                        TextButton(onClick = { confirmDelete = false }) { Text("Keep") }
                    }
                } else {
                    TextButton(onClick = { confirmDelete = true }) {
                        Text("Delete customer", color = MaterialTheme.tumbilColors().danger)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = {
                onSave(
                    customer.copy(
                        name = name.trim(),
                        phone = phone.trim(),
                        email = email.trim(),
                        wants = wants.split(',').map { it.trim() }.filter { it.isNotEmpty() },
                    ),
                )
            }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
