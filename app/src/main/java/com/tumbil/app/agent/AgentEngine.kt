package com.tumbil.app.agent

import android.content.Context
import com.tumbil.app.agent.accessibility.ActionExecutor
import com.tumbil.app.agent.accessibility.ScreenReader
import com.tumbil.app.agent.accessibility.TumbilAccessibilityService

/**
 * Plans and executes a phone-control task with the configured LLM.
 *
 * Every risky step is confirmed by [confirm] before it runs. The engine stops
 * at the first failure and reports what happened.
 */
class AgentEngine(
    private val context: Context,
    private val llm: LlmClient,
    private val confirm: suspend (String) -> Boolean,
) {

    /** Runs [command], reporting progress through [onState]. */
    suspend fun run(command: String, onState: (String) -> Unit): Result<String> {
        val service = TumbilAccessibilityService.current()
            ?: return Result.failure(IllegalStateException("Turn on the Tumbil accessibility service first"))
        if (!llm.isConfigured()) {
            return Result.failure(IllegalStateException("Add an LLM provider in Settings first"))
        }
        val reader = ScreenReader(service)
        val executor = ActionExecutor(service, context)
        val screen = reader.screenText().take(4000)
        onState("Thinking\u2026")
        val response = llm.complete(SYSTEM_PROMPT, "COMMAND: $command\n\nCURRENT SCREEN:\n$screen")
            .getOrElse { return Result.failure(it) }
        val actions = runCatching { ActionPlanParser.parse(response) }
            .getOrElse { return Result.failure(it) }
        actions.firstOrNull { it.action == "error" }?.let { error ->
            return Result.failure(IllegalStateException(error.message ?: "The agent refused the task"))
        }
        if (actions.isEmpty()) return Result.success("Nothing to do")
        for ((index, action) in actions.withIndex()) {
            if (action.isRisky() && !confirm("Step ${index + 1} of ${actions.size}: ${action.describe()}. Allow?")) {
                return Result.failure(IllegalStateException("Stopped by you"))
            }
            onState("Step ${index + 1}/${actions.size}: ${action.describe()}")
            val result = executor.execute(action)
            if (!result.ok) return Result.failure(IllegalStateException(result.message))
        }
        return Result.success("Done")
    }

    private companion object {
        val SYSTEM_PROMPT = """
            You are Tumbil, an Android assistant that can act on the phone.
            Reply with ONLY a JSON array of actions. No prose, no markdown.
            Available actions:
            open_app {"action":"open_app","package":"com.example","label":"App"}
            tap {"action":"tap","text":"visible label"}
            tap_coords {"action":"tap_coords","x":540,"y":960}
            long_press {"action":"long_press","text":"visible label"}
            type {"action":"type","value":"text"}
            swipe {"action":"swipe","direction":"up|down|left|right"}
            scroll {"action":"scroll","direction":"up|down"}
            press_back {"action":"press_back"}
            press_home {"action":"press_home"}
            wait_for {"action":"wait_for","text":"expected","timeout_ms":3000}
            read_screen {"action":"read_screen"}
            Rules: start complex tasks with open_app, add wait_for after opening,
            keep plans to 2-8 steps, never guess screen state, and refuse with
            [{"action":"error","message":"reason"}] when a task is unsafe.
        """.trimIndent()
    }
}
