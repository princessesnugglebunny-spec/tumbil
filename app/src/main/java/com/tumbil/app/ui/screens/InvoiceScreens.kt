package com.tumbil.app.ui.screens

import com.tumbil.app.ui.components.LedgerBody

import com.tumbil.app.ui.theme.tumbilColors

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import com.tumbil.app.AppContainer
import com.tumbil.app.pdf.InvoicePdf
import com.tumbil.app.ui.components.EmptyState
import com.tumbil.app.ui.components.InvoiceLinesDialog
import com.tumbil.app.ui.components.MoneyText
import com.tumbil.app.ui.components.PerforatedDivider
import com.tumbil.app.ui.components.Stamp
import com.tumbil.app.ui.components.StatusPill
import com.tumbil.app.ui.components.TicketCard
import com.tumbil.app.ui.components.TumbilCard
import com.tumbil.app.ui.theme.Space
import java.io.File
import com.tumbil.core.model.InvoiceStatus
import com.tumbil.core.rules.MoneyRules

/** Invoice list with the BAS position. */
@Composable
fun InvoicesScreen(container: AppContainer, onOpenInvoice: (String) -> Unit) {
    val data by container.repositories.data.collectAsState()
    val context = LocalContext.current
    val bas = MoneyRules.basSummary(data.invoices)
    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = androidx.compose.foundation.layout.PaddingValues(Space.lg),
            verticalArrangement = Arrangement.spacedBy(Space.md),
        ) {
            item {
                TumbilCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("BAS position", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.weight(1f))
                        Stamp("BAS", rotate = 4f)
                    }
                    Text(
                        "${bas.invoiceCount} issued invoice${if (bas.invoiceCount == 1) "" else "s"}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(Modifier.fillMaxWidth()) {
                        MoneyText(bas.totalIncGst, style = MaterialTheme.typography.headlineMedium)
                        Spacer(Modifier.weight(1f))
                        StatusPill("GST ${bas.gstOnSales.aud()}", MaterialTheme.tumbilColors().info)
                    }
                    Text(
                        "Sales ex GST ${bas.salesExGst.aud()}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(onClick = {
                        val rows = buildList {
                            add("Invoice,Buyer,Issued,Total inc GST,GST,Ex GST")
                            data.invoices
                                .filter { it.status == InvoiceStatus.ISSUED || it.status == InvoiceStatus.PAID }
                                .forEach { invoice ->
                                    val split = MoneyRules.gstSplit(invoice.totalIncGst())
                                    add(
                                        listOf(
                                            invoice.number,
                                            invoice.buyerName.replace(',', ' '),
                                            invoice.issuedAt?.toString()?.take(10).orEmpty(),
                                            invoice.totalIncGst().plain(),
                                            split.gst.plain(),
                                            split.exGst.plain(),
                                        ).joinToString(","),
                                    )
                                }
                            add("TOTAL,,,${bas.totalIncGst.plain()},${bas.gstOnSales.plain()},${bas.salesExGst.plain()}")
                        }
                        val directory = File(context.cacheDir, "shared").apply { mkdirs() }
                        val file = File(directory, "bas-summary.csv")
                        file.writeText(rows.joinToString("\n"))
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/csv"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(intent, "Export BAS"))
                    }) { Text("Export CSV") }
                }
            }
            if (data.invoices.isEmpty()) {
                item {
                    EmptyState(
                        title = "No invoices",
                        body = "Complete a sale, then open the deal to draft and issue a GST invoice.",
                    )
                }
            }
            items(data.invoices.sortedByDescending { it.issuedAt }, key = { it.id }) { invoice ->
                TicketCard(onClick = { onOpenInvoice(invoice.id) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(invoice.number, style = MaterialTheme.typography.titleMedium)
                            Text(
                                invoice.buyerName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            MoneyText(invoice.totalIncGst())
                            StatusPill(
                                invoice.status.label,
                                if (invoice.status == InvoiceStatus.PAID) MaterialTheme.tumbilColors().success else MaterialTheme.tumbilColors().warning,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Invoice detail with issue/paid actions and PDF share. */
@Composable
fun InvoiceDetailScreen(
    container: AppContainer,
    invoiceId: String,
    onDeleted: () -> Unit = {},
) {
    val data by container.repositories.data.collectAsState()
    val invoice = data.invoices.firstOrNull { it.id == invoiceId }
    if (invoice == null) {
        EmptyState("Invoice not found", "It may have been removed.")
        return
    }
    val context = LocalContext.current
    val barTitle = container.agentBarTitle
    LaunchedEffect(invoice.id) { barTitle.set(invoice.number, invoice.status.label) }
    DisposableEffect(invoice.id) {
        onDispose { barTitle.clearIf(invoice.number) }
    }
    val stockName = data.stock.firstOrNull { it.id == invoice.stockId }?.name ?: "Stock item"
    var abn by rememberSaveable { mutableStateOf(invoice.abn) }
    var showDelete by rememberSaveable { mutableStateOf(false) }
    var showLines by rememberSaveable { mutableStateOf(false) }
    val split = MoneyRules.gstSplit(invoice.totalIncGst())

    LedgerBody(
        contentPadding = androidx.compose.foundation.layout.PaddingValues(Space.lg),
        verticalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        TicketCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(invoice.buyerName, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.weight(1f))
                Stamp(
                    invoice.status.label,
                    rotate = 3f,
                    colour = if (invoice.status == InvoiceStatus.PAID) MaterialTheme.tumbilColors().success else MaterialTheme.tumbilColors().warning,
                )
            }
            Text(stockName, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            PerforatedDivider(Modifier.padding(vertical = Space.sm))
            invoice.lines.forEach { line ->
                Row {
                    Text(
                        "${line.quantity} \u00d7 ${line.description}",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    MoneyText(line.totalIncGst())
                }
            }
            PerforatedDivider(Modifier.padding(vertical = Space.sm))
            Row {
                Text("Subtotal ex GST", modifier = Modifier.weight(1f))
                MoneyText(split.exGst)
            }
            Row {
                Text("GST 10%", modifier = Modifier.weight(1f))
                MoneyText(split.gst)
            }
            Row {
                Text("Total inc GST", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                MoneyText(invoice.totalIncGst(), style = MaterialTheme.typography.titleLarge)
            }
        }
        OutlinedTextField(
            value = abn,
            onValueChange = { abn = it },
            label = { Text("ABN") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
            if (invoice.status == InvoiceStatus.DRAFT) {
                Button(onClick = { container.invoices.issue(invoice.id, abn) }) { Text("Issue") }
            }
            if (invoice.status == InvoiceStatus.ISSUED) {
                Button(onClick = { container.invoices.markPaid(invoice.id) }) { Text("Mark paid") }
            }
            TextButton(onClick = {
                val file = InvoicePdf(context).write(invoice, stockName)
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(intent, "Share invoice"))
            }) { Text("Share PDF") }
        }
        if (invoice.status == InvoiceStatus.DRAFT) {
            Text(
                "Drafts are excluded from BAS until issued.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                TextButton(onClick = { showLines = true }) { Text("Edit lines") }
                TextButton(onClick = { showDelete = true }) { Text("Delete draft") }
            }
            if (showLines) {
                InvoiceLinesDialog(
                    invoice = invoice,
                    onDismiss = { showLines = false },
                    onSave = { lines ->
                        container.invoices.replaceLines(invoice.id, lines)
                        showLines = false
                    },
                )
            }
            if (showDelete) {
                AlertDialog(
                    onDismissRequest = { showDelete = false },
                    title = { Text("Delete this draft?") },
                    text = { Text("The draft invoice is removed. Issued invoices are not affected.") },
                    confirmButton = {
                        TextButton(onClick = {
                            showDelete = false
                            container.invoices.deleteDraft(invoice.id)
                            onDeleted()
                        }) { Text("Delete") }
                    },
                    dismissButton = {
                        TextButton(onClick = { showDelete = false }) { Text("Cancel") }
                    },
                )
            }
        }
    }
}
