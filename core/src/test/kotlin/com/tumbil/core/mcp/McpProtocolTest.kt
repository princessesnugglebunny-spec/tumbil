package com.tumbil.core.mcp

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** JSON-RPC messages and MCP response parsing. */
class McpProtocolTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `initialize carries the protocol version and client info`() {
        val request = json.parseToJsonElement(McpProtocol.initialize(7)).jsonObject
        assertEquals("2.0", request["jsonrpc"].toString().trim('"'))
        assertEquals("7", request["id"].toString())
        assertEquals("initialize", request["method"].toString().trim('"'))
        val params = request["params"]!!.jsonObject
        assertEquals(McpProtocol.PROTOCOL_VERSION, params["protocolVersion"].toString().trim('"'))
        assertTrue(params["clientInfo"].toString().contains("Tumbil"))
    }

    @Test
    fun `list and call requests have the right methods`() {
        val list = json.parseToJsonElement(McpProtocol.listTools(2)).jsonObject
        assertEquals("tools/list", list["method"].toString().trim('"'))
        val call = json.parseToJsonElement(
            McpProtocol.callTool(3, "search", buildJsonObject { put("q", "fridge") }),
        ).jsonObject
        assertEquals("tools/call", call["method"].toString().trim('"'))
        assertTrue(call["params"].toString().contains("\"name\":\"search\""))
        assertTrue(call["params"].toString().contains("fridge"))
    }

    @Test
    fun `initialized notification has no id`() {
        val notification = json.parseToJsonElement(McpProtocol.initializedNotification()).jsonObject
        assertNull(notification["id"])
        assertEquals("notifications/initialized", notification["method"].toString().trim('"'))
    }

    @Test
    fun `tools are parsed from a list response`() {
        val raw = """
            {"jsonrpc":"2.0","id":1,"result":{"tools":[
              {"name":"search_stock","description":"Find stock","inputSchema":{"type":"object"}},
              {"name":"price","description":"Price it"}
            ]}}
        """.trimIndent()
        val tools = McpProtocol.tools(raw)
        assertEquals(2, tools.size)
        assertEquals("search_stock", tools.first().name)
        assertEquals("Find stock", tools.first().description)
    }

    @Test
    fun `tool result text is joined`() {
        val raw = """
            {"jsonrpc":"2.0","id":2,"result":{"content":[{"type":"text","text":"450"},{"type":"text","text":"in stock"}],"isError":false}}
        """.trimIndent()
        val result = McpProtocol.toolResult(raw)
        assertEquals("450\nin stock", result.text())
        assertEquals(false, result.isError)
    }

    @Test
    fun `json-rpc errors are surfaced`() {
        val raw = """{"jsonrpc":"2.0","id":1,"error":{"code":-32601,"message":"Method not found"}}"""
        val error = assertThrows(IllegalStateException::class.java) { McpProtocol.tools(raw) }
        assertTrue(error.message!!.contains("Method not found"))
    }

    @Test
    fun `a response without result is rejected`() {
        assertThrows(IllegalStateException::class.java) {
            McpProtocol.tools("""{"jsonrpc":"2.0","id":1}""")
        }
    }

    @Test
    fun `sse payload takes the last data line`() {
        val body = "event: message\ndata: {\"a\":1}\n\nevent: message\ndata: {\"a\":2}\n\n"
        assertEquals("{\"a\":2}", McpProtocol.ssePayload(body))
        assertNull(McpProtocol.ssePayload("event: ping\n\n"))
        assertEquals("{\"a\":1}", McpProtocol.body("data: {\"a\":1}\n\n", "text/event-stream"))
        assertEquals("plain", McpProtocol.body("plain", "application/json"))
    }

    @Test
    fun `server name is read from initialize`() {
        val raw = """{"jsonrpc":"2.0","id":1,"result":{"protocolVersion":"2025-03-26","serverInfo":{"name":"workshop","version":"1"}}}"""
        assertEquals("workshop", McpProtocol.serverName(raw))
    }

    @Test
    fun `malformed json is rejected`() {
        assertThrows(Exception::class.java) { McpProtocol.parse("{nope") }
    }
}
