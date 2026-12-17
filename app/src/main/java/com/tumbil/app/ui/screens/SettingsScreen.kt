package com.tumbil.app.ui.screens

import com.tumbil.core.update.UpdateRules

import com.tumbil.app.update.Distribution

import com.tumbil.app.ui.components.BusyButton

import com.tumbil.app.BuildConfig

import com.tumbil.app.ui.components.LedgerBody

import androidx.compose.foundation.layout.PaddingValues

import com.tumbil.app.ui.theme.tumbilColors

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
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.tumbil.app.AppContainer
import com.tumbil.app.agent.AgentSettings
import com.tumbil.app.agent.overlay.OverlayService
import com.tumbil.app.messaging.MessagingListenerService
import com.tumbil.app.ui.canUseAppLock
import com.tumbil.app.ui.components.StatusPill
import com.tumbil.app.ui.components.TumbilCard
import com.tumbil.app.ui.theme.Space
import com.tumbil.core.model.AutomationKind
import com.tumbil.core.model.SlaPolicy
import com.tumbil.core.rules.MarketplaceRules
import java.io.File
import kotlinx.coroutines.launch

/** Settings: agent provider, autonomy, Marketplace filters, SLA, permissions and backup. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(container: AppContainer) {
    val context = LocalContext.current
    val data by container.repositories.data.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var provider by remember { mutableStateOf(container.agentSettings.provider()) }
    var baseUrl by rememberSaveable { mutableStateOf(container.agentSettings.baseUrl()) }
    var apiKey by rememberSaveable { mutableStateOf(container.agentSettings.apiKey()) }
    var model by rememberSaveable { mutableStateOf(container.agentSettings.model()) }
    var center by rememberSaveable { mutableStateOf(data.centerCity?.let { "${it.name}, ${it.state}" } ?: "") }
    var staffMinutes by rememberSaveable { mutableStateOf(data.slaPolicy.staffResponseMinutes.toString()) }
    var customerMinutes by rememberSaveable { mutableStateOf(data.slaPolicy.customerSilenceMinutes.toString()) }
    var showImport by rememberSaveable { mutableStateOf(false) }
    var showPassphraseExport by rememberSaveable { mutableStateOf(false) }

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
                Button(onClick = {
                    container.agentSettings.save(provider, baseUrl.trim(), apiKey.trim(), model.trim())
                    scope.launch { snackbar.showSnackbar("Provider saved") }
                }) { Text("Save provider") }
                Text(
                    "Keys are stored in encrypted preferences and never in the workspace or backups.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            SectionLabel("Agent memory")
            TumbilCard {
                val facts = data.memory
                if (facts.isEmpty()) {
                    Text(
                        "Nothing remembered yet. Facts added here go into every agent question.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                facts.forEach { fact ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(fact.key, style = MaterialTheme.typography.titleMedium)
                            Text(
                                fact.value,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = { container.agent.forget(fact.key) }) { Text("Forget") }
                    }
                }
                androidx.compose.material3.HorizontalDivider(Modifier.padding(vertical = Space.xs))
                Text("Links", style = MaterialTheme.typography.labelMedium)
                val edges = data.memoryEdges
                if (edges.isEmpty()) {
                    Text(
                        "No links yet. Link a thing to what it relates to.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                edges.forEach { edge ->
                    val from = data.memoryNodes.firstOrNull { it.id == edge.fromId }?.label ?: edge.fromId
                    val to = data.memoryNodes.firstOrNull { it.id == edge.toId }?.label ?: edge.toId
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "$from --${edge.relation}--> $to",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        TextButton(onClick = { container.memoryGraph.forget(edge.id) }) { Text("Forget") }
                    }
                }
                var linkFrom by rememberSaveable { mutableStateOf("") }
                var linkRelation by rememberSaveable { mutableStateOf("") }
                var linkTo by rememberSaveable { mutableStateOf("") }
                Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    OutlinedTextField(
                        value = linkFrom,
                        onValueChange = { linkFrom = it },
                        label = { Text("Thing") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = linkRelation,
                        onValueChange = { linkRelation = it },
                        label = { Text("Relation") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = linkTo,
                        onValueChange = { linkTo = it },
                        label = { Text("Linked to") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        enabled = linkFrom.isNotBlank() && linkRelation.isNotBlank() && linkTo.isNotBlank(),
                        onClick = {
                            container.memoryGraph.remember(linkFrom, linkRelation, linkTo)
                            linkFrom = ""
                            linkRelation = ""
                            linkTo = ""
                        },
                    ) { Text("Link") }
                }

                var factKey by rememberSaveable { mutableStateOf("") }
                var factValue by rememberSaveable { mutableStateOf("") }
                Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    OutlinedTextField(
                        value = factKey,
                        onValueChange = { factKey = it },
                        label = { Text("Key") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = factValue,
                        onValueChange = { factValue = it },
                        label = { Text("Value") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Button(
                    enabled = factKey.isNotBlank() && factValue.isNotBlank(),
                    onClick = {
                        container.agent.remember(factKey.trim(), factValue.trim())
                        factKey = ""
                        factValue = ""
                    },
                ) { Text("Remember") }
            }

            SectionLabel("Autonomy")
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

            SectionLabel("Messaging")
            TumbilCard {
                val lifecycleOwner = LocalLifecycleOwner.current
                var access by remember { mutableStateOf(MessagingListenerService.hasAccess(context)) }
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            access = MessagingListenerService.hasAccess(context)
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Notification access", modifier = Modifier.weight(1f))
                    StatusPill(
                        if (access) "Granted" else "Off",
                        if (access) MaterialTheme.tumbilColors().success else MaterialTheme.tumbilColors().warning,
                    )
                }
                Text(
                    "Tumbil reads Messenger, Facebook and WhatsApp notifications to log buyer messages into the inbox. Nothing leaves the phone.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = {
                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                }) { Text("Open notification access") }
                var capture by remember { mutableStateOf(container.agentSettings.captureEnabled()) }
                ToggleRow("Capture messages", capture) {
                    capture = it
                    container.agentSettings.saveCaptureEnabled(it)
                }
            }

            SectionLabel("Permissions")
            TumbilCard {
                TextButton(onClick = {
                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }) { Text("Accessibility service") }
                TextButton(onClick = {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}"),
                        ),
                    )
                }) { Text("Display over other apps") }
                TextButton(onClick = {
                    notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }) { Text("Notifications") }
                Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    Button(onClick = {
                        ContextCompat.startForegroundService(
                            context,
                            Intent(context, OverlayService::class.java),
                        )
                    }) { Text("Start assistant") }
                    OutlinedButton(onClick = {
                        context.stopService(Intent(context, OverlayService::class.java))
                    }) { Text("Stop") }
                }
            }

            SectionLabel("Automations")
            TumbilCard {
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

            SectionLabel("Security")
            TumbilCard {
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
                }
                Text(
                    "Keystore encryption restores on this install only. A passphrase export restores on any phone. The plain export is portable but unencrypted.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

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
                                    updateMessage = "Update available: build $remote"
                                    updateUrl = release.apkUrl ?: Distribution.RELEASE_PAGE
                                } else {
                                    updateMessage = "You are on the latest build."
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

            SectionLabel("About")
            TumbilCard {
                Text("Tumbil", style = MaterialTheme.typography.titleMedium)
                Text(
                    "From browse to sold. AUD, en-AU. No account, no server.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text("Version 1.0.0", style = MaterialTheme.typography.labelSmall)
                TextButton(onClick = { container.deviceSettings.saveOnboardingSeen(false) }) {
                    Text("Replay tutorial")
                }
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
                    try {
                        val payload = when {
                            needsPassphrase ->
                                container.passphraseBackup.decrypt(text, importPassphrase.toCharArray())
                            container.encryptedBackup.isEncrypted(text) ->
                                container.encryptedBackup.decrypt(text)
                            else -> text
                        }
                        container.backup.importJson(payload)
                        showImport = false
                        scope.launch { snackbar.showSnackbar("Backup restored") }
                    } catch (error: Exception) {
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
private fun SectionLabel(text: String) {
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
