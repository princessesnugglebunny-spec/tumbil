package com.tumbil.core.agent

import com.tumbil.core.Fixtures
import com.tumbil.core.TestWorld
import com.tumbil.core.model.AgentIntent
import com.tumbil.core.model.AgentRun
import com.tumbil.core.model.MemoryCandidate
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Recorded runs feed the skill proposal without changing anything. */
class AgentSkillProposalTest {

    private val world = TestWorld()

    private fun run(id: String, tools: List<String>) = AgentRun(
        id = id,
        intent = AgentIntent.entries.first(),
        provider = "rule",
        userMessage = "price it",
        reply = "done",
        at = Fixtures.at,
        toolCalls = tools,
    )

    @Test
    fun `repeated tool sequences become proposals`() {
        val sequence = listOf("stock.search", "stock.setPrice", "followup.create")
        repeat(3) { index -> world.agentRepo.saveRun(run("r$index", sequence)) }
        val proposal = world.agent.skillProposals().single()
        assertEquals(sequence, proposal.toolIds)
        assertEquals(3, proposal.occurrences)
    }

    @Test
    fun `one-off runs propose nothing`() {
        world.agentRepo.saveRun(run("r1", listOf("stock.search", "stock.setPrice")))
        assertTrue(world.agent.skillProposals().isEmpty())
    }

    @Test
    fun `the ledger counts what is waiting`() {
        assertTrue(world.agent.improvementLedger().entries.isEmpty())
        world.agentRepo.saveMemoryCandidate(
            MemoryCandidate("m1", "labour rate", "A\$25/h", source = "chat", at = Fixtures.at),
        )
        val ledger = world.agent.improvementLedger()
        assertEquals(1, ledger.pending)
        assertEquals("1 pending \u00b7 0 kept", ledger.headline)
    }

    @Test
    fun `a fresh agent gets a quiet retro`() {
        val retro = world.agent.retro()
        assertEquals("A quiet week", retro.headline)
        assertTrue(retro.next.isNotEmpty())
    }
}
