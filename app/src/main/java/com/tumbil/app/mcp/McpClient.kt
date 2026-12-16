package com.tumbil.app.mcp

import com.tumbil.core.mcp.McpProtocol
import com.tumbil.core.mcp.McpTool
import com.tumbil.core.mcp.McpToolResult
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * MCP client for Streamable HTTP servers.
 *
 * Owns the transport only: JSON-RPC shaping and parsing live in
 * [McpProtocol]. One instance keeps the session id returned by `initialize`.
 */
class McpClient(
    private val endpoint: String,
    private val token: String? = null,
) {

    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private var sessionId: String? = null
    private var nextId = 1L

    /** Performs the initialize handshake and returns the server name. */
    suspend fun initialize(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val response = post(McpProtocol.initialize(nextId++))
            sessionId = response.sessionId
            post(McpProtocol.initializedNotification())
            McpProtocol.serverName(response.body) ?: "MCP server"
        }
    }

    /** Lists the tools the server exposes. */
    suspend fun listTools(): Result<List<McpTool>> = withContext(Dispatchers.IO) {
        runCatching { McpProtocol.tools(post(McpProtocol.listTools(nextId++)).body) }
    }

    /** Calls one tool with JSON arguments. */
    suspend fun callTool(name: String, arguments: JsonObject): Result<McpToolResult> =
        withContext(Dispatchers.IO) {
            runCatching { McpProtocol.toolResult(post(McpProtocol.callTool(nextId++, name, arguments)).body) }
        }

    /** Posts one JSON-RPC message and returns the parsed body and session id. */
    private fun post(payload: String): McpHttp {
        val request = Request.Builder()
            .url(endpoint)
            .apply {
                token?.takeIf { it.isNotBlank() }?.let { header("Authorization", "Bearer $it") }
                sessionId?.let { header("Mcp-Session-Id", it) }
                header("Accept", "application/json, text/event-stream")
                post(payload.toRequestBody(JSON))
            }
            .build()
        http.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) error("MCP HTTP ${response.code}: ${text.take(200)}")
            val body = McpProtocol.body(text, response.header("Content-Type"))
            return McpHttp(body = body, sessionId = response.header("Mcp-Session-Id"))
        }
    }

    /** Transport result: parsed body plus an optional new session id. */
    private data class McpHttp(val body: String, val sessionId: String?)

    private companion object {
        val JSON = "application/json".toMediaType()
    }
}
