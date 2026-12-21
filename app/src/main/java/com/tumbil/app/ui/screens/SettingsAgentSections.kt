package com.tumbil.app.ui.screens
import com.tumbil.core.rules.SetupRules
import com.tumbil.app.marketplace.CityTables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import kotlinx.serialization.json.JsonObject
import kotlinx.coroutines.launch
import com.tumbil.app.ui.components.BusyButton
import com.tumbil.app.mcp.McpClient
import androidx.compose.runtime.rememberCoroutineScope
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

/**
 * The learning ledger: the agent's retro and the skills it suggests.
 *
 * Keeping a proposal saves it as a reusable Copilot prompt; forgetting it
 * hides it for good.
 */
@Composable
fun LearningSection(container: AppContainer) {
    val dismissed by container.deviceSettings.dismissedSkillNames.collectAsState()
    val retro = container.agent.retro()
    val proposals = container.agent.skillProposals().filter { it.name !in dismissed }
    SectionLabel("Learning")
    TumbilCard {
        Text(retro.headline, style = MaterialTheme.typography.titleMedium)
        retro.wins.take(2).forEach {
            Text(
                "+ $it",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        retro.next.take(1).forEach {
            Text(
                "\u2192 $it",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        proposals.take(3).forEach { proposal ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(proposal.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Ran ${proposal.occurrences} times \u00b7 ${proposal.confidence}% confident",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = {
                    container.promptLibrary.save(
                        proposal.name,
                        "Use this plan: " + proposal.toolIds.joinToString(" \u2192 "),
                    )
                }) { Text("Keep") }
                TextButton(onClick = { container.deviceSettings.dismissSkill(proposal.name) }) {
                    Text("Forget")
                }
            }
        }
        if (proposals.isEmpty()) {
            Text(
                "No repeated workflows yet - a skill is proposed after the same sequence runs three times.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Fills obvious settings from a few words. */
@Composable
fun QuickSetupSection(container: AppContainer) {
    val context = LocalContext.current
    var text by rememberSaveable { mutableStateOf("") }
    var result by remember { mutableStateOf<String?>(null) }
    SectionLabel("Quick setup")
    TumbilCard {
        Text(
            "Describe your business in a few words and Tumbil fills the obvious settings.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text("e.g. whiteware in Traralgon, fridges and washers") },
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            enabled = text.isNotBlank(),
            onClick = {
                val suggestion = SetupRules.suggest(text, CityTables.load(context).points.keys)
                suggestion.centreCity?.let { container.repositories.settings.saveCenterCity(it) }
                var created = 0
                suggestion.categories.forEach { category ->
                    if (container.repositories.sniper.searches().none { it.category == category }) {
                        container.sniper.addSearch("Wanted ${category.label}", category.label, category = category)
                        created += 1
                    }
                }
                result = if (suggestion.centreCity == null && suggestion.categories.isEmpty()) {
                    "Nothing recognised \u2014 name your suburb and the appliances."
                } else {
                    buildString {
                        suggestion.centreCity?.let { append("Centre: ${it.name}, ${it.state}. ") }
                        append("$created new Sniper search${if (created == 1) "" else "es"}.")
                    }
                }
            },
        ) { Text("Set up") }
        result?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * The Tumbil Bridge connection.
 *
 * The module runs inside Messenger; this pulls its events into the inbox on
 * demand until it is proven on the device.
 */
@Composable
fun BridgeSection(container: AppContainer) {
    var url by rememberSaveable { mutableStateOf(container.agentSettings.bridgeUrl()) }
    var result by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    SectionLabel("Messenger bridge")
    TumbilCard {
        Text(
            "Reads Marketplace buyer messages that the Tumbil Bridge module collects inside Messenger. Manual sync only until it is proven.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = url,
            onValueChange = { url = it },
            label = { Text("Bridge URL") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            BusyButton(text = "Sync now", busy = busy, onClick = {
                container.agentSettings.saveBridgeUrl(url)
                busy = true
                result = null
                scope.launch {
                    val client = McpClient(url.trim(), "")
                    result = client.initialize().fold(
                        { name ->
                            val call = client.callTool("orca.threads", JsonObject(emptyMap()))
                            val text = call.getOrNull()?.text().orEmpty()
                            val report = container.bridgeSync.sync(
                                text.lines(),
                                container.repositories.data.value.stock.map { it.name },
                            )
                            "$name: ${report.summary()}"
                        },
                        { error -> "Could not reach the bridge: ${error.message}" },
                    )
                    busy = false
                }
            })
            TextButton(onClick = { container.agentSettings.saveBridgeUrl(url); result = "Saved" }) {
                Text("Save URL")
            }
        }
        result?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
