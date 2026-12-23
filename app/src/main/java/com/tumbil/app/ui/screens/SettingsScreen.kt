package com.tumbil.app.ui.screens

import com.tumbil.app.notify.AutoBackupScheduler
import com.tumbil.app.ui.Routes
import com.tumbil.app.ui.format.TumbilDates

import android.os.Build

import com.tumbil.core.update.UpdateRules

import com.tumbil.app.update.Distribution

import com.tumbil.app.ui.components.BusyButton

import com.tumbil.app.BuildConfig

import com.tumbil.app.ui.components.LedgerBody

import androidx.compose.foundation.layout.PaddingValues


import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.tumbil.app.AppContainer
import com.tumbil.app.agent.AgentSettings
import com.tumbil.app.agent.overlay.OverlayService
import com.tumbil.app.ui.canUseAppLock
import com.tumbil.app.ui.components.TumbilCard
import com.tumbil.app.ui.theme.Space
import com.tumbil.core.model.AutomationKind
import com.tumbil.core.model.SlaPolicy
import com.tumbil.core.rules.MarketplaceRules
import com.tumbil.core.rules.StockCsv
import java.io.File
import kotlinx.coroutines.launch

/** Settings: agent provider, autonomy, Marketplace filters, SLA, permissions and backup. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(container: AppContainer, onOpen: (String) -> Unit = {}) {
    val context = LocalContext.current
    val data by container.repositories.data.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var provider by remember { mutableStateOf(container.agentSettings.provider()) }
    var baseUrl by rememberSaveable { mutableStateOf(container.agentSettings.baseUrl()) }
    var apiKey by rememberSaveable { mutableStateOf(container.agentSettings.apiKey()) }
    var model by rememberSaveable { mutableStateOf(container.agentSettings.model()) }
    var taskModel by rememberSaveable { mutableStateOf(container.agentSettings.taskModel()) }
    var center by rememberSaveable { mutableStateOf(data.centerCity?.let { "${it.name}, ${it.state}" } ?: "") }
    var staffMinutes by rememberSaveable { mutableStateOf(data.slaPolicy.staffResponseMinutes.toString()) }
    var customerMinutes by rememberSaveable { mutableStateOf(data.slaPolicy.customerSilenceMinutes.toString()) }
    var showImport by rememberSaveable { mutableStateOf(false) }
    var showPassphraseExport by rememberSaveable { mutableStateOf(false) }

    val stockCsvImport = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText()
        }.getOrNull()
        if (text == null) {
            scope.launch { snackbar.showSnackbar("Could not read that file") }
            return@rememberLauncherForActivityResult
        }
        val parsed = StockCsv.parse(text)
        var added = 0
        var updated = 0
        parsed.rows.forEach { row ->
            val existing = container.repositories.stock.find(row.id)
            if (existing != null) {
                container.stock.update(
                    existing.copy(
                        name = row.name,
                        category = row.category,
                        purchaseCost = row.purchase,
                        salePrice = row.price,
                        location = row.location,
                        serial = row.serial,
                    ),
                )
                updated += 1
            } else {
                container.stock.add(
                    name = row.name,
                    purchaseCost = row.purchase,
                    category = row.category,
                    salePrice = row.price,
                    location = row.location,
                    serial = row.serial,
                )
                added += 1
            }
        }
        scope.launch {
            snackbar.showSnackbar("Imported $added, updated $updated, skipped ${parsed.skipped}")
        }
    }

    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        scope.launch { snackbar.showSnackbar(if (granted) "Notifications allowed" else "Notifications denied") }
    }

    Box(Modifier.fillMaxSize()) {
        LedgerBody(
            contentPadding = PaddingValues(Space.lg),
            verticalArrangement = Arrangement.spacedBy(Space.md),
        ) {
            SectionLabel("Agent")
            TumbilCard {
                Text("Provider", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                    AgentSettings.Provider.entries.forEach { option ->
                        FilterChip(
                            selected = provider == option,
                            onClick = {
                                provider = option
                                baseUrl = option.defaultBaseUrl
                                model = option.defaultModel
                            },
                            label = { Text(option.label) },
                        )
                    }
                }
                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    label = { Text("Base URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("API key") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = model,
                    onValueChange = { model = it },
                    label = { Text("Model") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                    provider.models.forEach { option ->
                        AssistChip(onClick = { model = option }, label = { Text(option) })
                    }
                }
                OutlinedTextField(
                    value = taskModel,
                    onValueChange = { taskModel = it },
                    label = { Text("Extraction model (optional, cheaper)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(onClick = {
                    container.agentSettings.saveTaskModel(taskModel)
                    container.agentSettings.save(provider, baseUrl.trim(), apiKey.trim(), model.trim())
                    scope.launch { snackbar.showSnackbar("Provider saved") }
                }) { Text("Save provider") }
                Text(
                    "Keys are stored in encrypted preferences and never in the workspace or backups.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            SectionLabel("Autonomy & automations")
            TumbilCard {
                Text(
                    "Autopilot lets a tool run without an approval card. Everything is off by default.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                container.tools.all().filter { it.mutating }.forEach { tool ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(tool.name, modifier = Modifier.weight(1f))
                        Switch(
                            checked = data.autonomy.isAutopilot(tool.name),
                            onCheckedChange = { container.agent.setAutopilot(tool.name, it) },
                        )
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = Space.xs))
                Text(
                    "Tumbil checks these once a day and notifies you. Each rule stays quiet for a day per item.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                AutomationKind.entries.forEach { kind ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(kind.title)
                            Text(
                                kind.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = data.automation.isEnabled(kind),
                            onCheckedChange = {
                                container.repositories.automation.saveSettings(data.automation.with(kind, it))
                            },
                        )
                    }
                    if (kind.defaultThreshold != null && data.automation.isEnabled(kind)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${data.automation.threshold(kind)} ${kind.thresholdUnit}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = {
                                container.repositories.automation.saveSettings(
                                    data.automation.withThreshold(kind, data.automation.threshold(kind) - 1),
                                )
                            }) { Text("\u2212") }
                            TextButton(onClick = {
                                container.repositories.automation.saveSettings(
                                    data.automation.withThreshold(kind, data.automation.threshold(kind) + 1),
                                )
                            }) { Text("+") }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Quiet for ${data.automation.cooldownHours}h per item",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = {
                        container.repositories.automation.saveSettings(
                            data.automation.withCooldown(data.automation.cooldownHours - 1),
                        )
                    }) { Text("\u2212") }
                    TextButton(onClick = {
                        container.repositories.automation.saveSettings(
                            data.automation.withCooldown(data.automation.cooldownHours + 1),
                        )
                    }) { Text("+") }
                }
            }

            SectionLabel("Marketplace")
            TumbilCard {
                OutlinedTextField(
                    value = center,
                    onValueChange = { center = it },
                    label = { Text("Centre city (e.g. Sydney, NSW)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                TextButton(onClick = {
                    val parsed = MarketplaceRules.parseCity(center)
                    if (parsed == null) {
                        scope.launch { snackbar.showSnackbar("Use \"City, ST\"") }
                    } else {
                        container.repositories.settings.saveCenterCity(parsed)
                        scope.launch { snackbar.showSnackbar("Centre saved") }
                    }
                }) { Text("Save centre") }
                ToggleRow("Hide sponsored", data.filterSettings.hideSponsored) {
                    container.repositories.settings.saveFilterSettings(data.filterSettings.copy(hideSponsored = it))
                }
                ToggleRow("Hide ads", data.filterSettings.hideAds) {
                    container.repositories.settings.saveFilterSettings(data.filterSettings.copy(hideAds = it))
                }
                ToggleRow("Hide shipping offers", data.filterSettings.hideShipping) {
                    container.repositories.settings.saveFilterSettings(data.filterSettings.copy(hideShipping = it))
                }
                ToggleRow("Hide unknown cities", data.filterSettings.hideUnknown) {
                    container.repositories.settings.saveFilterSettings(data.filterSettings.copy(hideUnknown = it))
                }
            }

            SectionLabel("Inbox")
            TumbilCard {
                Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    OutlinedTextField(
                        value = staffMinutes,
                        onValueChange = { staffMinutes = it },
                        label = { Text("Staff reply (min)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = customerMinutes,
                        onValueChange = { customerMinutes = it },
                        label = { Text("Nudge buyer (min)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Button(onClick = {
                    container.repositories.settings.saveSlaPolicy(
                        SlaPolicy(
                            staffResponseMinutes = staffMinutes.toIntOrNull() ?: 15,
                            customerSilenceMinutes = customerMinutes.toIntOrNull() ?: 30,
                        ),
                    )
                    scope.launch { snackbar.showSnackbar("SLA saved") }
                }) { Text("Save SLA") }
            }

            SectionLabel("Permissions & security")
            TumbilCard {
                TextButton(onClick = {
                    runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                }) { Text("Accessibility service") }
                TextButton(onClick = {
                    runCatching {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}"),
                            ),
                        )
                    }
                }) { Text("Display over other apps") }
                TextButton(onClick = {
                    // No exemption request: Play restricts that permission. The
                    // list lets the operator pick Tumbil for backups and automations.
                    runCatching {
                        context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                    }.onFailure {
                        runCatching {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.parse("package:${context.packageName}"),
                                ),
                            )
                        }
                    }
                }) { Text("Battery optimisation (for backups and automations)") }
                TextButton(onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        runCatching {
                            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }.onFailure { openNotificationSettings(context) }
                    } else {
                        openNotificationSettings(context)
                    }
                }) { Text("Notifications") }
                if (BuildConfig.DISTRIBUTION != "play") {
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                        Button(onClick = {
                            runCatching {
                                ContextCompat.startForegroundService(
                                    context,
                                    Intent(context, OverlayService::class.java),
                                )
                            }.onFailure { error ->
                                scope.launch { snackbar.showSnackbar(error.message ?: "Could not start the assistant") }
                            }
                        }) { Text("Start assistant") }
                        OutlinedButton(onClick = {
                            context.stopService(Intent(context, OverlayService::class.java))
                        }) { Text("Stop") }
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = Space.xs))
                val blockShots by container.deviceSettings.blockScreenshots.collectAsState()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Block screenshots")
                        Text(
                            "Hides the app in screenshots and the recents thumbnail.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = blockShots,
                        onCheckedChange = { container.deviceSettings.saveBlockScreenshots(it) },
                    )
                }
                val lockEnabled by container.deviceSettings.appLockEnabled.collectAsState()
                val lockAvailable = canUseAppLock(context)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("App lock", modifier = Modifier.weight(1f))
                    Switch(
                        checked = lockEnabled,
                        enabled = lockAvailable,
                        onCheckedChange = { container.deviceSettings.saveAppLockEnabled(it) },
                    )
                }
                Text(
                    if (lockAvailable) {
                        "Asks for fingerprint, face or your device PIN when Tumbil opens."
                    } else {
                        "Set up a fingerprint, face or device PIN first."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            SectionLabel("Backup")
            TumbilCard {
                Text(
                    "The whole workspace is one JSON snapshot. Export it somewhere safe; import replaces everything.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    Button(onClick = {
                        val directory = File(context.cacheDir, "shared").apply { mkdirs() }
                        val file = File(directory, "tumbil-backup.json")
                        file.writeText(container.backup.exportJson())
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/json"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(intent, "Export backup"))
                    }) { Text("Export") }
                    OutlinedButton(onClick = {
                        val directory = File(context.cacheDir, "shared").apply { mkdirs() }
                        val file = File(directory, "tumbil-backup.enc")
                        file.writeText(container.encryptedBackup.encrypt(container.backup.exportJson()))
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(intent, "Export encrypted backup"))
                    }) { Text("Export encrypted") }
                    OutlinedButton(onClick = { showPassphraseExport = true }) { Text("Export with passphrase") }
                    OutlinedButton(onClick = { showImport = true }) { Text("Import") }
                    OutlinedButton(onClick = { stockCsvImport.launch(arrayOf("text/*")) }) { Text("Import CSV") }
                }
                Text(
                    "Keystore encryption restores on this install only. A passphrase export restores on any phone. The plain export is portable but unencrypted.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val autoBackup by container.deviceSettings.autoBackupEnabled.collectAsState()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Daily automatic backup")
                        Text(
                            "Keeps the seven newest in the app's backups folder.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = autoBackup,
                        enabled = container.subscription.isPro(),
                        onCheckedChange = {
                            container.deviceSettings.saveAutoBackupEnabled(it)
                            if (it) AutoBackupScheduler.schedule(context) else AutoBackupScheduler.cancel(context)
                        },
                    )
                }
                TextButton(onClick = {
                    val removed = container.mediaGc.clean(container.repositories.data.value)
                    scope.launch { snackbar.showSnackbar("Removed $removed orphaned file${if (removed == 1) "" else "s"}") }
                }) { Text("Clean media") }
                container.deviceSettings.lastBackupAt()?.let {
                    Text(
                        "Last backup ${TumbilDates.short(it)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            BridgeSection(container)

            SectionLabel("Appearance")
            TumbilCard {
                val live by container.deviceSettings.liveBackgroundEnabled.collectAsState()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Live background")
                        Text(
                            "Animated sky on the Dashboard from Open-Meteo (no key), using your centre city.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = live, onCheckedChange = { container.deviceSettings.saveLiveBackground(it) })
                }
            }

            SectionLabel("Updates")
            TumbilCard {
                var checking by remember { mutableStateOf(false) }
                var updateMessage by remember { mutableStateOf<String?>(null) }
                var updateUrl by remember { mutableStateOf<String?>(null) }
                Text(
                    "Tumbil ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                    style = MaterialTheme.typography.titleMedium,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    BusyButton(text = "Check for updates", busy = checking, onClick = {
                        checking = true
                        updateMessage = null
                        updateUrl = null
                        scope.launch {
                            val result = container.updateChecker.check()
                            checking = false
                            result.onSuccess { release ->
                                val remote = UpdateRules.buildNumber(release.name)
                                if (UpdateRules.isNewer(BuildConfig.VERSION_CODE, remote)) {
                                    updateMessage = "Update available: build $remote (installed ${BuildConfig.VERSION_CODE})"
                                    updateUrl = release.apkUrl ?: Distribution.RELEASE_PAGE
                                } else {
                                    updateMessage = "You are on the latest build (${BuildConfig.VERSION_CODE})."
                                }
                            }.onFailure { updateMessage = it.message }
                        }
                    })
                    TextButton(onClick = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Distribution.RELEASE_PAGE)))
                    }) { Text("Releases") }
                }
                updateMessage?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                updateUrl?.let { url ->
                    TextButton(onClick = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    }) { Text("Download") }
                }
                Text(
                    "Updates come from the GitHub releases, not a store.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (BuildConfig.ENABLE_BILLING) {
                SectionLabel("Subscription")
                TumbilCard {
                    Text("Tumbil Pro", style = MaterialTheme.typography.titleMedium)
                    Text(
                        container.subscription.proDaysLeft()?.let {
                            "Pro for $it more day${if (it == 1L) "" else "s"}"
                        } ?: "Not subscribed",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "Monthly or yearly, managed by Google Play. Your data stays readable and exportable without it.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                        Button(onClick = {
                            val activity = context as? android.app.Activity
                            if (activity == null) {
                                scope.launch { snackbar.showSnackbar("Subscriptions need the app window") }
                            } else {
                                container.subscription.subscribe(activity) { message ->
                                    scope.launch { snackbar.showSnackbar(message) }
                                }
                            }
                        }) { Text("Subscribe") }
                        OutlinedButton(onClick = { container.subscription.manage() }) { Text("Manage") }
                    }
                }
            }

            SectionLabel("About")
            TumbilCard {
                Text("Tumbil", style = MaterialTheme.typography.titleMedium)
                Text(
                    "From browse to sold. AUD, en-AU. No account, no server.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text("Version 1.0.0", style = MaterialTheme.typography.labelSmall)
                Text(
                    container.workspaceStats(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                var crash by remember { mutableStateOf(container.crashLog.last()) }
                if (crash != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                        TextButton(onClick = {
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Tumbil crash")
                                putExtra(Intent.EXTRA_TEXT, crash)
                            }
                            context.startActivity(Intent.createChooser(intent, "Share crash"))
                        }) { Text("Share last crash") }
                        TextButton(onClick = {
                            container.crashLog.clear()
                            crash = null
                        }) { Text("Clear") }
                    }
                }
                TextButton(onClick = { container.deviceSettings.saveOnboardingSeen(false) }) {
                    Text("Replay tutorial")
                }
                TextButton(onClick = { onOpen(Routes.LICENSES) }) { Text("Licences") }
            }
            Spacer(Modifier.padding(bottom = Space.xxl))
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }

    if (showImport) {
        var text by rememberSaveable { mutableStateOf("") }
        var importPassphrase by rememberSaveable { mutableStateOf("") }
        val needsPassphrase = container.passphraseBackup.isPassphraseProtected(text)
        AlertDialog(
            onDismissRequest = { showImport = false },
            title = { Text("Import backup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        label = { Text("Paste backup JSON or encrypted backup") },
                        minLines = 5,
                    )
                    if (needsPassphrase) {
                        OutlinedTextField(
                            value = importPassphrase,
                            onValueChange = { importPassphrase = it },
                            label = { Text("Passphrase") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = text.isNotBlank() && (!needsPassphrase || importPassphrase.isNotEmpty()),
                    onClick = {
                    runCatching {
                        val payload = when {
                            needsPassphrase ->
                                container.passphraseBackup.decrypt(text, importPassphrase.toCharArray())
                            container.encryptedBackup.isEncrypted(text) ->
                                container.encryptedBackup.decrypt(text)
                            else -> text
                        }
                        container.backup.importJson(payload)
                    }.onSuccess {
                        showImport = false
                        scope.launch { snackbar.showSnackbar("Backup restored") }
                    }.onFailure { error ->
                        scope.launch { snackbar.showSnackbar("Could not read backup: ${error.message}") }
                    }
                }) { Text("Restore") }
            },
            dismissButton = { TextButton(onClick = { showImport = false }) { Text("Cancel") } },
        )
    }

    if (showPassphraseExport) {
        var passphrase by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPassphraseExport = false },
            title = { Text("Export with passphrase") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    Text(
                        "Restores on any phone with this passphrase. If you lose it, the backup cannot be opened.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    OutlinedTextField(
                        value = passphrase,
                        onValueChange = { passphrase = it },
                        label = { Text("Passphrase (8+ characters)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                    )
                }
            },
            confirmButton = {
                TextButton(enabled = passphrase.length >= 8, onClick = {
                    val envelope = container.passphraseBackup.encrypt(
                        container.backup.exportJson(),
                        passphrase.toCharArray(),
                    )
                    val directory = File(context.cacheDir, "shared").apply { mkdirs() }
                    val file = File(directory, "tumbil-backup.tb2")
                    file.writeText(envelope)
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(intent, "Export passphrase backup"))
                    showPassphraseExport = false
                }) { Text("Export") }
            },
            dismissButton = {
                TextButton(onClick = { showPassphraseExport = false }) { Text("Cancel") }
            },
        )
    }
}

/** Small uppercase section label. */
@Composable
internal fun SectionLabel(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Label with a switch. */
@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

/** Opens this app's notification settings, whatever the OS version. */
private fun openNotificationSettings(context: android.content.Context) {
    runCatching {
        context.startActivity(
            Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName),
        )
    }
}
