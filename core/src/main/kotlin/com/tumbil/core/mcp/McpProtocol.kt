package com.tumbil.core.mcp

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject

/** A tool advertised by an MCP server. */
@Serializable
data class McpTool(
    val name: String,
    val description: String = "",
    val inputSchema: JsonObject? = null,
)

/** One content block in an MCP tool result. */
@Serializable
data class McpContent(
    val type: String,
    val text: String? = null,
)

/** Result of calling an MCP tool. */
@Serializable
data class McpToolResult(
    val content: List<McpContent> = emptyList(),
    val isError: Boolean = false,
) {
    /** Concatenated text blocks. */
    fun text(): String = content.mapNotNull { it.text }.joinToString("\n")
}

/** JSON-RPC error returned by a server. */
@Serializable
data class McpError(val code: Int, val message: String)

/** Parsed JSON-RPC response. */
@Serializable
data class McpResponse(
    val id: Long? = null,
    val result: JsonElement? = null,
    val error: McpError? = null,
)

/**
 * Minimal Model Context Protocol client protocol: JSON-RPC 2.0 messages over
 * an HTTP transport.
 *
 * Pure text in, text out, so the transport (HTTP, SSE) stays in the Android
 * layer and every message can be tested here.
 */
object McpProtocol {

    /** Protocol revision sent during initialize. */
    const val PROTOCOL_VERSION: String = "2025-03-26"

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    /** Returns the `initialize` request. */
    fun initialize(id: Long, clientName: String = "Tumbil", clientVersion: String = "1.0"): String =
        json.encodeToString(
            InitializeRequest.serializer(),
            InitializeRequest(
                id = id,
                params = InitializeParams(
                    clientInfo = ClientInfo(name = clientName, version = clientVersion),
                ),
            ),
        )

    /** Returns the `notifications/initialized` notification (no id, no reply). */
    fun initializedNotification(): String = """{"jsonrpc":"2.0","method":"notifications/initialized"}"""

    /** Returns the `tools/list` request. */
    fun listTools(id: Long): String =
        json.encodeToString(SimpleRequest.serializer(), SimpleRequest(id = id, method = "tools/list"))

    /** Returns the `tools/call` request. */
    fun callTool(id: Long, name: String, arguments: JsonObject = buildJsonObject {}): String =
        json.encodeToString(
            CallToolRequest.serializer(),
            CallToolRequest(id = id, params = CallToolParams(name = name, arguments = arguments)),
        )

    /** Parses a JSON-RPC response. */
    fun parse(raw: String): McpResponse = json.decodeFromString(McpResponse.serializer(), raw)

    /** Returns the tools of a `tools/list` response, throwing on a JSON-RPC error. */
    fun tools(raw: String): List<McpTool> {
        val result = resultOf(raw)
        return json.decodeFromJsonElement(ToolsResult.serializer(), result).tools
    }

    /** Returns the result of a `tools/call` response, throwing on a JSON-RPC error. */
    fun toolResult(raw: String): McpToolResult =
        json.decodeFromJsonElement(McpToolResult.serializer(), resultOf(raw))

    /** Returns the server name from an initialize response, or null. */
    fun serverName(raw: String): String? = runCatching {
        resultOf(raw).jsonObject["serverInfo"]?.jsonObject?.get("name")?.toString()?.trim('"')
    }.getOrNull()

    /** Returns the last `data:` payload of a server-sent-events body, or null. */
    fun ssePayload(body: String): String? = body.lineSequence()
        .filter { it.startsWith("data:") }
        .map { it.removePrefix("data:").trim() }
        .filter { it.isNotEmpty() && it != "[DONE]" }
        .lastOrNull()

    /** Returns the response body, unwrapping SSE when needed. */
    fun body(raw: String, contentType: String?): String =
        if (contentType?.contains("text/event-stream") == true) {
            ssePayload(raw) ?: error("Empty MCP event stream")
        } else {
            raw
        }

    /** Returns the result element or throws the server error. */
    private fun resultOf(raw: String): JsonElement {
        val response = parse(raw)
        response.error?.let { throw IllegalStateException("MCP error ${it.code}: ${it.message}") }
        return response.result ?: throw IllegalStateException("MCP response has no result")
    }

    @Serializable
    private data class InitializeRequest(
        val jsonrpc: String = "2.0",
        val id: Long,
        val method: String = "initialize",
        val params: InitializeParams,
    )

    @Serializable
    private data class InitializeParams(
        val protocolVersion: String = PROTOCOL_VERSION,
        val capabilities: JsonObject = JsonObject(emptyMap()),
        val clientInfo: ClientInfo,
    )

    @Serializable
    private data class ClientInfo(val name: String, val version: String)

    @Serializable
    private data class SimpleRequest(
        val jsonrpc: String = "2.0",
        val id: Long,
        val method: String,
    )

    @Serializable
    private data class CallToolRequest(
        val jsonrpc: String = "2.0",
        val id: Long,
        val method: String = "tools/call",
        val params: CallToolParams,
    )

    @Serializable
    private data class CallToolParams(
        val name: String,
        val arguments: JsonObject = JsonObject(emptyMap()),
    )

    @Serializable
    private data class ToolsResult(
        val tools: List<McpTool> = emptyList(),
    )
}
