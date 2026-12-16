package com.tumbil.app.ui.screens

import com.tumbil.app.ui.theme.tumbilColors

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.tumbil.app.AppContainer
import com.tumbil.app.ui.components.TumbilCard
import com.tumbil.app.ui.theme.BrandColors
import com.tumbil.app.ui.theme.Space
import com.tumbil.core.model.ChecklistStatus
import com.tumbil.core.model.Job

/** Checklist tab: every line can move between pending, pass, fix and skip. */
@Composable
fun JobChecklistTab(job: Job, container: AppContainer) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(Space.lg),
        verticalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        item {
            Text(
                "${job.passedChecks()} of ${job.checklist.size} passed \u00b7 ${job.fixes().size} to fix",
                style = MaterialTheme.typography.titleMedium,
            )
        }
        items(job.checklist, key = { it.id }) { entry ->
            TumbilCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(entry.label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    var open by remember { mutableStateOf(false) }
                    Box {
                        Surface(
                            onClick = { open = true },
                            shape = CircleShape,
                            color = statusColor(entry.status).copy(alpha = 0.12f),
                        ) {
                            Text(
                                entry.status.label,
                                modifier = Modifier.padding(horizontal = Space.sm, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColor(entry.status),
                            )
                        }
                        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                            ChecklistStatus.entries.forEach { status ->
                                DropdownMenuItem(
                                    text = { Text(status.label) },
                                    onClick = {
                                        open = false
                                        container.jobs.setChecklistStatus(job.id, entry.id, status)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
        item {
            Spacer(Modifier.padding(top = Space.sm))
            Text(
                "Research lines are added by the agent when it finds a matching manual or note.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Colour for a checklist status. */
@Composable
private fun statusColor(status: ChecklistStatus): Color = when (status) {
    ChecklistStatus.PENDING -> MaterialTheme.tumbilColors().muted
    ChecklistStatus.PASS -> MaterialTheme.tumbilColors().success
    ChecklistStatus.FIX -> MaterialTheme.tumbilColors().warning
    ChecklistStatus.SKIP -> MaterialTheme.tumbilColors().info
}
