package com.tumbil.app.ui.screens

import android.content.Intent
import android.graphics.BitmapFactory
import androidx.core.content.FileProvider
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import com.tumbil.app.media.WarrantyCardRenderer
import com.tumbil.core.rules.WarrantyCardRules

import com.tumbil.app.ui.format.TumbilDates
import com.tumbil.app.ui.components.LedgerBody

import androidx.compose.foundation.layout.PaddingValues

import com.tumbil.app.ui.theme.tumbilColors

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import com.tumbil.app.AppContainer
import com.tumbil.app.ui.components.EmptyState
import com.tumbil.app.ui.components.MoneyText
import com.tumbil.app.ui.components.StatusPill
import com.tumbil.app.ui.components.DeliveryScheduleDialog
import com.tumbil.app.ui.components.Stamp
import com.tumbil.app.ui.components.runAction
import com.tumbil.app.ui.components.TicketCard
import com.tumbil.app.ui.components.TumbilCard
import com.tumbil.app.ui.theme.Space
import com.tumbil.core.model.DeliveryMethod
import com.tumbil.core.model.DeliveryStatus
import com.tumbil.core.model.ApplianceCategory
import com.tumbil.core.model.DealStage
import com.tumbil.core.model.Money
import kotlinx.coroutines.launch

/** Deal detail: stock link, deposit, handover, sale, warranty, profit and follow-ups. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DealDetailScreen(
    container: AppContainer,
    dealId: String,
    onOpenJob: (String) -> Unit,
    onDeleted: () -> Unit = {},
) {
    val data by container.repositories.data.collectAsState()
    val deal = data.deals.firstOrNull { it.id == dealId }
    if (deal == null) {
        EmptyState("Deal not found", "It may have been removed.")
        return
    }
    val barTitle = container.agentBarTitle
    LaunchedEffect(deal.id) { barTitle.set(deal.buyerName, deal.stage.label) }
    DisposableEffect(deal.id) {
        onDispose { barTitle.clearIf(deal.buyerName) }
    }
    val context = LocalContext.current
    val stock = deal.stockItemId?.let { id -> data.stock.firstOrNull { it.id == id } }
    val job = stock?.let { item -> data.jobs.firstOrNull { it.stockItemId == item.id } }
    val deliveries = data.deliveries.filter { it.dealId == deal.id }
    val warranty = data.warranties.firstOrNull { it.dealId == deal.id }
    val profit = container.deals.profit(deal.id)
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showDeposit by rememberSaveable { mutableStateOf(false) }
    var showSale by rememberSaveable { mutableStateOf(false) }
    var showLost by rememberSaveable { mutableStateOf(false) }
    var showDeleteDeal by rememberSaveable { mutableStateOf(false) }
    var showTradeIn by rememberSaveable { mutableStateOf(false) }
    var showClaim by rememberSaveable { mutableStateOf(false) }
    var showDelivery by rememberSaveable { mutableStateOf(false) }
    var proofFor by remember { mutableStateOf<String?>(null) }
    val proofPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        val deliveryId = proofFor
        proofFor = null
        if (uri == null || deliveryId == null) return@rememberLauncherForActivityResult
        val bitmap = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
        if (bitmap != null) {
            val file = container.photoStore.saveImage(bitmap, "proof")
            container.deals.attachProof(deliveryId, file.absolutePath)
        }
    }

    Box(Modifier.fillMaxSize()) {
        LedgerBody(
            contentPadding = PaddingValues(Space.lg),
            verticalArrangement = Arrangement.spacedBy(Space.md),
        ) {
            TumbilCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusPill(deal.stage.label, stageColour(deal.stage))
                    Spacer(Modifier.weight(1f))
                    if (deal.stage != DealStage.SOLD && deal.stage != DealStage.LOST) {
                        Button(onClick = { showSale = true }) { Text("Complete sale") }
                        TextButton(onClick = { showLost = true }) { Text("Lost") }
                        TextButton(onClick = { showDeleteDeal = true }) { Text("Delete") }
                    }
                }
                deal.lostReason?.let {
                    Text(
                        "Lost: $it",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (warranty != null) {
                    Text(
                        "Warranty until ${TumbilDates.date(warranty.warrantyUntil)} \u00b7 ${warranty.status.label}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(onClick = {
                        val item = stock ?: return@TextButton
                        val card = WarrantyCardRules.build(item, deal, warranty, job)
                        val file = WarrantyCardRenderer(context).render(
                            card,
                            "tumbil:${item.serial.ifBlank { item.id }}",
                        )
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "image/png"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(intent, "Share handover record"))
                    }) { Text("Share handover record") }
                    TextButton(onClick = { showClaim = true }) { Text("Record claim") }
                }
            }

            TumbilCard {
                Text("Stock", style = MaterialTheme.typography.titleMedium)
                if (stock != null) {
                    Text(stock.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${stock.category.label} \u00b7 ${stock.status.label}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (job != null) {
                        TextButton(onClick = { onOpenJob(job.id) }) { Text("Open refurb job") }
                    }
                } else {
                    Text(
                        "Not linked yet. Pick the item this buyer wants.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    data.stock
                        .filter { it.status == com.tumbil.core.model.StockStatus.IN_STOCK || it.status == com.tumbil.core.model.StockStatus.LISTED }
                        .take(6)
                        .forEach { item ->
                            AssistChip(
                                onClick = { container.deals.linkStock(deal.id, item.id) },
                                label = { Text(item.name.take(22)) },
                            )
                        }
                }
            }

            TicketCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Stamp("deposit", rotate = -3f)
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { showDeposit = true }) { Text("Record") }
                }
                val deposit = deal.deposit
                if (deposit != null) {
                    MoneyText(deposit, style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "${deal.depositMethod ?: "cash"} \u00b7 ${deal.depositAt?.let(TumbilDates::short) ?: ""}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(
                        "No deposit taken.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            TumbilCard {
                Text("Handover", style = MaterialTheme.typography.titleMedium)
                deliveries.forEach { delivery ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "${delivery.method.label} \u00b7 ${delivery.status.label}",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                delivery.scheduledAt?.let(TumbilDates::short) ?: "Not scheduled",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (delivery.stairs || delivery.removeOldUnit) {
                                Text(
                                    listOfNotNull(
                                        "stairs".takeIf { delivery.stairs },
                                        "remove old unit".takeIf { delivery.removeOldUnit },
                                    ).joinToString(" \u00b7 "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        TextButton(onClick = {
                            proofFor = delivery.id
                            proofPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        }) { Text(if (delivery.proofPath != null) "Proof" else "Add proof") }
                        val next = nextDelivery(delivery.status)
                        if (next != null) {
                            TextButton(onClick = {
                                if (next == DeliveryStatus.DELIVERED) {
                                    container.handover.completeDelivery(delivery.id)
                                } else {
                                    container.deals.updateDelivery(delivery.id, next)
                                }
                            }) { Text(next.label) }
                        }
                    }
                }
                TextButton(onClick = { showDelivery = true }) { Text("Schedule handover") }
                TextButton(onClick = { showTradeIn = true }) { Text("Trade-in received") }
                deal.tradeInStockId?.let { id ->
                    data.stock.firstOrNull { it.id == id }?.let { item ->
                        Text(
                            "Trade-in: ${item.name}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            TicketCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Money", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.weight(1f))
                    Stamp("ledger", rotate = 3f)
                }
                ProfitRow("Sale", profit.saleAmount)
                ProfitRow("Purchase", profit.purchaseCost)
                ProfitRow("Parts", profit.partsCost)
                ProfitRow("Labour", profit.laborCost)
                ProfitRow("Delivery", profit.deliveryCost)
                HorizontalDivider(Modifier.padding(vertical = Space.xs))
                ProfitRow(
                    "Profit",
                    profit.profit,
                    colour = if (profit.profit.cents >= 0) MaterialTheme.tumbilColors().success else MaterialTheme.tumbilColors().danger,
                )
            }

            TumbilCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Follow-ups", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    TextButton(onClick = {
                        container.deals.addFollowUp(
                            "Follow up with ${deal.buyerName}",
                            container.clock.now().let { kotlinx.datetime.Instant.fromEpochMilliseconds(it.toEpochMilliseconds() + 3 * 86_400_000L) },
                            deal.id,
                        )
                    }) { Text("+3 days") }
                }
                data.followUps.filter { it.dealId == deal.id }.forEach { task ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            task.title,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            enabled = !task.done,
                            onClick = { container.deals.completeFollowUp(task.id) },
                        ) { Text(if (task.done) "Done" else "Complete") }
                    }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }

    if (showDeposit) {
        DepositDialog(
            onDismiss = { showDeposit = false },
            onRecord = { amount, method ->
                container.deals.recordDeposit(deal.id, amount, method)
                showDeposit = false
            },
        )
    }
    if (showDeleteDeal) {
        AlertDialog(
            onDismissRequest = { showDeleteDeal = false },
            title = { Text("Delete this deal?") },
            text = { Text("The deal and its deliveries are removed. Sold deals cannot be deleted.") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteDeal = false
                    runCatching { container.deals.delete(deal.id) }
                        .onSuccess { onDeleted() }
                        .onFailure { scope.launch { snackbar.showSnackbar(it.message ?: "Could not delete") } }
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDeal = false }) { Text("Cancel") }
            },
        )
    }

    if (showDelivery) {
        DeliveryScheduleDialog(
            centreCity = data.centerCity,
            onDismiss = { showDelivery = false },
            onSchedule = { method, address, scheduledAt, cost, stairsFlag, removeOld ->
                scope.runAction(snackbar) {
                    container.deals.scheduleDelivery(
                        deal.id,
                        method,
                        address,
                        scheduledAt,
                        cost,
                        stairsFlag,
                        removeOld,
                    )
                }
                showDelivery = false
            },
        )
    }

    if (showLost) {
        var reason by rememberSaveable { mutableStateOf("") }
        var noShow by rememberSaveable { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showLost = false },
            title = { Text("Mark deal lost") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Reason") },
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Buyer no-showed", modifier = Modifier.weight(1f))
                        Switch(checked = noShow, onCheckedChange = { noShow = it })
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = reason.isNotBlank(), onClick = {
                    if (noShow) container.handover.markNoShow(deal.id, reason) else container.deals.lose(deal.id, reason)
                    showLost = false
                }) { Text("Mark lost") }
            },
            dismissButton = {
                TextButton(onClick = { showLost = false }) { Text("Cancel") }
            },
        )
    }
    if (showSale) {
        SaleDialog(
            suggested = stock?.salePrice ?: deal.saleAmount,
            onDismiss = { showSale = false },
            onSell = { amount ->
                runCatching { container.saleChain.close(deal.id, amount) }
                    .onSuccess { closed ->
                        closed.deal.stockItemId?.let { stockId ->
                            container.repositories.data.value.stock
                                .firstOrNull { it.id == stockId }
                                ?.let { sold ->
                                    container.memoryGraph.remember(closed.deal.buyerName, "bought", sold.name)
                                }
                        }
                        showSale = false
                        scope.launch {
                            snackbar.showSnackbar(
                                "Sold: invoice ${closed.invoice.number} and a check-in follow-up",
                            )
                        }
                    }
                    .onFailure { error ->
                        scope.launch { snackbar.showSnackbar(error.message ?: "Cannot sell yet") }
                    }
            },
        )
    }

    if (showTradeIn) {
        var name by rememberSaveable { mutableStateOf("") }
        var category by remember { mutableStateOf(ApplianceCategory.WASHER) }
        AlertDialog(
            onDismissRequest = { showTradeIn = false },
            title = { Text("Trade-in received") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Item name") },
                        singleLine = true,
                    )
                    ApplianceCategory.entries.chunked(4).forEach { group ->
                        Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                            group.forEach { option ->
                                FilterChip(
                                    selected = category == option,
                                    onClick = { category = option },
                                    label = { Text(option.label) },
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    container.handover.captureTradeIn(deal.id, name.trim(), category)
                    container.memoryGraph.remember(deal.buyerName, "traded in", name.trim())
                    showTradeIn = false
                }) { Text("Take in") }
            },
            dismissButton = {
                TextButton(onClick = { showTradeIn = false }) { Text("Cancel") }
            },
        )
    }

    if (showClaim && warranty != null) {
        var issue by rememberSaveable { mutableStateOf("") }
        var resolution by rememberSaveable { mutableStateOf("") }
        var cost by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showClaim = false },
            title = { Text("Warranty claim") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    OutlinedTextField(issue, { issue = it }, label = { Text("Issue") })
                    OutlinedTextField(resolution, { resolution = it }, label = { Text("Resolution") })
                    OutlinedTextField(cost, { cost = it }, label = { Text("Cost (A$)") })
                }
            },
            confirmButton = {
                TextButton(enabled = issue.isNotBlank(), onClick = {
                    container.handover.recordClaim(
                        warranty.id,
                        issue,
                        resolution,
                        Money.parse(cost) ?: Money.ZERO,
                    )
                    showClaim = false
                }) { Text("Record") }
            },
            dismissButton = {
                TextButton(onClick = { showClaim = false }) { Text("Cancel") }
            },
        )
    }
}

/** Next delivery status, or null at the end. */
private fun nextDelivery(status: DeliveryStatus): DeliveryStatus? = when (status) {
    DeliveryStatus.SCHEDULED -> DeliveryStatus.OUT
    DeliveryStatus.OUT -> DeliveryStatus.DELIVERED
    DeliveryStatus.DELIVERED, DeliveryStatus.FAILED -> null
}

