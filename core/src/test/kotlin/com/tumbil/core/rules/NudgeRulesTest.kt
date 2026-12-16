package com.tumbil.core.rules

import com.tumbil.core.Fixtures
import com.tumbil.core.model.CatalogPart
import com.tumbil.core.model.Conversation
import com.tumbil.core.model.DealStage
import com.tumbil.core.model.Money
import com.tumbil.core.model.Message
import com.tumbil.core.model.MessageDirection
import com.tumbil.core.model.StockStatus
import com.tumbil.core.model.Warranty
import com.tumbil.core.model.WarrantyClaim
import com.tumbil.core.model.WarrantyStatus
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Prioritized nudges. */
class NudgeRulesTest {

    private val now = Fixtures.at

    @Test
    fun `an empty workspace has no nudges`() {
        assertTrue(NudgeRules.build(now).isEmpty())
    }

    @Test
    fun `a deposit without a handover is the top nudge`() {
        val deal = Fixtures.deal().copy(stage = DealStage.DEPOSIT, deposit = Money.of(100))
        val low = CatalogPart("p1", "Seal", stockQty = 0)
        val nudges = NudgeRules.build(now, deals = listOf(deal), catalogParts = listOf(low))
        assertEquals(NudgeKind.HANDOVER, nudges.first().kind)
        assertEquals(deal.id, nudges.first().refId)
        assertEquals(NudgeKind.LOW_PARTS, nudges.last().kind)
    }

    @Test
    fun `a waiting buyer respects the SLA`() {
        val conversation = Conversation("c1", "Sam", lastMessageAt = now)
        val early = Message("m1", "c1", MessageDirection.INBOUND, "Hello", now - 5.minutes)
        val late = early.copy(at = now - 20.minutes)
        assertTrue(NudgeRules.build(now, conversations = listOf(conversation), messages = listOf(early)).isEmpty())
        assertEquals(1, NudgeRules.build(now, conversations = listOf(conversation), messages = listOf(late)).size)
    }

    @Test
    fun `claims, stale listings and aging stock are detected`() {
        val warranty = Warranty(
            "w1", "s1", "d1", soldAt = now - 10.days, warrantyUntil = now + 80.days,
            status = WarrantyStatus.CLAIMED,
        )
        val claim = WarrantyClaim("c1", "w1", now, "Not cooling")
        val listed = Fixtures.stock().copy(status = StockStatus.LISTED, createdAt = now - 20.days)
        val aging = Fixtures.stock(id = "s9", name = "Old washer").copy(createdAt = now - 40.days)
        val kinds = NudgeRules.build(
            now,
            stock = listOf(listed, aging),
            warranties = listOf(warranty),
            claims = listOf(claim),
        ).map { it.kind }.toSet()
        assertTrue(NudgeKind.WARRANTY_CLAIM in kinds)
        assertTrue(NudgeKind.STALE_LISTING in kinds)
        assertTrue(NudgeKind.AGING_STOCK in kinds)
    }

    @Test
    fun `the limit keeps the most urgent`() {
        val parts = (1..5).map { CatalogPart("p$it", "Part $it", stockQty = 0) }
        assertEquals(2, NudgeRules.build(now, catalogParts = parts, limit = 2).size)
    }
}
