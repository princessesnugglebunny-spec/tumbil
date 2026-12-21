package com.tumbil.core.bridge

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Marketplace threads are included, personal ones are not. */
class MarketplaceThreadRulesTest {

    @Test
    fun `a marketplace marker is enough`() {
        assertTrue(MarketplaceThreadRules.isMarketplace("Marketplace listing"))
        assertTrue(MarketplaceThreadRules.isMarketplace("Sam", "sent from buy and sell"))
    }

    @Test
    fun `a known stock name is enough`() {
        assertTrue(
            MarketplaceThreadRules.isMarketplace(
                threadTitle = "Sam",
                lastMessage = "Is the Westinghouse 420L still there?",
                stockNames = listOf("Westinghouse 420L fridge"),
            ),
        )
    }

    @Test
    fun `one word of a stock name is not enough`() {
        assertFalse(
            MarketplaceThreadRules.isMarketplace(
                threadTitle = "Mum",
                lastMessage = "my fridge is broken",
                stockNames = listOf("Westinghouse 420L fridge"),
            ),
        )
    }

    @Test
    fun `an appliance and a price is enough`() {
        assertTrue(MarketplaceThreadRules.isMarketplace("Sam", "will you take \$200 for the washing machine"))
    }

    @Test
    fun `a personal chat about money is not marketplace`() {
        assertFalse(MarketplaceThreadRules.isMarketplace("Mum", "can you lend me \$50"))
        assertFalse(MarketplaceThreadRules.isMarketplace("Sam", "dinner was \$80"))
    }

    @Test
    fun `an empty thread is not marketplace`() {
        assertFalse(MarketplaceThreadRules.isMarketplace(""))
    }
}