/** Label and money row. */
@Composable
private fun ProfitRow(label: String, amount: Money, colour: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color.Unspecified) {
    Row(Modifier.fillMaxWidth()) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.weight(1f))
        MoneyText(amount, color = colour)
    }
}

/** Deposit entry dialog. */
@Composable
private fun DepositDialog(onDismiss: () -> Unit, onRecord: (Money, String) -> Unit) {
    var amount by rememberSaveable { mutableStateOf("") }
    var method by rememberSaveable { mutableStateOf("cash") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record deposit") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("Amount (A$)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    listOf("cash", "bank", "stripe").forEach { option ->
                        FilterChip(selected = method == option, onClick = { method = option }, label = { Text(option) })
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = Money.parse(amount)?.cents?.let { it > 0 } == true,
                onClick = { onRecord(Money.parse(amount) ?: Money.ZERO, method) },
            ) { Text("Record") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Sale completion dialog. */
@Composable
private fun SaleDialog(suggested: Money?, onDismiss: () -> Unit, onSell: (Money) -> Unit) {
    var amount by rememberSaveable { mutableStateOf(suggested?.aud()?.removePrefix("A$") ?: "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Complete sale") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                Text(
                    "The linked stock is marked sold and a warranty is created.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("Sale amount (A$)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSell(Money.parse(amount) ?: Money.ZERO) }) { Text("Sell") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
