package com.tumbil.app.ui.onboarding

import com.tumbil.app.ui.theme.tumbilColors

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.tumbil.app.AppContainer
import com.tumbil.app.ui.components.ProgressRing
import com.tumbil.app.ui.components.Stamp
import com.tumbil.app.ui.theme.BrandColors
import com.tumbil.app.ui.theme.Space
import com.tumbil.core.model.XpEventType

/** One guided page. */
private data class Step(
    val stamp: String,
    val title: String,
    val body: String,
    val icon: ImageVector,
    val bullets: List<String> = emptyList(),
    val permissions: Boolean = false,
)

/** Six-page first-run tour. */
private val steps = listOf(
    Step(
        stamp = "01 \u00b7 welcome",
        title = "Marketplace in.\nSold out.",
        body = "Tumbil keeps the market, the workshop and the books in one app. Browse Marketplace, bring the find in as stock, and take it from refurb to sale.",
        icon = Icons.Outlined.Storefront,
        bullets = listOf("Built for whiteware resellers", "AUD, GST and warranties included"),
    ),
    Step(
        stamp = "02 \u00b7 the loop",
        title = "One loop, start to finish.",
        body = "Every screen is a step in the same loop, and the app always shows you the next one.",
        icon = Icons.Outlined.Build,
        bullets = listOf(
            "Browse \u2192 import the listing",
            "Refurbish \u2192 checklist, parts, labour",
            "Photo QA \u2192 list it",
            "Sell \u2192 deposit, handover, warranty, invoice",
        ),
    ),
    Step(
        stamp = "03 \u00b7 just the market",
        title = "The feed stays out.",
        body = "The browser only shows Marketplace, search, photos and your listing chats. The feed, reels and groups bounce straight back home.",
        icon = Icons.Outlined.Lock,
    ),
    Step(
        stamp = "04 \u00b7 copilot",
        title = "A copilot, not a boss.",
        body = "The Spark suggests the next action and can use your data. Anything that changes it becomes a proposal you approve first.",
        icon = Icons.Outlined.AutoAwesome,
        bullets = listOf("Approvals on by default", "Autopilot is opt-in per tool", "It can answer from your stock, deals and the page you are on"),
    ),
    Step(
        stamp = "05 \u00b7 hands (optional)",
        title = "Give it hands, if you want.",
        body = "Accessibility lets the assistant tap and type for you, one confirmed step at a time. The floating button needs overlay permission.",
        icon = Icons.Outlined.TouchApp,
        permissions = true,
    ),
    Step(
        stamp = "06 \u00b7 yours",
        title = "Yours, on your phone.",
        body = "No account and no server. The workspace lives on this phone, and backups are yours to export. Let's get the first item on the bench.",
        icon = Icons.Outlined.Lock,
    ),
)

/**
 * First-run guided tour.
 *
 * Marks itself seen, awards XP on completion, and can be replayed from
 * Settings. Skipping marks it seen without XP.
 */
@Composable
fun OnboardingScreen(container: AppContainer) {
    var index by rememberSaveable { mutableStateOf(0) }
    val context = LocalContext.current
    val step = steps[index]
    val last = index == steps.lastIndex

    fun finish(completed: Boolean) {
        if (completed) container.gamify.record(XpEventType.ONBOARDING_COMPLETED, "First run")
        container.deviceSettings.saveOnboardingSeen(true)
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(Space.xl),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ProgressRing(
                progress = (index + 1).toFloat() / steps.size,
                size = 52.dp,
                label = "${index + 1}/${steps.size}",
            )
            Spacer(Modifier.weight(1f))
            Stamp("first run", rotate = 4f)
        }

        Column(verticalArrangement = Arrangement.spacedBy(Space.md)) {
            Icon(
                step.icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(44.dp),
            )
            Text(
                step.stamp.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(step.title, style = MaterialTheme.typography.displaySmall)
            Text(
                step.body,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            step.bullets.forEach { bullet ->
                Text("\u2013 $bullet", style = MaterialTheme.typography.bodyMedium)
            }
            if (step.permissions) {
                Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    TextButton(onClick = {
                        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    }) { Text("Accessibility") }
                    TextButton(onClick = {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}"),
                            ),
                        )
                    }) { Text("Overlay") }
                }
            }
            if (last) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Stamp("rookie", colour = MaterialTheme.tumbilColors().success)
                    Spacer(Modifier.padding(horizontal = Space.sm))
                    Text(
                        "+${XpEventType.ONBOARDING_COMPLETED.xp} XP",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.tumbilColors().success,
                    )
                }
            }
        }

        Column {
            Button(
                onClick = {
                    if (last) finish(true) else index += 1
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (last) "Start on the bench" else "Next") }
            TextButton(
                onClick = { finish(false) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Skip for now") }
            Spacer(Modifier.height(Space.sm))
            Text(
                "Replay this any time from Settings.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
