package com.tumbil.app.ui.screens

import com.tumbil.app.ui.theme.tumbilColors

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.provider.OpenableColumns
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.platform.LocalContext
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.core.content.FileProvider
import com.tumbil.app.media.QrCode
import com.tumbil.app.media.QrDecoder
import java.io.File
import com.tumbil.app.AppContainer
import com.tumbil.app.ui.components.EmptyState
import com.tumbil.app.ui.components.CustomerDialog
import com.tumbil.app.ui.components.KnowledgeImportDialog
import com.tumbil.app.ui.components.MoneyText
import com.tumbil.app.ui.components.Stamp
import com.tumbil.app.ui.components.TicketCard
import com.tumbil.app.ui.components.StatusPill
import com.tumbil.app.ui.components.TumbilCard
import com.tumbil.app.ui.theme.Space
import com.tumbil.core.rules.KnowledgeRules
import com.tumbil.core.model.Customer

/** Parts catalogue with low-stock flags and one-tap restock. */
@Composable
fun PartsScreen(container: AppContainer) {
    val data by container.repositories.data.collectAsState()
    var showAdd by rememberSaveable { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize()) {
        if (data.catalogParts.isEmpty()) {
            EmptyState(
                title = "No parts yet",
                body = "Add the parts you keep on the shelf so jobs can pull them with one tap.",
                actionLabel = "Add part",
                onAction = { showAdd = true },
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(Space.lg),
                verticalArrangement = Arrangement.spacedBy(Space.sm),
            ) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${data.catalogParts.count { it.isLowStock() }} low \u00b7 ${data.catalogParts.size} parts",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = { showAdd = true }) { Text("Add part") }
                    }
                }
                items(data.catalogParts.sortedBy { it.name }, key = { it.id }) { part ->
                    TicketCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(part.name, style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
                                    if (part.isLowStock()) {
                                        Spacer(Modifier.padding(horizontal = Space.xs))
                                        Stamp("low", colour = MaterialTheme.tumbilColors().warning, rotate = -3f)
                                    }
                                }
                                Text(
                                    listOfNotNull(
                                        part.supplier.ifBlank { null },
                                        part.cost.aud(),
                                        part.partNumber.ifBlank { null },
                                    ).joinToString(" \u00b7 ").ifEmpty { "No supplier" },
                                    style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                                    color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (part.isLowStock()) {
                                    Text(
                                        "Order ${(4 - part.stockQty).coerceAtLeast(1)} \u00b7 ${part.leadDays} day lead",
                                        style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                                        color = androidx.compose.material3.MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    "${part.stockQty}",
                                    style = androidx.compose.material3.MaterialTheme.typography.headlineMedium,
                                    color = if (part.isLowStock()) MaterialTheme.tumbilColors().warning else androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    "in stock",
                                    style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                                    color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(onClick = { container.catalog.restock(part.id, 1) }) { Text("+1") }
                            TextButton(onClick = { pendingDelete = part.id }) { Text("Remove") }
                        }
                    }
                }
            }
        }
    }
    val partToDelete = pendingDelete
    if (partToDelete != null) {
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Remove this part?") },
            text = { Text("It is removed from the catalogue. Jobs that used it keep their records.") },
            confirmButton = {
                TextButton(onClick = {
                    pendingDelete = null
                    container.repositories.catalog.deletePart(partToDelete)
                }) { Text("Remove") }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Cancel") } },
        )
    }

    if (showAdd) {
        var name by rememberSaveable { mutableStateOf("") }
        var cost by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Add catalogue part") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true)
                    OutlinedTextField(cost, { cost = it }, label = { Text("Cost (A$)") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    container.catalog.add(name.trim(), cost = com.tumbil.core.model.Money.parse(cost) ?: com.tumbil.core.model.Money.ZERO)
                    showAdd = false
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } },
        )
    }
}

