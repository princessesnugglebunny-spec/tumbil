package com.tumbil.app.agent

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** One atomic action the agent can execute on the phone. */
@Serializable
data class AgentAction(
    val action: String,
    val text: String? = null,
    val value: String? = null,
    @SerialName("package") val packageName: String? = null,
    val label: String? = null,
    val x: Int? = null,
    val y: Int? = null,
    val direction: String? = null,
    val distance: String? = null,
    val message: String? = null,
    @SerialName("timeout_ms") val timeoutMs: Int = 3000,
) {
    /** True when the action can change data and needs confirmation. */
    fun isRisky(): Boolean = action in RISKY

    /** Human description for the confirmation card. */
    fun describe(): String = when (action) {
        "tap" -> "tap \"${text.orEmpty()}\""
        "tap_coords" -> "tap at ($x, $y)"
        "long_press" -> "long press \"${text.orEmpty()}\""
        "type" -> "type \"${value.orEmpty()}\""
        "clear_type" -> "clear the field and type \"${value.orEmpty()}\""
        "open_app" -> "open ${label ?: packageName ?: "an app"}"
        "swipe" -> "swipe ${direction.orEmpty()}"
        "scroll" -> "scroll ${direction.orEmpty()}"
        else -> action
    }

    companion object {
        /** Actions that need a confirmation before running. */
        val RISKY = setOf("tap", "tap_coords", "long_press", "type", "clear_type")
    }
}

/** Parses the model's JSON action plan, tolerating prose or fences around it. */
object ActionPlanParser {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    /** Extracts and decodes the first JSON array in [raw]. */
    fun parse(raw: String): List<AgentAction> {
        val start = raw.indexOf('[')
        val end = raw.lastIndexOf(']')
        require(start >= 0 && end > start) { "The model did not return an action plan" }
        val slice = raw.substring(start, end + 1)
        return json.decodeFromString(ListSerializer(AgentAction.serializer()), slice)
    }
}
