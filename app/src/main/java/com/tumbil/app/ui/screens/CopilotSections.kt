package com.tumbil.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.tumbil.app.ui.components.Stamp
import com.tumbil.app.ui.components.StatusPill
import com.tumbil.app.ui.components.TicketCard
import com.tumbil.app.ui.theme.Space
import com.tumbil.app.ui.theme.tumbilColors
import com.tumbil.core.agent.ProposalPreview
import com.tumbil.core.model.ActionProposal
import com.tumbil.core.model.ProposalStatus
import com.tumbil.core.model.PromptSnippet

@Composable
internal fun PlanCard(plan: List<PlanStep>) {
    TicketCard {
        Text("Plan", style = MaterialTheme.typography.titleMedium)
        plan.forEach { step ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    when {
                        step.failed -> "\u00d7"
                        step.done -> "\u2713"
                        else -> "\u2022"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = when {
                        step.failed -> MaterialTheme.tumbilColors().danger
                        step.done -> MaterialTheme.tumbilColors().success
                        else -> MaterialTheme.colorScheme.primary
                    },
                )
                Spacer(Modifier.width(Space.sm))
                Text(step.label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                StatusPill(
                    when {
                        step.failed -> "failed"
                        step.done -> "done"
                        else -> "waiting"
                    },
                )
            }
        }
    }
}

@Composable
internal fun ProposalsCard(
    proposals: List<ActionProposal>,
    data: com.tumbil.core.model.WorkspaceData,
    onApprove: (ActionProposal) -> Unit,
    onReject: (ActionProposal) -> Unit,
) {
    TicketCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Waiting for you", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.weight(1f))
            Stamp("approval", rotate = 4f)
        }
        proposals.forEach { proposal ->
            Text(proposal.summary, style = MaterialTheme.typography.bodyMedium)
            Text(
                ProposalPreview.describe(proposal, data),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                Button(onClick = { onApprove(proposal) }) { Text("Approve") }
                TextButton(onClick = { onReject(proposal) }) { Text("Reject") }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SuggestionChips(chips: List<String>, onPick: (String) -> Unit) {
    if (chips.isEmpty()) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
        chips.forEach { suggestion ->
            AssistChip(onClick = { onPick(suggestion) }, label = { Text(suggestion) })
        }
    }
}

@Composable
internal fun PromptChips(
    snippets: List<PromptSnippet>,
    input: String,
    onInput: (String) -> Unit,
    onManage: () -> Unit,
    onSave: () -> Unit,
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
        items(snippets, key = { it.id }) { snippet ->
            AssistChip(onClick = { onInput(snippet.body) }, label = { Text(snippet.title) })
        }
        if (snippets.isNotEmpty()) {
            item { AssistChip(onClick = onManage, label = { Text("Manage") }) }
        }
        if (input.isNotBlank()) {
            item {
                AssistChip(
                    onClick = onSave,
                    label = { Text("Save prompt") },
                    leadingIcon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                )
            }
        }
    }
}

@Composable
internal fun CopilotInputRow(
    input: String,
    onInput: (String) -> Unit,
    busy: Boolean,
    speakReplies: Boolean,
    onToggleSpeak: () -> Unit,
    onMic: () -> Unit,
    onSend: () -> Unit,
) {
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
        OutlinedTextField(
            value = input,
            onValueChange = onInput,
            placeholder = { Text("Ask Tumbil\u2026") },
            modifier = Modifier.weight(1f).testTag("copilot-input"),
            maxLines = 4,
        )
        IconButton(onClick = onToggleSpeak) {
            Icon(
                if (speakReplies) Icons.AutoMirrored.Outlined.VolumeUp else Icons.AutoMirrored.Outlined.VolumeOff,
                contentDescription = if (speakReplies) "Mute replies" else "Speak replies",
            )
        }
        IconButton(onClick = onMic) { Icon(Icons.Outlined.Mic, contentDescription = "Speak") }
        IconButton(enabled = input.isNotBlank() && !busy, onClick = onSend) {
            Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Send")
        }
    }
}
