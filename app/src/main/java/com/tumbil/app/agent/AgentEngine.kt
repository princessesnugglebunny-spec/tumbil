package com.tumbil.app.agent

import android.content.Context
import com.tumbil.app.agent.accessibility.ActionExecutor
import com.tumbil.app.agent.accessibility.ScreenReader
import com.tumbil.app.agent.accessibility.TumbilAccessibilityService
import com.tumbil.core.agent.SessionTrust
import com.tumbil.core.skills.SkillEngine
import com.tumbil.core.skills.SkillMatch
import com.tumbil.core.skills.fillVariables

/**
 * Plans and executes a phone-control task.
 *
 * A matching skill can run on its own (with confirmations) or give the model a
 * concrete plan. With a model configured, the plan is generated from the
 * command, the screen and the matched skill; without one, a matched skill is
 * executed directly.
 */
class AgentEngine(
    private val context: Context,
    private val llm: LlmClient,
    private val skills: SkillEngine? = null,
    private val trust: SessionTrust = SessionTrust(),
    private val confirm: suspend (String, String) -> ConfirmChoice,
) {

    /** Runs [command], reporting progress through [onState]. */
    suspend fun run(command: String, onState: (String) -> Unit): Result<String> {
        val service = TumbilAccessibilityService.current()
            ?: return Result.failure(IllegalStateException("Turn on the Tumbil accessibility service first"))
        val executor = ActionExecutor(service, context)
        val skillEngine = skills
        val skillMatch = skillEngine?.find(command)

        if (!llm.isConfigured()) {
            return if (skillMatch == null) {
                Result.failure(IllegalStateException("Add an LLM provider in Settings first"))
            } else {
                runSkill(executor, skillMatch, onState)
            }
        }

        val reader = ScreenReader(service)
        val screen = reader.screenText().take(4000)
        onState("Thinking\u2026")
        val skillContext = skillMatch?.let { match -> skillEngine?.context(match) }
        val userMessage = buildString {
            append("COMMAND: $command\n\nCURRENT SCREEN:\n$screen")
            if (skillContext != null) {
                append("\n\nMATCHED SKILL\n")
                append(skillContext)
            }
        }
        val response = llm.complete(SYSTEM_PROMPT, userMessage)
            .getOrElse { return Result.failure(it) }
        val actions = runCatching { ActionPlanParser.parse(response) }
            .getOrElse { return Result.failure(it) }
        actions.firstOrNull { it.action == "error" }?.let { error ->
            return Result.failure(IllegalStateException(error.message ?: "The agent refused the task"))
        }
        if (actions.isEmpty()) return Result.success("Nothing to do")
        for ((index, action) in actions.withIndex()) {
            if (!allowed("Step ${index + 1} of ${actions.size}: ${action.describe()}. Allow?", action)) {
                return Result.failure(IllegalStateException("Stopped by you"))
            }
            onState("Step ${index + 1}/${actions.size}: ${action.describe()}")
            val result = executor.execute(action)
            if (!result.ok) return Result.failure(IllegalStateException(result.message))
        }
        return Result.success("Done")
    }

    /** Executes a matched skill's action template with confirmations. */
    private suspend fun runSkill(
        executor: ActionExecutor,
        match: SkillMatch,
        onState: (String) -> Unit,
    ): Result<String> {
        val actions = match.skill.actionTemplate.map { action ->
            AgentAction(
                action = action.action,
                text = action.text?.let { fillVariables(it, match.variables) },
                value = action.value?.let { fillVariables(it, match.variables) },
                packageName = action.packageName,
                label = action.label,
                timeoutMs = action.timeoutMs ?: 3000,
            )
        }
        if (actions.isEmpty()) {
            return Result.failure(IllegalStateException("${match.skill.name} has no actions"))
        }
        for ((index, action) in actions.withIndex()) {
            if (!allowed("${match.skill.name}, step ${index + 1}: ${action.describe()}. Allow?", action)) {
                return Result.failure(IllegalStateException("Stopped by you"))
            }
            onState("${match.skill.name}: ${action.describe()}")
            val result = executor.execute(action)
            if (!result.ok) return Result.failure(IllegalStateException(result.message))
        }
        return Result.success(match.skill.successVerification.ifBlank { "Done" })
    }

    /** Returns true when [action] is safe or the operator allows it. */
    private suspend fun allowed(message: String, action: AgentAction): Boolean {
        if (!action.isRisky()) return true
        if (!trust.needsConfirmation(action.action)) return true
        return when (confirm(message, action.action)) {
            ConfirmChoice.ALLOW -> true
            ConfirmChoice.ALWAYS -> {
                trust.trust(action.action)
                true
            }
            ConfirmChoice.DENY -> false
        }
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

/** What the operator chose when asked to confirm an action. */
enum class ConfirmChoice { ALLOW, ALWAYS, DENY }
