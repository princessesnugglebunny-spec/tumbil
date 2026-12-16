package com.tumbil.app.ui.screens

import com.tumbil.app.ui.theme.tumbilColors

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.dp
import com.tumbil.app.AppContainer
import com.tumbil.app.ui.components.EmptyState
import com.tumbil.app.ui.components.FlowTopBar
import com.tumbil.app.ui.components.MoneyText
import com.tumbil.app.ui.components.StatusPill
import com.tumbil.app.ui.components.TicketCard
import com.tumbil.app.ui.components.TumbilCard
import com.tumbil.app.ui.theme.BrandColors
import com.tumbil.app.ui.theme.Space
import com.tumbil.core.model.ApplianceCategory
import com.tumbil.core.model.DealStage

/** Buyer pipeline as a grouped list with quick stage filters. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DealsScreen(container: AppContainer, onOpenDeal: (String) -> Unit) {
    val data by container.repositories.data.collectAsState()
    var filter by rememberSaveable { mutableStateOf<DealStage?>(null) }
    var showAdd by rememberSaveable { mutableStateOf(false) }
    val deals = data.deals
        .filter { filter == null || it.stage == filter }
        .sortedByDescending { it.createdAt }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            FlowTopBar(
                title = "Deals",
                subtitle = "${data.deals.count { it.stage != DealStage.SOLD && it.stage != DealStage.LOST }} open",
            )
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(Space.lg, 0.dp, Space.lg, Space.bottomInset),
                verticalArrangement = Arrangement.spacedBy(Space.md),
            ) {
                item {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                        FilterChip(selected = filter == null, onClick = { filter = null }, label = { Text("All") })
                        DealStage.entries.take(4).forEach { stage ->
                            FilterChip(
                                selected = filter == stage,
                                onClick = { filter = if (filter == stage) null else stage },
                                label = { Text(stage.label) },
                            )
                        }
                    }
                }
                if (deals.isEmpty()) {
                    item {
                        EmptyState(
                            title = "No deals yet",
                            body = "Capture a buyer, link the stock they want, and track the deposit through to warranty.",
                            actionLabel = "Add deal",
                            onAction = { showAdd = true },
                        )
                    }
                }
                items(deals, key = { it.id }) { deal ->
                    val stock = deal.stockItemId?.let { id -> data.stock.firstOrNull { it.id == id } }
                    TicketCard(onClick = { onOpenDeal(deal.id) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(deal.buyerName, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    listOfNotNull(
                                        deal.wantedCategory.label,
                                        deal.wantedModel,
                                        stock?.name,
                                    ).joinToString(" \u00b7 "),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            StatusPill(deal.stage.label, stageColour(deal.stage))
                        }
                        Spacer(Modifier.height(Space.sm))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val deposit = deal.deposit
                            if (deposit != null) {
                                StatusPill("Deposit ${deposit.aud()}", MaterialTheme.tumbilColors().success)
                            } else {
                                StatusPill("No deposit", MaterialTheme.tumbilColors().muted)
                            }
                            Spacer(Modifier.weight(1f))
                            deal.saleAmount?.let { MoneyText(it) }
                        }
                    }
                }
            }
        }
        FloatingActionButton(
            onClick = { showAdd = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(Space.lg),
        ) { Icon(Icons.Outlined.Add, contentDescription = "Add deal") }
    }

    if (showAdd) {
        AddDealDialog(
            onDismiss = { showAdd = false },
            onAdd = { buyer, category, model ->
                container.deals.create(buyerName = buyer, category = category, model = model)
                showAdd = false
            },
        )
    }
}

/** Colour per deal stage. */
@Composable
internal fun stageColour(stage: DealStage) = when (stage) {
    DealStage.ENQUIRY -> MaterialTheme.tumbilColors().info
    DealStage.NEGOTIATING -> MaterialTheme.tumbilColors().warning
    DealStage.DEPOSIT, DealStage.RESERVED -> MaterialTheme.tumbilColors().success
    DealStage.SOLD -> MaterialTheme.tumbilColors().muted
    DealStage.LOST -> MaterialTheme.tumbilColors().danger
}

/** Dialog for a new buyer deal. */
@Composable
private fun AddDealDialog(
    onDismiss: () -> Unit,
    onAdd: (buyer: String, category: ApplianceCategory, model: String?) -> Unit,
) {
    var buyer by rememberSaveable { mutableStateOf("") }
    var model by rememberSaveable { mutableStateOf("") }
    var category by remember { mutableStateOf(ApplianceCategory.FRIDGE) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New deal") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                OutlinedTextField(
                    value = buyer,
                    onValueChange = { buyer = it },
                    label = { Text("Buyer name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = model,
                    onValueChange = { model = it },
                    label = { Text("Wanted model (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Category")
                Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                    ApplianceCategory.entries.take(4).forEach { option ->
                        FilterChip(
                            selected = category == option,
                            onClick = { category = option },
                            label = { Text(option.label) },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                    ApplianceCategory.entries.drop(4).forEach { option ->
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
            TextButton(enabled = buyer.isNotBlank(), onClick = { onAdd(buyer.trim(), category, model.ifBlank { null }) }) {
                Text("Create")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
