package com.tumbil.core.agent

import com.tumbil.core.Fixtures
import com.tumbil.core.model.ActionProposal
import com.tumbil.core.model.AgentIntent
import com.tumbil.core.model.AgentRun
import com.tumbil.core.model.ProposalStatus
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Learning from agent history. */
class PatternLearningTest {

    private fun run(id: String, intent: AgentIntent) =
        AgentRun(id, intent, "rule", "question", "answer", Fixtures.at)

    private fun proposal(id: String, tool: String, status: ProposalStatus) =
        ActionProposal(id, null, tool, "summary", emptyMap(), status, Fixtures.at)

    @Test
    fun `ranks executed tools and frequent intents`() {
        val patterns = PatternLearning.learn(
            runs = listOf(
                run("r1", AgentIntent.PRICE),
                run("r2", AgentIntent.PRICE),
                run("r3", AgentIntent.WARRANTY),
            ),
            proposals = listOf(
                proposal("p1", "deal.create", ProposalStatus.EXECUTED),
                proposal("p2", "deal.create", ProposalStatus.EXECUTED),
                proposal("p3", "stock.setPrice", ProposalStatus.EXECUTED),
                proposal("p4", "stock.setPrice", ProposalStatus.REJECTED),
            ),
        )
        assertEquals(listOf("deal.create", "stock.setPrice"), patterns.topTools)
        assertEquals(AgentIntent.PRICE, patterns.topIntents.first())
        assertEquals(0.75, patterns.approvalRate, 1e-9)
    }

    @Test
    fun `empty history has no patterns`() {
        val patterns = PatternLearning.learn(emptyList(), emptyList())
        assertTrue(patterns.topTools.isEmpty())
        assertTrue(patterns.topIntents.isEmpty())
        assertEquals(0.0, patterns.approvalRate)
    }

    @Test
    fun `limit keeps the strongest entries`() {
        val runs = listOf(
            run("r1", AgentIntent.PRICE),
            run("r2", AgentIntent.PRICE),
            run("r3", AgentIntent.WARRANTY),
        )
        assertEquals(1, PatternLearning.learn(runs, emptyList(), limit = 1).topIntents.size)
        assertThrows(IllegalArgumentException::class.java) {
            PatternLearning.learn(runs, emptyList(), limit = 0)
        }
    }

    @Test
    fun `suggestions name tools and intents`() {
        val patterns = AgentPatterns(
            topTools = listOf("deal.create"),
            topIntents = listOf(AgentIntent.PRICE),
        )
        assertEquals(listOf("Try deal.create", "Ask about price"), PatternLearning.suggestions(patterns))
    }
}
