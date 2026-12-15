package com.tumbil.core.rules

import com.tumbil.core.Fixtures
import com.tumbil.core.model.DealStage
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** Matching stock against buyer wants. */
class MatchingRulesTest {

    @Test
    fun `exact serial wins over category`() {
        val stock = Fixtures.stock(serial = "SN-9")
        val deal = Fixtures.deal(category = com.tumbil.core.model.ApplianceCategory.OVEN, serial = "SN-9")
        assertEquals(listOf(deal), MatchingRules.matchingDeals(stock, listOf(deal)))
    }

    @Test
    fun `category and model substring match`() {
        val stock = Fixtures.stock(name = "Westinghouse 350L fridge")
        val wanted = Fixtures.deal(model = "westinghouse")
        val otherModel = Fixtures.deal(id = "d2", model = "samsung")
        assertEquals(listOf(wanted), MatchingRules.matchingDeals(stock, listOf(wanted, otherModel)))
    }

    @Test
    fun `sold and lost deals are ignored`() {
        val stock = Fixtures.stock()
        val sold = Fixtures.deal().copy(stage = DealStage.SOLD)
        val lost = Fixtures.deal(id = "d2").copy(stage = DealStage.LOST)
        assertEquals(emptyList<Any>(), MatchingRules.matchingDeals(stock, listOf(sold, lost)))
    }

    @Test
    fun `different category does not match`() {
        val stock = Fixtures.stock(category = com.tumbil.core.model.ApplianceCategory.WASHER)
        val deal = Fixtures.deal(category = com.tumbil.core.model.ApplianceCategory.FRIDGE)
        assertEquals(emptyList<Any>(), MatchingRules.matchingDeals(stock, listOf(deal)))
    }
}
