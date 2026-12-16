package com.tumbil.app.ui.screens

import com.tumbil.app.ui.theme.tumbilColors

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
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
import androidx.compose.foundation.layout.PaddingValues
import com.tumbil.app.ui.components.LedgerScaffold
import com.tumbil.app.ui.components.ProgressRing
import com.tumbil.app.ui.components.Stamp
import com.tumbil.app.ui.components.StatusPill
import com.tumbil.app.ui.components.TumbilCard
import com.tumbil.app.ui.theme.BrandColors
import com.tumbil.app.ui.theme.Space
import com.tumbil.core.model.LevelInfo
import com.tumbil.core.rules.GamifyRules
import com.tumbil.core.rules.WeeklyRecap
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/** Progress: level, streak, weekly recap, quests and badges. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GamifyScreen(container: AppContainer, onBack: () -> Unit) {
    val data by container.repositories.data.collectAsState()
    val state = container.gamify.state()
    val level = container.gamify.level()
    val zone = remember { TimeZone.currentSystemDefault() }
    val today = Clock.System.now().toLocalDateTime(zone).date
    val recap = remember(data) { GamifyRules.recap(data.xpEvents, today, zone) }
    var seenLevel by rememberSaveable { mutableStateOf(level.level) }

    LedgerScaffold(
        title = "Progress",
        subtitle = "Small wins, visible",
        onBack = onBack,
        contentPadding = PaddingValues(Space.lg),
        verticalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        if (level.level > seenLevel) {
            LevelUpCard(level) { seenLevel = level.level }
        }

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

        RecapCard(recap)

        TumbilCard {
            Text("Quests", style = MaterialTheme.typography.titleMedium)
            state.quests.forEach { quest ->
                Text(quest.title, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(Space.xs))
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
                    "No badges yet. The first find earns one.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    state.badges.forEach { badge -> StatusPill(badge.name, MaterialTheme.tumbilColors().accent) }
                }
            }
        }
    }
}

/** One-shot celebration when the level increased. */
@Composable
private fun LevelUpCard(level: LevelInfo, onDismiss: () -> Unit) {
    TumbilCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Stamp("level up", colour = MaterialTheme.tumbilColors().success)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onDismiss) { Text("Nice") }
        }
        Text("Level ${level.level}: ${level.title}", style = MaterialTheme.typography.headlineMedium)
        Text(
            level.nextLevelXp?.let { "Next level at $it XP." } ?: "Top level reached.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Seven-day XP bars. */
@Composable
private fun RecapCard(recap: WeeklyRecap) {
    val tallest = (recap.byDay.maxOfOrNull { it.xp } ?: 0).coerceAtLeast(1)
    TumbilCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("This week", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.weight(1f))
            Text(
                "${recap.totalXp} XP",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().height(64.dp).padding(top = Space.sm),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            recap.byDay.forEach { day ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height((8 + 40 * day.xp / tallest).dp)
                            .background(
                                if (day.xp > 0) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                                } else {
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                                },
                                RoundedCornerShape(3.dp),
                            ),
                    )
                    Text(day.day.dayOfWeek.name.take(1), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        Text(
            "${recap.activeDays} active day${if (recap.activeDays == 1) "" else "s"} \u00b7 top: ${recap.topAction?.label ?: "nothing yet"}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
