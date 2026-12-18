package com.tumbil.core.rules

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Repetition becomes a skill proposal, noise does not. */
class SkillPromotionRulesTest {

    @Test
    fun `a repeated sequence is proposed`() {
        val sequence = listOf("stock.search", "stock.setPrice")
        val proposals = SkillPromotionRules.propose(List(3) { sequence })
        val proposal = proposals.single()
        assertEquals(sequence, proposal.toolIds)
        assertEquals(3, proposal.occurrences)
        assertEquals(80, proposal.confidence)
        assertEquals("stock.search then stock.setPrice", proposal.name)
    }

    @Test
    fun `two repeats are not enough`() {
        val sequence = listOf("stock.search", "stock.setPrice")
        assertTrue(SkillPromotionRules.propose(List(2) { sequence }).isEmpty())
    }

    @Test
    fun `single-call runs are ignored`() {
        assertTrue(SkillPromotionRules.propose(List(5) { listOf("stock.search") }).isEmpty())
    }

    @Test
    fun `confidence is capped`() {
        val sequence = listOf("a", "b")
        assertEquals(95, SkillPromotionRules.propose(List(9) { sequence }).single().confidence)
    }

    @Test
    fun `the strongest sequence comes first`() {
        val rare = listOf("a", "b")
        val common = listOf("c", "d")
        val proposals = SkillPromotionRules.propose(List(3) { rare } + List(5) { common })
        assertEquals(common, proposals.first().toolIds)
        assertEquals(rare, proposals.last().toolIds)
    }

    @Test
    fun `blank tool ids are dropped`() {
        assertTrue(SkillPromotionRules.propose(List(3) { listOf("a", "", "b") }).isEmpty())
        assertEquals(
            listOf("a", "b"),
            SkillPromotionRules.propose(List(3) { listOf("a", "b") }).single().toolIds,
        )
    }
}
