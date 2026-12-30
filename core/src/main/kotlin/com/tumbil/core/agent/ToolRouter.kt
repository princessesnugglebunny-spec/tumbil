package com.tumbil.core.agent

import com.tumbil.core.bridge.BridgeToolCatalog
import com.tumbil.core.mcp.McpTool
import com.tumbil.core.skills.Skill

/** How a callable step is executed. */
enum class StepKind { LOCAL, SKILL, MCP }

/** One step the model may call. */
data class CallableStep(
    val name: String,
    val description: String,
    val kind: StepKind,
    val mutating: Boolean,
)

/** Routes model calls to the local tool registry, skills or MCP. */
object ToolRouter {

    /** Prefix for skill steps (`skill.<id>`). */
    const val SKILL_PREFIX = "skill."

    /** Prefix for MCP steps (`mcp.<tool name>`). */
    const val MCP_PREFIX = "mcp."

    /** Classifies a call name. */
    fun kindOf(name: String): StepKind = when {
        name.startsWith(SKILL_PREFIX) -> StepKind.SKILL
        name.startsWith(MCP_PREFIX) -> StepKind.MCP
        else -> StepKind.LOCAL
    }

    /** Builds the offered steps from local tools, skills and MCP tools. */
    fun steps(
        tools: List<Tool>,
        skills: List<Skill> = emptyList(),
        mcpTools: List<McpTool> = emptyList(),
    ): List<CallableStep> = buildList {
        tools.forEach { add(CallableStep(it.name, it.description, StepKind.LOCAL, it.mutating)) }
        skills.forEach {
            add(CallableStep(SKILL_PREFIX + it.id, "Plan with ${it.name}", StepKind.SKILL, mutating = false))
        }
        mcpTools.forEach {
            val mutating = if (BridgeToolCatalog.all().any { tool -> tool.name == it.name }) {
                BridgeToolCatalog.isMutating(it.name)
            } else {
                true
            }
            add(
                CallableStep(
                    MCP_PREFIX + it.name,
                    it.description.ifBlank { "MCP tool ${it.name}" },
                    StepKind.MCP,
                    mutating = mutating,
                ),
            )
        }
    }

    /** Describes [steps] for a system prompt. */
    fun describe(steps: List<CallableStep>): String = buildString {
        appendLine("TOOLS: you may call one of these before answering.")
        steps.forEach { step ->
            val suffix = when {
                step.mutating && step.kind == StepKind.MCP -> " (remote, asks first)"
                step.mutating -> " (needs the operator's approval)"
                step.kind == StepKind.SKILL -> " (returns a plan)"
                else -> ""
            }
            appendLine("- ${step.name}: ${step.description}$suffix")
        }
        appendLine("To call a tool reply with ONLY this JSON: {\"tool\":\"<name>\",\"arguments\":{\"key\":\"value\"}}")
        append("Otherwise answer normally.")
    }
}
