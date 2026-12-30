package com.tumbil.app.ui.screens

import com.tumbil.core.agent.CopilotLoopGuard
import kotlinx.coroutines.CompletableDeferred

/** One line in the Copilot transcript. */
internal data class ChatLine(
    val text: String,
    val fromUser: Boolean,
    val kind: String = com.tumbil.core.model.CopilotLineKind.TEXT,
    val detail: String = "",
)

/** Conversation state needed to resume after an approval. */
internal data class Resume(
    val question: String,
    val scratch: String,
    val proposalId: String,
    val guard: CopilotLoopGuard = CopilotLoopGuard(),
)

/** One visible step of the agent's plan. */
internal data class PlanStep(val label: String, val done: Boolean = false, val failed: Boolean = false)

/** An MCP call waiting for the operator's confirmation. */
internal data class McpPrompt(
    val name: String,
    val decision: CompletableDeferred<Boolean>,
)
