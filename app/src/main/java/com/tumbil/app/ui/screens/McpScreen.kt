package com.tumbil.app.ui.screens

import com.tumbil.app.ui.components.LedgerScaffold

import androidx.compose.foundation.layout.PaddingValues

import com.tumbil.app.ui.theme.tumbilColors

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.tumbil.app.AppContainer
import com.tumbil.app.mcp.McpClient
import com.tumbil.app.ui.components.BusyButton
import com.tumbil.app.ui.components.EmptyState
import com.tumbil.app.ui.components.SectionTitle
import com.tumbil.app.ui.components.Stamp
import com.tumbil.app.ui.components.TumbilCard
import com.tumbil.app.ui.theme.BrandColors
import com.tumbil.app.ui.theme.Space
import com.tumbil.core.mcp.McpTool
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject

/**
 * MCP tools screen.
 *
 * Connects to a Streamable HTTP MCP server, lists its tools and runs one with
 * JSON arguments. stdio servers need a desktop bridge, so they are out of
 * scope here.
 */
@Composable
fun McpScreen(container: AppContainer, onBack: () -> Unit) {
    var endpoint by rememberSaveable { mutableStateOf(container.agentSettings.mcpEndpoint()) }
    var token by rememberSaveable { mutableStateOf(container.agentSettings.mcpToken()) }
    var server by remember { mutableStateOf<String?>(null) }
    var tools by remember { mutableStateOf<List<McpTool>>(emptyList()) }
    var status by remember { mutableStateOf<String?>(null) }
    var running by remember { mutableStateOf(false) }
    var client by remember { mutableStateOf<McpClient?>(null) }
    var selected by remember { mutableStateOf<McpTool?>(null) }
    var result by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun connect() {
        val url = endpoint.trim()
        if (url.isBlank()) {
            status = "Add a server URL first"
            return
        }
        container.agentSettings.saveMcp(url, token.trim())
        running = true
        status = "Connecting\u2026"
        scope.launch {
            val created = McpClient(url, token.trim())
            created.initialize()
                .onSuccess { name ->
                    server = name
                    client = created
                }
                .onFailure { error ->
                    status = error.message
                    running = false
                    return@launch
                }
            created.listTools()
                .onSuccess { list ->
                    tools = list
                    status = "${list.size} tools available"
                }
                .onFailure { error -> status = error.message }
            running = false
        }
    }

    LedgerScaffold(
        title = "MCP tools",
        subtitle = "Agent extensions",
        onBack = onBack,
        contentPadding = PaddingValues(Space.lg),
        verticalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        TumbilCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Server", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.weight(1f))
                Stamp("mcp", rotate = 4f)
            }
            OutlinedTextField(
                value = endpoint,
                onValueChange = { endpoint = it },
                label = { Text("Server URL (Streamable HTTP)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = token,
                onValueChange = { token = it },
                label = { Text("Bearer token (optional)") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
            )
            BusyButton(
                text = if (running) "Connecting\u2026" else "Connect",
                busy = running,
                onClick = { connect() },
            )
            server?.let {
                Text(
                    "Connected to $it",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.tumbilColors().success,
                )
            }
            status?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (tools.isNotEmpty()) {
            SectionTitle("Tools")
            tools.forEach { tool ->
                TumbilCard {
                    Text(tool.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        tool.description.ifBlank { "No description" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(onClick = {
                        selected = tool
                        result = null
                    }) { Text("Run") }
                }
            }
        }

        if (server != null && tools.isEmpty()) {
            EmptyState(
                title = "No tools",
                body = "This server exposes no tools yet.",
            )
        }

        result?.let {
            TumbilCard {
                Text("Result", style = MaterialTheme.typography.titleMedium)
                Text(it, style = MaterialTheme.typography.bodyMedium)
            }
        }

        Text(
            "MCP servers expose tools over JSON-RPC. Tumbil talks to HTTP servers; stdio servers need a desktop bridge.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    val tool = selected
    if (tool != null) {
        var arguments by remember(tool.name) { mutableStateOf("{}") }
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text(tool.name) },
            text = {
                Column {
                    Text(
                        tool.description.ifBlank { "Arguments as a JSON object" },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    OutlinedTextField(
                        value = arguments,
                        onValueChange = { arguments = it },
                        label = { Text("Arguments") },
                        minLines = 3,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val parsed = runCatching {
                        Json.parseToJsonElement(arguments).jsonObject
                    }.getOrNull()
                    if (parsed == null) {
                        result = "Arguments must be a JSON object"
                        selected = null
                        return@TextButton
                    }
                    val active = client ?: McpClient(endpoint.trim(), token.trim())
                    scope.launch {
                        val outcome = active.callTool(tool.name, parsed)
                        result = outcome.fold(
                            { it.text().ifBlank { "(no text result)" } },
                            { "Error: ${it.message}" },
                        )
                        selected = null
                    }
                }) { Text("Run") }
            },
            dismissButton = {
                TextButton(onClick = { selected = null }) { Text("Cancel") }
            },
        )
    }
}
