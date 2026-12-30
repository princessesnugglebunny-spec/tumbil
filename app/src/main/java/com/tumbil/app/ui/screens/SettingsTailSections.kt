package com.tumbil.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.tumbil.app.AppContainer
import com.tumbil.app.BuildConfig
import com.tumbil.app.Distribution
import com.tumbil.app.ui.components.BusyButton
import com.tumbil.app.ui.components.TumbilCard
import com.tumbil.app.ui.theme.Space
import com.tumbil.app.ui.Routes
import com.tumbil.core.update.UpdateRules
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Composable
internal fun UpdatesAboutSection(
    container: AppContainer,
    context: android.content.Context,
    scope: CoroutineScope,
    snackbar: SnackbarHostState,
    onOpen: (String) -> Unit,
) {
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
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        updateUrl?.let { url ->
            TextButton(onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }) { Text("Download") }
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
                container.subscription.proDaysLeft()?.let { "Pro for $it more day${if (it == 1L) "" else "s"}" } ?: "Not subscribed",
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
        Text(container.workspaceStats(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
        TextButton(onClick = { container.deviceSettings.saveOnboardingSeen(false) }) { Text("Replay tutorial") }
        TextButton(onClick = { onOpen(Routes.LICENSES) }) { Text("Licences") }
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
internal fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f))
        androidx.compose.material3.Switch(checked = checked, onCheckedChange = onChange)
    }
}

/** Opens this app's notification settings, whatever the OS version. */
internal fun openNotificationSettings(context: android.content.Context) {
    runCatching {
        context.startActivity(
            Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName),
        )
    }
}
