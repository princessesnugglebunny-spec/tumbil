package com.tumbil.core.rules

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** The retro only claims what the counts support. */
class AgentRetroRulesTest {

    @Test
    fun `a quiet week says so`() {
        val retro = AgentRetroRules.retro(RetroInput())
        assertEquals("A quiet week", retro.headline)
        assertTrue(retro.wins.isEmpty())
        assertTrue(retro.prune.isEmpty())
        assertTrue(retro.next.contains("Ask the agent something to start the record"))
    }

    @Test
    fun `a busy week lists its wins`() {
        val retro = AgentRetroRules.retro(
            RetroInput(
                runs = 12,
                proposalsApproved = 8,
                proposalsRejected = 1,
                memoriesKept = 6,
                memoriesPending = 2,
                skillProposals = 2,
            ),
        )
        assertEquals("12 runs, 8 approved, 6 memories", retro.headline)
        assertTrue(retro.wins.contains("8 proposals approved"))
        assertTrue(retro.wins.contains("2 skill proposals ready"))
        assertTrue(retro.wins.contains("Approvals are landing (88%)"))
        assertTrue(retro.prune.isEmpty())
    }

    @Test
    fun `a long queue and weak approvals are pruned`() {
        val retro = AgentRetroRules.retro(
            RetroInput(runs = 6, proposalsApproved = 1, proposalsRejected = 5, memoriesPending = 9),
        )
        assertTrue(retro.prune.contains("Memory queue is long: review 9 candidates"))
        assertTrue(retro.prune.contains("More proposals rejected than approved: tighten the prompt"))
        assertTrue(retro.next.contains("Clear the memory queue"))
    }

    @Test
    fun `no skill proposal means no accept step`() {
        val retro = AgentRetroRules.retro(RetroInput(runs = 10))
        assertTrue(retro.next.none { it.startsWith("Accept one skill") })
    }

    @Test
    fun `negative counts are rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            AgentRetroRules.retro(RetroInput(proposalsRejected = -1))
        }
    }
}
