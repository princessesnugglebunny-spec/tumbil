package com.tumbil.core.agent

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** A tool the model asked to run. */
data class ToolCall(val name: String, val arguments: Map<String, String>)

/** What a model reply means for the tool loop. */
sealed interface ToolStep {
    /** The model answered in prose. */
    data class Answer(val text: String) : ToolStep

    /** The model asked for a tool. */
    data class Call(val call: ToolCall, val mutating: Boolean) : ToolStep
}

/** Instructs any model in the tool protocol. */
object ToolPrompt {

    /** Describes [tools] for a system prompt. */
    fun describe(tools: List<Tool>): String = ToolRouter.describe(ToolRouter.steps(tools))
}

/**
 * Reads a model reply as either a tool call or an answer.
 *
 * Accepts the shapes models actually emit: a bare object, a fenced block, an
 * array of calls, several objects in prose, and OpenAI-style
 * `tool_calls` with stringified arguments. A call is only accepted when the
 * named tool exists; anything else is shown as an ordinary answer.
 */
object ToolTurnParser {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val fence = Regex("```(?:json)?\\s*(.*?)\\s*```", RegexOption.DOT_MATCHES_ALL)
    private val argumentKeys = listOf("arguments", "args", "parameters", "input")

    /**
     * Returns the step for [reply] against [registry].
     *
     * Namespaced steps (`skill.` and `mcp.`) are valid even though they are
     * not in the local registry: skills are read-only plans and MCP calls are
     * remote, so both are routed by prefix.
     */
    fun step(reply: String, registry: ToolRegistry): ToolStep {
        val call = parse(reply) ?: return ToolStep.Answer(reply.trim())
        return when (ToolRouter.kindOf(call.name)) {
            StepKind.SKILL -> ToolStep.Call(call, mutating = false)
            StepKind.MCP -> ToolStep.Call(call, mutating = true)
            StepKind.LOCAL -> {
                val tool = registry.get(call.name) ?: return ToolStep.Answer(reply.trim())
                ToolStep.Call(call, tool.mutating)
            }
        }
    }

    /** Parses the first tool call in [reply], or null. */
    fun parse(reply: String): ToolCall? {
        val candidate = fence.find(reply)?.groupValues?.get(1) ?: reply
        val element = runCatching { json.parseToJsonElement(candidate.trim()) }.getOrNull()
            ?: firstObject(candidate)
            ?: return null
        return callFrom(element)
    }

    /** Finds the first call anywhere in a JSON value. */
    private fun callFrom(element: JsonElement): ToolCall? = when (element) {
        is JsonArray -> element.firstNotNullOfOrNull { callFrom(it) }
        is JsonObject -> directCall(element)
            ?: (element["tool_calls"] as? JsonArray)?.firstNotNullOfOrNull { callFrom(it) }
            ?: (element["function"] as? JsonObject)?.let { callFrom(it) }
        else -> null
    }

    /** Reads a call from an object that is itself a call. */
    private fun directCall(element: JsonObject): ToolCall? {
        val explicit = (element["tool"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
        val aliased = (element["name"] as? JsonPrimitive)?.contentOrNull
            ?.takeIf { it.isNotBlank() && argumentKeys.any(element::containsKey) }
        val name = explicit ?: aliased ?: return null
        return ToolCall(name, arguments(element))
    }

    /** Reads an arguments object, also when it arrives as a JSON string. */
    private fun arguments(element: JsonObject): Map<String, String> {
        val raw = argumentKeys.firstNotNullOfOrNull { element[it] }
        val objectValue = when (raw) {
            is JsonObject -> raw
            is JsonPrimitive -> runCatching {
                json.parseToJsonElement(raw.content) as? JsonObject
            }.getOrNull()
            else -> null
        } ?: return emptyMap()
        return objectValue.entries.associate { (key, value) ->
            key to ((value as? JsonPrimitive)?.contentOrNull ?: value.toString())
        }
    }

    /** Tries each balanced {...} slice until one parses. */
    private fun firstObject(text: String): JsonElement? {
        var start = text.indexOf('{')
        while (start >= 0) {
            var depth = 0
            for (index in start until text.length) {
                when (text[index]) {
                    '{' -> depth += 1
                    '}' -> {
                        depth -= 1
                        if (depth == 0) {
                            val parsed = runCatching {
                                json.parseToJsonElement(text.substring(start, index + 1))
                            }.getOrNull()
                            if (parsed != null) return parsed
                            break
                        }
                    }
                }
            }
            start = text.indexOf('{', start + 1)
        }
        return null
    }
}
