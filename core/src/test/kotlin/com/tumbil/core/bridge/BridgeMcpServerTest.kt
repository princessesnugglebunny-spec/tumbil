package com.tumbil.core.bridge

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** The module's MCP handler. */
class BridgeMcpServerTest {

    private val json = Json { ignoreUnknownKeys = true }

    private val server = BridgeMcpServer(
        handlers = mapOf(
            "orca.threads" to { "Sam: is it available?" },
            "broken" to { error("boom") },
        ),
        catalog = listOf(
            BridgeTool("orca.threads", "List Marketplace threads", mutating = false),
            BridgeTool("broken", "Throws", mutating = false),
        ),
    )

    private fun call(request: String) = server.handle(request)!!

    @Test
    fun `initialize reports the server`() {
        val response = json.parseToJsonElement(
            call("""{"jsonrpc":"2.0","id":1,"method":"initialize","params":{}}"""),
        ).jsonObject
        val result = response["result"]!!.jsonObject
        assertTrue(result["protocolVersion"]!!.jsonPrimitive.content.isNotBlank())
        assertEquals("Tumbil Bridge", result["serverInfo"]!!.jsonObject["name"]!!.jsonPrimitive.content)
        assertTrue(response.containsKey("id"))
    }

    @Test
    fun `tools are listed`() {
        val result = json.parseToJsonElement(
            call("""{"jsonrpc":"2.0","id":2,"method":"tools/list"}"""),
        ).jsonObject["result"]!!.jsonObject
        val tools = result["tools"]!!.jsonArray
        assertEquals(2, tools.size)
        assertEquals("orca.threads", tools[0].jsonObject["name"]!!.jsonPrimitive.content)
    }

    @Test
    fun `a tool call returns text`() {
        val result = json.parseToJsonElement(
            call("""{"jsonrpc":"2.0","id":3,"method":"tools/call","params":{"name":"orca.threads","arguments":{}}}"""),
        ).jsonObject["result"]!!.jsonObject
        val text = result["content"]!!.jsonArray[0].jsonObject["text"]!!.jsonPrimitive.content
        assertEquals("Sam: is it available?", text)
        assertEquals(false, result["isError"]!!.jsonPrimitive.content.toBoolean())
    }

    @Test
    fun `a failing tool reports its error as text`() {
        val result = json.parseToJsonElement(
            call("""{"jsonrpc":"2.0","id":4,"method":"tools/call","params":{"name":"broken"}}"""),
        ).jsonObject["result"]!!.jsonObject
        assertTrue(result["content"]!!.jsonArray[0].jsonObject["text"]!!.jsonPrimitive.content.contains("boom"))
        assertEquals(true, result["isError"]!!.jsonPrimitive.content.toBoolean())
    }

    @Test
    fun `unknown tools and methods are errors`() {
        val toolError = json.parseToJsonElement(
            call("""{"jsonrpc":"2.0","id":5,"method":"tools/call","params":{"name":"nope"}}"""),
        ).jsonObject["error"]!!.jsonObject
        assertEquals("-32602", toolError["code"]!!.jsonPrimitive.content)
        val methodError = json.parseToJsonElement(
            call("""{"jsonrpc":"2.0","id":6,"method":"resources/list"}"""),
        ).jsonObject["error"]!!.jsonObject
        assertEquals("-32601", methodError["code"]!!.jsonPrimitive.content)
    }

    @Test
    fun `notifications get no reply and bad json is a parse error`() {
        assertNull(server.handle("""{"jsonrpc":"2.0","method":"notifications/initialized"}"""))
        val parseError = json.parseToJsonElement(server.handle("not json")!!).jsonObject["error"]!!.jsonObject
        assertEquals("-32700", parseError["code"]!!.jsonPrimitive.content)
    }
}
