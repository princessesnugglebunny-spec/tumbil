package com.tumbil.core.agent

import com.tumbil.core.model.ActionProposal
import com.tumbil.core.model.AgentIntent
import com.tumbil.core.model.AgentRun
import com.tumbil.core.model.ProposalStatus

/** What the agent has learned from its own history. */
data class AgentPatterns(
    val topTools: List<String> = emptyList(),
    val topIntents: List<AgentIntent> = emptyList(),
    val approvalRate: Double = 0.0,
)

/**
 * Turns agent history into patterns and suggestions.
 *
 * Only executed proposals count as accepted tools; rejected ones still count
 * against the approval rate.
 */
object PatternLearning {

    /** Summarises [runs] and [proposals], keeping the [limit] strongest of each. */
    fun learn(
        runs: List<AgentRun>,
        proposals: List<ActionProposal>,
        limit: Int = 3,
    ): AgentPatterns {
        require(limit > 0) { "Limit must be positive" }
        val executed = proposals.filter { it.status == ProposalStatus.EXECUTED }
        val topTools = executed
            .groupingBy { it.toolName }
            .eachCount()
            .entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(limit)
            .map { it.key }
        val topIntents = runs
            .groupingBy { it.intent }
            .eachCount()
            .entries
            .sortedWith(compareByDescending<Map.Entry<AgentIntent, Int>> { it.value }.thenBy { it.key.name })
            .take(limit)
            .map { it.key }
        val approvalRate = if (proposals.isEmpty()) 0.0 else executed.size.toDouble() / proposals.size
        return AgentPatterns(topTools, topIntents, approvalRate)
    }

    /** Short suggestions built from [patterns]. */
    fun suggestions(patterns: AgentPatterns): List<String> = buildList {
        patterns.topTools.forEach { add("Try $it") }
        patterns.topIntents.forEach { add("Ask about ${it.label}") }
    }
}
