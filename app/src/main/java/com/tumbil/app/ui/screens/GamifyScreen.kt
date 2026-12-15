package com.tumbil.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tumbil.app.AppContainer
import com.tumbil.app.ui.components.FlowTopBar
import com.tumbil.app.ui.components.ProgressRing
import com.tumbil.app.ui.components.StatusPill
import com.tumbil.app.ui.components.TumbilCard
import com.tumbil.app.ui.theme.BrandColors
import com.tumbil.app.ui.theme.Space

/** Progress: level, streak, quests and badges. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GamifyScreen(container: AppContainer, onBack: () -> Unit) {
    val state = container.gamify.state()
    val level = container.gamify.level()
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Space.lg),
        verticalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        FlowTopBar("Progress", subtitle = "Small wins, visible", onBack = onBack)
        TumbilCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ProgressRing(level.progress.toFloat(), size = 72.dp, stroke = 7.dp, label = "L${level.level}")
                Spacer(Modifier.padding(horizontal = Space.sm))
                Column(Modifier.weight(1f)) {
                    Text(level.title, style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "${state.xp} XP \u00b7 ${state.streakDays}-day streak",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = state.enabled, onCheckedChange = { container.gamify.toggle(it) })
            }
        }
        TumbilCard {
            Text("Quests", style = MaterialTheme.typography.titleMedium)
            state.quests.forEach { quest ->
                Text(quest.title, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { (quest.progress.toFloat() / quest.target).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    "${quest.progress}/${quest.target} \u00b7 ${quest.xp} XP \u00b7 ${quest.period.name.lowercase()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(Space.sm))
            }
        }
        TumbilCard {
            Text("Badges", style = MaterialTheme.typography.titleMedium)
            if (state.badges.isEmpty()) {
                Text(
                    "No badges yet. The first sale earns one.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    state.badges.forEach { badge ->
                        StatusPill(badge.name, BrandColors.Oxide)
                    }
                }
            }
        }
    }
}
