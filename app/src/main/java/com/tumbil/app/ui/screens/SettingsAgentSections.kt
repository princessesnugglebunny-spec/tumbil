package com.tumbil.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.tumbil.app.AppContainer
import com.tumbil.app.ui.components.TumbilCard
import com.tumbil.app.ui.theme.Space

/** Remembered facts and links, with their manager. */
@Composable
fun AgentMemorySection(container: AppContainer) {
    val data by container.repositories.data.collectAsState()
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
        val suggestions = data.memoryCandidates
        if (suggestions.isNotEmpty()) {
            androidx.compose.material3.HorizontalDivider(Modifier.padding(vertical = Space.xs))
            Text("Suggested", style = MaterialTheme.typography.labelMedium)
            suggestions.forEach { candidate ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${candidate.key}: ${candidate.value}",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    TextButton(onClick = { container.agent.acceptMemoryCandidate(candidate.id) }) {
                        Text("Keep")
                    }
                    TextButton(onClick = { container.agent.rejectMemoryCandidate(candidate.id) }) {
                        Text("Forget")
                    }
                }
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
}
