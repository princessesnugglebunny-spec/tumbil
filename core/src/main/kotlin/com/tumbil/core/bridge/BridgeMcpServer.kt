package com.tumbil.core.bridge

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

/**
 * Minimal MCP JSON-RPC handler for the bridge module.
 *
 * Answers `initialize`, `tools/list` and `tools/call`; notifications return
 * null. [handlers] maps a [BridgeTool] name to its implementation, and the
 * catalog decides what is advertised. The transport (a loopback socket inside
 * the patched app) lives in the module, so this part is plain Kotlin and
 * testable.
 */
class BridgeMcpServer(
    private val handlers: Map<String, () -> String>,
    private val catalog: List<BridgeTool> = BridgeToolCatalog.all().filter { it.name in handlers },
    private val serverName: String = "Tumbil Bridge",
    private val version: String = "1.0",
) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    /** Handles one JSON-RPC message and returns the reply, or null for a notification. */
    fun handle(request: String): String? {
        val element = runCatching { json.parseToJsonElement(request) as? JsonObject }.getOrNull()
            ?: return error(null, -32700, "Parse error")
        val id = element["id"]
        val method = (element["method"] as? JsonPrimitive)?.contentOrNull ?: return null
        if (id == null || id is JsonNull) return null
        return when (method) {
            "initialize" -> reply(
                id,
                buildJsonObject {
                    put("protocolVersion", "2025-03-26")
                    put(
                        "serverInfo",
                        buildJsonObject {
                            put("name", serverName)
                            put("version", version)
                        },
                    )
                    put("capabilities", buildJsonObject { put("tools", buildJsonObject {}) })
                },
            )
            "tools/list" -> reply(
                id,
                buildJsonObject {
                    put(
                        "tools",
                        buildJsonArray {
                            catalog.forEach { tool ->
                                add(
                                    buildJsonObject {
                                        put("name", tool.name)
                                        put("description", tool.description)
                                        put("inputSchema", buildJsonObject { put("type", "object") })
                                    },
                                )
                            }
                        },
                    )
                },
            )
            "tools/call" -> {
                val params = element["params"] as? JsonObject
                val name = (params?.get("name") as? JsonPrimitive)?.contentOrNull
                val tool = handlers[name]
                if (tool == null) {
                    error(id, -32602, "Unknown tool $name")
                } else {
                    val outcome = runCatching { tool() }
                    val result = outcome.getOrElse { "Error: ${it.message}" }
                    reply(
                        id,
                        buildJsonObject {
                            put(
                                "content",
                                buildJsonArray {
                                    add(
                                        buildJsonObject {
                                            put("type", "text")
                                            put("text", result)
                                        },
                                    )
                                },
                            )
                            put("isError", outcome.isFailure)
                        },
                    )
                }
            }
            else -> error(id, -32601, "Method not found: $method")
        }
    }

    /** A JSON-RPC success envelope. */
    private fun reply(id: JsonElement, result: JsonElement): String =
        json.encodeToString(
            JsonObject.serializer(),
            buildJsonObject {
                put("jsonrpc", "2.0")
                put("id", id)
                put("result", result)
            },
        )

    /** A JSON-RPC error envelope. */
    private fun error(id: JsonElement?, code: Int, message: String): String =
        json.encodeToString(
            JsonObject.serializer(),
            buildJsonObject {
                put("jsonrpc", "2.0")
                put("id", id ?: JsonNull)
                put(
                    "error",
                    buildJsonObject {
                        put("code", code)
                        put("message", message)
                    },
                )
            },
        )
}
