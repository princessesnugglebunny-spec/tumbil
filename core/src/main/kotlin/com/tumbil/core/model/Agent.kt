package com.tumbil.core.model

import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable

/** One message in an agent conversation. */
@Serializable
data class AgentMessage(
    val role: AgentRole,
    val content: String,
    val at: Instant,
)

/** What the agent can see when it is asked to help. */
@Serializable
data class AgentContext(
    val jobId: String? = null,
    val stockId: String? = null,
    val dealId: String? = null,
    val conversationId: String? = null,
    val screenText: String? = null,
)

/** A deterministic first-pass answer from the rule provider. */
@Serializable
data class AgentReply(
    val intent: AgentIntent,
    val text: String,
    val suggestions: List<String> = emptyList(),
    val proposedTool: String? = null,
)

/** Audit record for one agent turn. */
@Serializable
data class AgentRun(
    val id: String,
    val intent: AgentIntent,
    val provider: String,
    val userMessage: String,
    val reply: String,
    val at: Instant,
    val toolCalls: List<String> = emptyList(),
    val suggestions: List<String> = emptyList(),
)

/** A mutating tool call waiting for human approval. */
@Serializable
data class ActionProposal(
    val id: String,
    val runId: String?,
    val toolName: String,
    val summary: String,
    val arguments: Map<String, String> = emptyMap(),
    val status: ProposalStatus = ProposalStatus.PENDING,
    val createdAt: Instant,
    val executedAt: Instant? = null,
    val result: String? = null,
)

/** A fact the agent noticed and is waiting to remember. */
@Serializable
data class MemoryCandidate(
    val id: String,
    val key: String,
    val value: String,
    val source: String = "",
    val at: Instant,
)

/** A durable fact the agent remembers about the operator or workshop. */
@Serializable
data class MemoryFact(
    val key: String,
    val value: String,
    val updatedAt: Instant,
)

/** Per-tool autonomy switches. Everything is off unless the operator opts in. */
@Serializable
data class AutonomySettings(
    val autopilotTools: Set<String> = emptySet(),
) {
    /** Returns true when [toolName] may run without an approval card. */
    fun isAutopilot(toolName: String): Boolean = toolName in autopilotTools
}
