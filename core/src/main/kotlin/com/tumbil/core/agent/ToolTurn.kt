package com.tumbil.core.agent

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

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
    fun describe(tools: List<Tool>): String = buildString {
        appendLine("TOOLS: you may call one of these before answering.")
        tools.forEach { tool ->
            appendLine("- ${tool.name}: ${tool.description}${if (tool.mutating) " (needs the operator's approval)" else ""}")
        }
        appendLine("To call a tool reply with ONLY this JSON: {\"tool\":\"<name>\",\"arguments\":{\"key\":\"value\"}}")
        append("Otherwise answer normally.")
    }
}

/**
 * Reads a model reply as either a tool call or an answer.
 *
 * A call is only accepted when the named tool exists; anything else is shown
 * to the operator as an ordinary answer.
 */
object ToolTurnParser {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val fence = Regex("```(?:json)?\\s*(.*?)\\s*```", RegexOption.DOT_MATCHES_ALL)

    /** Returns the step for [reply] against [registry]. */
    fun step(reply: String, registry: ToolRegistry): ToolStep {
        val call = parse(reply) ?: return ToolStep.Answer(reply.trim())
        val tool = registry.get(call.name) ?: return ToolStep.Answer(reply.trim())
        return ToolStep.Call(call, tool.mutating)
    }

    /** Parses a tool-call object from text (plain, fenced or surrounded by prose). */
    fun parse(reply: String): ToolCall? {
        val candidate = fence.find(reply)?.groupValues?.get(1) ?: reply
        val start = candidate.indexOf('{')
        val end = candidate.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        val element = runCatching {
            json.parseToJsonElement(candidate.substring(start, end + 1)).jsonObject
        }.getOrNull() ?: return null
        val name = element["tool"]?.jsonPrimitive?.contentOrNull ?: return null
        val arguments = element["arguments"]?.jsonObject?.entries?.associate { (key, value) ->
            key to (value.jsonPrimitive.contentOrNull ?: value.toString())
        } ?: emptyMap()
        return ToolCall(name, arguments)
    }
}
