package com.tumbil.core.rules

import com.tumbil.core.Fixtures
import com.tumbil.core.model.Conversation
import com.tumbil.core.model.DealStage
import com.tumbil.core.model.Money
import com.tumbil.core.model.Message
import com.tumbil.core.model.MessageDirection
import com.tumbil.core.model.Warranty
import com.tumbil.core.model.WarrantyClaim
import com.tumbil.core.model.WarrantyStatus
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Proposals the agent makes on its own initiative. */
class ProactiveRulesTest {

    private val now = Fixtures.at

    @Test
    fun `nothing waiting means nothing proposed`() {
        assertTrue(ProactiveRules.build(now).isEmpty())
    }

    @Test
    fun `a deposit without a handover proposes a follow-up`() {
        val deal = Fixtures.deal().copy(stage = DealStage.DEPOSIT, deposit = Money.of(100))
        val action = ProactiveRules.build(now, deals = listOf(deal)).single()
        assertEquals("followup.create", action.toolName)
        assertTrue(action.summary.contains(deal.buyerName))
        assertEquals(deal.id, action.arguments["dealId"])
        assertTrue(action.arguments["dueAt"]!!.isNotBlank())
    }

    @Test
    fun `an unresolved claim proposes a follow-up`() {
        val warranty = Warranty(
            "w1", "s1", "d1", soldAt = now, warrantyUntil = now + 30.days, status = WarrantyStatus.CLAIMED,
        )
        val claim = WarrantyClaim("c1", "w1", now, "Not cooling")
        assertEquals(1, ProactiveRules.build(now, warranties = listOf(warranty), claims = listOf(claim)).size)
        val resolved = claim.copy(resolution = "Gas top-up")
        assertTrue(ProactiveRules.build(now, warranties = listOf(warranty), claims = listOf(resolved)).isEmpty())
    }

    @Test
    fun `a waiting buyer proposes a reply`() {
        val conversation = Conversation("c1", "Sam", lastMessageAt = now)
        val late = Message("m1", "c1", MessageDirection.INBOUND, "Hello?", now - 20.minutes)
        val early = late.copy(at = now - 2.minutes)
        assertEquals(1, ProactiveRules.build(now, conversations = listOf(conversation), messages = listOf(late)).size)
        assertTrue(ProactiveRules.build(now, conversations = listOf(conversation), messages = listOf(early)).isEmpty())
    }

    @Test
    fun `duplicates collapse and the limit applies`() {
        val conversations = (1..4).map { Conversation("c$it", "Buyer $it", lastMessageAt = now) }
        val messages = conversations.map { Message("m-${it.id}", it.id, MessageDirection.INBOUND, "hi", now - 30.minutes) }
        val actions = ProactiveRules.build(now, conversations = conversations, messages = messages, limit = 2)
        assertEquals(2, actions.size)
        assertEquals(actions.map { it.summary }.distinct().size, actions.size)
        assertThrows(IllegalArgumentException::class.java) { ProactiveRules.build(now, limit = 0) }
    }

    @Test
    fun `already pending actions are not queued twice`() {
        val deal = Fixtures.deal().copy(stage = DealStage.DEPOSIT, deposit = Money.of(100))
        val actions = ProactiveRules.build(now, deals = listOf(deal))
        val queued = com.tumbil.core.model.ActionProposal(
            id = "p1",
            runId = null,
            toolName = actions.single().toolName,
            summary = actions.single().summary,
            arguments = actions.single().arguments,
            status = com.tumbil.core.model.ProposalStatus.PENDING,
            createdAt = now,
        )
        assertEquals(1, ProactiveRules.pending(actions, emptyList()).size)
        assertTrue(ProactiveRules.pending(actions, listOf(queued)).isEmpty())
        val done = queued.copy(status = com.tumbil.core.model.ProposalStatus.EXECUTED)
        assertEquals(1, ProactiveRules.pending(actions, listOf(done)).size)
    }
}
