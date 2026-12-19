package com.tumbil.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import com.tumbil.app.AppContainer
import com.tumbil.app.mcp.McpClient
import com.tumbil.app.mcp.McpServer
import com.tumbil.app.ui.components.BusyButton
import com.tumbil.app.ui.components.EmptyState
import com.tumbil.app.ui.components.LedgerBody
import com.tumbil.app.ui.components.SectionTitle
import com.tumbil.app.ui.components.Stamp
import com.tumbil.app.ui.components.TumbilCard
import com.tumbil.app.ui.theme.Space
import com.tumbil.app.ui.theme.tumbilColors
import com.tumbil.core.mcp.McpTool
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject

/**
 * MCP tools screen.
 *
 * Manages a list of Streamable HTTP MCP servers (each can be switched off),
 * lists a server's tools and runs one with JSON arguments. stdio servers need
 * a desktop bridge, so they are out of scope here.
 */
@Composable
fun McpScreen(container: AppContainer) {
    var servers by remember { mutableStateOf(container.agentSettings.mcpServers()) }
    var newName by rememberSaveable { mutableStateOf("") }
    var newUrl by rememberSaveable { mutableStateOf("") }
    var newToken by rememberSaveable { mutableStateOf("") }
    var connected by remember { mutableStateOf<McpServer?>(null) }
    var server by remember { mutableStateOf<String?>(null) }
    var tools by remember { mutableStateOf<List<McpTool>>(emptyList()) }
    var status by remember { mutableStateOf<String?>(null) }
    var running by remember { mutableStateOf(false) }
    var client by remember { mutableStateOf<McpClient?>(null) }
    var selected by remember { mutableStateOf<McpTool?>(null) }
    var result by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun connect(target: McpServer) {
        running = true
        status = "Connecting\u2026"
        scope.launch {
            val created = McpClient(target.url, target.token)
            created.initialize()
                .onSuccess { name ->
                    server = name
                    connected = target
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

    LedgerBody(
        contentPadding = PaddingValues(Space.lg),
        verticalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        TumbilCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Servers", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.weight(1f))
                Stamp("mcp", rotate = 4f)
            }
            if (servers.isEmpty()) {
                Text(
                    "No servers yet. Add one below.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            servers.forEach { item ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(item.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            item.url,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = item.enabled,
                        onCheckedChange = { servers = container.agentSettings.setMcpEnabled(item.id, it) },
                    )
                    TextButton(enabled = !running, onClick = { connect(item) }) { Text("Tools") }
                    TextButton(onClick = {
                        servers = container.agentSettings.deleteMcpServer(item.id)
                        if (connected?.id == item.id) {
                            connected = null
                            client = null
                            tools = emptyList()
                            server = null
                            status = null
                        }
                    }) { Text("Delete") }
                }
            }
            OutlinedTextField(
                value = newName,
                onValueChange = { newName = it },
                label = { Text("Name (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = newUrl,
                onValueChange = { newUrl = it },
                label = { Text("Server URL (Streamable HTTP)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = newToken,
                onValueChange = { newToken = it },
                label = { Text("Bearer token (optional)") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
            )
            val pro = container.subscription.isPro()
            Button(
                enabled = newUrl.isNotBlank() && !running && (pro || servers.isEmpty()),
                onClick = {
                    servers = container.agentSettings.addMcpServer(newName, newUrl, newToken)
                    newName = ""
                    newUrl = ""
                    newToken = ""
                },
            ) { Text("Add server") }
            if (!pro && servers.isNotEmpty()) {
                Text(
                    "One MCP server on the free plan - subscribe for more.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (connected != null) {
            TumbilCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(server ?: "Connected", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.weight(1f))
                    BusyButton(
                        text = "Reconnect",
                        busy = running,
                        onClick = { connected?.let { connect(it) } },
                    )
                }
                status?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (tools.isEmpty()) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.tumbilColors().success
                        },
                    )
                }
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

        if (connected != null && tools.isEmpty() && !running) {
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
                    val active = client ?: connected?.let { McpClient(it.url, it.token) }
                    if (active == null) {
                        result = "Connect to a server first"
                        selected = null
                        return@TextButton
                    }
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
