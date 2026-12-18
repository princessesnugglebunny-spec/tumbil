package com.tumbil.core.rules

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Buyer history: trust, penalties and the risk bands. */
class BuyerReliabilityRulesTest {

    @Test
    fun `a new buyer is neutral`() {
        val buyer = BuyerReliabilityRules.assess()
        assertEquals(BuyerReliabilityRules.BASE, buyer.score)
        assertEquals(BuyerRisk.OK, buyer.risk)
        assertEquals(listOf("no history yet"), buyer.reasons)
    }

    @Test
    fun `completed deals and replies build trust`() {
        val buyer = BuyerReliabilityRules.assess(
            completedDeals = 4, messages = 4, replies = 3,
        )
        assertEquals(90, buyer.score)
        assertEquals(BuyerRisk.TRUSTED, buyer.risk)
        assertTrue(buyer.reasons.contains("4 completed deals"))
        assertTrue(buyer.reasons.contains("replies to most messages"))
    }

    @Test
    fun `no-shows sink a buyer`() {
        val buyer = BuyerReliabilityRules.assess(noShows = 2)
        assertEquals(BuyerRisk.RISK, buyer.risk)
        assertTrue(buyer.reasons.contains("2 no-shows"))
    }

    @Test
    fun `cancellations are a caution`() {
        val buyer = BuyerReliabilityRules.assess(cancelledDeals = 3)
        assertEquals(BuyerRisk.CAUTION, buyer.risk)
    }

    @Test
    fun `silence costs`() {
        val buyer = BuyerReliabilityRules.assess(messages = 5, replies = 0)
        assertEquals(38, buyer.score)
        assertTrue(buyer.reasons.contains("never replies"))
    }

    @Test
    fun `negative inputs are rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            BuyerReliabilityRules.assess(noShows = -1)
        }
    }
}
