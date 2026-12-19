package com.tumbil.app.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import com.tumbil.app.AppContainer
import com.tumbil.app.agent.AgentSettings
import com.tumbil.app.marketplace.CityTables
import com.tumbil.app.ui.components.ProgressRing
import com.tumbil.app.ui.components.Stamp
import com.tumbil.app.ui.theme.Space
import com.tumbil.core.model.ApplianceCategory
import com.tumbil.core.model.Money
import com.tumbil.core.rules.SetupRules
import com.tumbil.core.rules.SetupSuggestion
import kotlinx.coroutines.launch

/**
 * Post-tour setup that writes real data: provider, business, wanted list, parts.
 *
 * Every step is skippable and each value is editable in Settings later.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingSetup(container: AppContainer) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val steps = 4
    var step by rememberSaveable { mutableStateOf(0) }

    var provider by remember { mutableStateOf(container.agentSettings.provider()) }
    var baseUrl by rememberSaveable { mutableStateOf(container.agentSettings.baseUrl()) }
    var apiKey by rememberSaveable { mutableStateOf(container.agentSettings.apiKey()) }
    var model by rememberSaveable { mutableStateOf(container.agentSettings.model()) }

    var sentence by rememberSaveable { mutableStateOf("") }
    var suggestion by remember { mutableStateOf<SetupSuggestion?>(null) }
    var reading by remember { mutableStateOf(false) }

    var wanted by remember { mutableStateOf(setOf<ApplianceCategory>()) }
    var maxPrice by rememberSaveable { mutableStateOf("") }
    var exclude by rememberSaveable { mutableStateOf("") }

    val partNames = listOf("Door seal", "Drain pump", "Drive belt", "Thermostat", "Door lock", "Heating element")
    var partQty by remember { mutableStateOf(partNames.associateWith { 0 }) }

    fun finish() {
        container.deviceSettings.saveOnboardingSeen(true)
    }

    fun readBusiness() {
        val text = sentence.trim()
        if (text.isEmpty()) return
        val fallback = SetupRules.suggest(text, CityTables.load(context).points.keys)
        if (!container.llm.isConfigured()) {
            suggestion = fallback
            wanted = fallback.categories.toSet()
            return
        }
        reading = true
        scope.launch {
            val reply = container.llm.complete(
                "You extract setup fields for a whiteware reseller.",
                SetupRules.prompt(text),
            ).getOrNull()
            val result = if (reply != null) SetupRules.fromAgentReply(reply, fallback) else fallback
            reading = false
            suggestion = result
            wanted = result.categories.toSet()
        }
    }

    fun applyStep() {
        when (step) {
            0 -> if (apiKey.isNotBlank()) {
                container.agentSettings.save(provider, baseUrl.trim(), apiKey.trim(), model.trim())
            }
            1 -> suggestion?.centreCity?.let { container.repositories.settings.saveCenterCity(it) }
            2 -> wanted.forEach { category ->
                if (container.repositories.sniper.searches().none { it.category == category }) {
                    container.sniper.addSearch(
                        name = "Wanted ${category.label}",
                        query = category.label,
                        maxPrice = Money.parse(maxPrice),
                        excludeKeywords = exclude.split(',')
                            .map { it.trim() }
                            .filter { it.isNotEmpty() },
                        category = category,
                    )
                }
            }
            else -> partQty.filterValues { it > 0 }.forEach { (name, quantity) ->
                val existing = container.catalog.parts().firstOrNull { it.name.equals(name, true) }
                if (existing == null) {
                    container.catalog.add(name, stockQty = quantity)
                } else {
                    container.catalog.restock(existing.id, quantity)
                }
            }
        }
    }

    Column(
        Modifier.fillMaxSize().padding(Space.xl),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ProgressRing((step + 1).toFloat() / steps, size = 48.dp, label = "${step + 1}/$steps")
            Spacer(Modifier.weight(1f))
            Stamp("setup", rotate = 4f)
        }

        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = Space.lg),
            verticalArrangement = Arrangement.spacedBy(Space.md),
        ) {
            when (step) {
                0 -> {
                    StepTitle("Give the agent a brain", "Optional. Without a key Tumbil still runs its built-in rules and skills.")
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
                    OutlinedTextField(baseUrl, { baseUrl = it }, label = { Text("Base URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        apiKey,
                        { apiKey = it },
                        label = { Text("API key") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(model, { model = it }, label = { Text("Model") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                1 -> {
                    StepTitle("Describe the business", "One sentence is enough - Tumbil reads the suburb and the appliances.")
                    OutlinedTextField(
                        sentence,
                        { sentence = it },
                        label = { Text("e.g. whiteware in Traralgon, fridges and washers") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TextButton(enabled = sentence.isNotBlank() && !reading, onClick = { readBusiness() }) {
                        Text(if (reading) "Reading\u2026" else "Read it")
                    }
                    suggestion?.let { result ->
                        Text(
                            listOfNotNull(
                                result.centreCity?.let { "Centre: ${it.name}, ${it.state}" },
                                result.categories.takeIf { it.isNotEmpty() }?.joinToString(", ") { it.label },
                            ).joinToString(" \u00b7 ").ifBlank { "Nothing recognised" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                2 -> {
                    StepTitle("Build the wanted list", "Each category becomes a Sniper search for matching stock.")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                        ApplianceCategory.entries.forEach { option ->
                            FilterChip(
                                selected = option in wanted,
                                onClick = {
                                    wanted = if (option in wanted) wanted - option else wanted + option
                                },
                                label = { Text(option.label) },
                            )
                        }
                    }
                    OutlinedTextField(maxPrice, { maxPrice = it }, label = { Text("Max price (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        exclude,
                        { exclude = it },
                        label = { Text("Exclude keywords, comma separated") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                else -> {
                    StepTitle("Stock the parts shelf", "Quantities start at zero - count what you actually have.")
                    partNames.forEach { name ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(name, modifier = Modifier.weight(1f))
                            IconButton(onClick = {
                                partQty = partQty + (name to ((partQty[name] ?: 0) - 1).coerceAtLeast(0))
                            }) { Icon(Icons.Outlined.Remove, contentDescription = "Less $name") }
                            Text("${partQty[name] ?: 0}", style = MaterialTheme.typography.titleMedium)
                            IconButton(onClick = {
                                partQty = partQty + (name to ((partQty[name] ?: 0) + 1))
                            }) { Icon(Icons.Outlined.Add, contentDescription = "More $name") }
                        }
                    }
                }
            }
        }

        Column {
            Button(
                onClick = {
                    applyStep()
                    if (step == steps - 1) finish() else step += 1
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (step == steps - 1) "Start on the bench" else "Next") }
            TextButton(
                onClick = { if (step == steps - 1) finish() else step += 1 },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Skip this step") }
        }
    }
}

/** Heading plus one line of why. */
@Composable
private fun StepTitle(title: String, detail: String) {
    Text(title, style = MaterialTheme.typography.headlineMedium)
    Text(
        detail,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