/** Physical stocktake over the stock list. */
@Composable
fun StocktakeScreen(container: AppContainer) {
    val data by container.repositories.data.collectAsState()
    val context = LocalContext.current
    val summary = container.stocktake.summary()
    var message by remember { mutableStateOf<String?>(null) }
    var pendingScan by remember { mutableStateOf<File?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val file = pendingScan
        pendingScan = null
        if (!success || file == null) return@rememberLauncherForActivityResult
        val bitmap = BitmapFactory.decodeFile(file.absolutePath)
        val payload = bitmap?.let(QrDecoder::decode)
        val code = payload?.removePrefix("tumbil:")
        val item = container.repositories.data.value.stock
            .firstOrNull { it.id == code || it.serial == code }
        if (item == null) {
            message = if (payload == null) "No QR code found" else "Unknown label: ${payload.take(30)}"
        } else {
            container.stocktake.count(item.id)
            message = "Counted ${item.name}"
        }
        file.delete()
    }
    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(Space.lg),
            verticalArrangement = Arrangement.spacedBy(Space.sm),
        ) {
            item {
                TicketCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${summary.counted} counted \u00b7 ${summary.uncounted} to go",
                            style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Stamp("pass", rotate = 3f)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MoneyText(summary.totalValue, style = androidx.compose.material3.MaterialTheme.typography.headlineMedium)
                        Spacer(Modifier.weight(1f))
                        if (summary.missing > 0) {
                            StatusPill("${summary.missing} missing", MaterialTheme.tumbilColors().danger)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = {
                            val directory = File(context.cacheDir, "shared").apply { mkdirs() }
                            val file = File(directory, "scan-${System.currentTimeMillis()}.jpg")
                            pendingScan = file
                            val uri = FileProvider.getUriForFile(
                                context,
                                "${context.packageName}.files",
                                file,
                            )
                            camera.launch(uri)
                        }) { Text("Scan label") }
                        message?.let {
                            Text(
                                it,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            if (data.stock.isEmpty()) {
                item {
                    EmptyState(title = "Nothing to count", body = "Add stock and it appears here for counting.")
                }
            }
            items(data.stock, key = { it.id }) { item ->
                TumbilCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(item.name, style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
                            Text(
                                "${item.location.ifBlank { "no bay" }} \u00b7 ${if (item.lastCountedAt != null) "counted" else "not counted"}",
                                style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                                color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (item.lastCountedAt != null) {
                            Stamp("counted", colour = MaterialTheme.tumbilColors().success, rotate = -3f)
                            Spacer(Modifier.padding(horizontal = Space.xs))
                        }
                        TextButton(onClick = {
                            val directory = File(context.cacheDir, "shared").apply { mkdirs() }
                            val file = File(directory, "label-${item.id}.png")
                            QrCode.bitmap("tumbil:${item.id}", 512).let { bitmap ->
                                file.outputStream().use {
                                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                                }
                            }
                            val uri = FileProvider.getUriForFile(
                                context,
                                "${context.packageName}.files",
                                file,
                            )
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "image/png"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(intent, "Share label"))
                        }) { Text("Label") }
                        TextButton(onClick = { container.stocktake.count(item.id) }) { Text("Count") }
                    }
                }
            }
        }
    }
}

/** Customer list with lifetime spend and wants. */
@Composable
fun CustomersScreen(container: AppContainer) {
    val data by container.repositories.data.collectAsState()
    val segments = remember(data) { container.customerService.segments() }
    var activeSegment by rememberSaveable { mutableStateOf<String?>(null) }
    var npsFor by remember { mutableStateOf<Customer?>(null) }
    var editing by remember { mutableStateOf<Customer?>(null) }
    val segment = segments.firstOrNull { it.id == activeSegment }
    val customers = if (segment == null) data.customers else data.customers.filter { it.id in segment.customerIds }

    Column(Modifier.fillMaxSize()) {
        if (data.customers.isEmpty()) {
            EmptyState(
                title = "No customers yet",
                body = "Capture a lead from a conversation or open a deal and the buyer lands here.",
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = Space.lg),
                horizontalArrangement = Arrangement.spacedBy(Space.sm),
            ) {
                FilterChip(
                    selected = activeSegment == null,
                    onClick = { activeSegment = null },
                    label = { Text("All") },
                )
                segments.forEach { item ->
                    FilterChip(
                        selected = activeSegment == item.id,
                        onClick = { activeSegment = if (activeSegment == item.id) null else item.id },
                        label = { Text("${item.name} (${item.customerIds.size})") },
                    )
                }
            }
            LazyColumn(
                contentPadding = PaddingValues(Space.lg),
                verticalArrangement = Arrangement.spacedBy(Space.sm),
            ) {
                items(customers, key = { it.id }) { customer ->
                    TumbilCard(onClick = { editing = customer }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(customer.name, style = MaterialTheme.typography.titleMedium)
                                    Spacer(Modifier.padding(horizontal = Space.xs))
                                    Stamp(customer.status, rotate = 0f)
                                }
                                Text(
                                    listOfNotNull(
                                        customer.channel,
                                        customer.wants.takeIf { it.isNotEmpty() }?.joinToString(", "),
                                    ).joinToString(" \u00b7 "),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                MoneyText(customer.totalSpent)
                                customer.npsScore?.let {
                                    Text(
                                        "NPS $it",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.tumbilColors().info,
                                    )
                                }
                            }
                        }
                        TextButton(onClick = { npsFor = customer }) { Text("Record NPS") }
                    }
                }
            }
        }
    }

    val customerToEdit = editing
    if (customerToEdit != null) {
        CustomerDialog(
            customer = customerToEdit,
            onDismiss = { editing = null },
            onSave = { updated ->
                container.customerService.update(updated)
                editing = null
            },
            onDelete = { customer ->
                container.customerService.delete(customer.id)
                editing = null
            },
        )
    }

    val target = npsFor
    if (target != null) {
        AlertDialog(
            onDismissRequest = { npsFor = null },
            title = { Text("NPS for ${target.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    Text(
                        "How likely are they to recommend Tumbil?",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    (0..10).chunked(6).forEach { group ->
                        Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                            group.forEach { score ->
                                FilterChip(
                                    selected = target.npsScore == score,
                                    onClick = {
                                        container.customerService.recordNps(target.id, score)
                                        npsFor = null
                                    },
                                    label = { Text("$score") },
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { npsFor = null }) { Text("Close") }
            },
        )
    }
}

/** Knowledge base with search and capture. */
@Composable
fun KnowledgeScreen(container: AppContainer) {
    val data by container.repositories.data.collectAsState()
    val context = LocalContext.current
    var query by rememberSaveable { mutableStateOf("") }
    var showAdd by rememberSaveable { mutableStateOf(false) }
    var deleteDoc by remember { mutableStateOf<String?>(null) }
    var importName by remember { mutableStateOf("") }
    var importText by remember { mutableStateOf<String?>(null) }
    var uploadError by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val resolver = context.contentResolver
        val displayName = resolver.query(uri, null, null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
        } ?: "imported-note.txt"
        if (!KnowledgeRules.isSupported(resolver.getType(uri), displayName)) {
            uploadError = "Only text and markdown files are supported"
            return@rememberLauncherForActivityResult
        }
        val bytes = runCatching { resolver.openInputStream(uri)?.readBytes() }.getOrNull()
        if (bytes == null || !KnowledgeRules.fits(bytes.size.toLong())) {
            uploadError = "That file is too large (max 2 MB)"
            return@rememberLauncherForActivityResult
        }
        val decoded = bytes.toString(Charsets.UTF_8)
        if (decoded.isBlank()) {
            uploadError = "That file is empty"
            return@rememberLauncherForActivityResult
        }
        uploadError = null
        importName = KnowledgeRules.titleFromFileName(displayName)
        importText = decoded
    }
    val hits = if (query.isBlank()) emptyList() else container.knowledge.search(query)
    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Space.lg),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search manuals and notes") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { picker.launch(arrayOf("text/*")) }) { Text("Upload") }
            TextButton(onClick = { showAdd = true }) { Text("Add") }
        }
        uploadError?.let {
            Text(
                it,
                modifier = Modifier.padding(horizontal = Space.lg),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        LazyColumn(
            contentPadding = PaddingValues(Space.lg),
            verticalArrangement = Arrangement.spacedBy(Space.sm),
        ) {
            if (query.isNotBlank()) {
                item {
                    Text(
                        "${hits.size} match${if (hits.size == 1) "" else "es"}",
                        style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                    )
                }
                items(hits, key = { it.chunkId }) { hit ->
                    TumbilCard {
                        Text(hit.documentTitle, style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
                        Text(
                            hit.text,
                            style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                            color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else if (data.knowledge.isEmpty()) {
                item {
                    EmptyState(
                        title = "No notes yet",
                        body = "Add a manual or note and it becomes searchable for the agent.",
                        actionLabel = "Add knowledge",
                        onAction = { showAdd = true },
                    )
                }
            } else {
                items(data.knowledge, key = { it.id }) { document ->
                    TumbilCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                document.title,
                                style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f),
                            )
                            Stamp(document.kind, rotate = 2f)
                        }
                        Text(
                            "${document.category.label} \u00b7 ${document.chunks.size} chunks",
                            style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                            color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(onClick = { deleteDoc = document.id }) { Text("Delete") }
                    }
                }
            }
            item { AgentMemorySection(container) }
        }
    }
    val pendingImport = importText
    if (pendingImport != null) {
        KnowledgeImportDialog(
            defaultTitle = importName,
            text = pendingImport,
            documents = data.knowledge,
            onDismiss = { importText = null },
            onSave = { title, category, keepBoth ->
                container.knowledge.importDocument(
                    title = title,
                    text = pendingImport,
                    kind = "file",
                    category = category,
                    forceNew = keepBoth,
                )
                importText = null
            },
        )
    }

    val docToDelete = deleteDoc
    if (docToDelete != null) {
        AlertDialog(
            onDismissRequest = { deleteDoc = null },
            title = { Text("Delete this knowledge?") },
            text = { Text("It stops being searchable by the agent. This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    deleteDoc = null
                    container.knowledge.delete(docToDelete)
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteDoc = null }) { Text("Cancel") } },
        )
    }
    if (showAdd) {
        var title by rememberSaveable { mutableStateOf("") }
        var text by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Add knowledge") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true)
                    OutlinedTextField(text, { text = it }, label = { Text("Text") }, minLines = 4)
                }
            },
            confirmButton = {
                TextButton(enabled = title.isNotBlank() && text.isNotBlank(), onClick = {
                    container.knowledge.addDocument(title.trim(), text.trim())
                    showAdd = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } },
        )
    }
}
