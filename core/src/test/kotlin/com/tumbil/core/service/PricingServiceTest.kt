package com.tumbil.core.service

import com.tumbil.core.TestWorld
import com.tumbil.core.model.ApplianceCategory
import com.tumbil.core.model.MarketplaceCard
import com.tumbil.core.model.Money
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

/** Evidence gathering for price suggestions. */
class PricingServiceTest {

    private val world = TestWorld()

    @Test
    fun `sold deals of the same category are comparables`() {
        val fridge = world.stock.add("Fridge", Money.of(120), category = ApplianceCategory.FRIDGE, salePrice = Money.of(450))
        val fridgeDeal = world.deals.create("Sam", ApplianceCategory.FRIDGE)
        world.deals.linkStock(fridgeDeal.id, fridge.id)
        world.deals.sell(fridgeDeal.id, Money.of(450))

        val oven = world.stock.add("Oven", Money.of(100), category = ApplianceCategory.OVEN)
        val ovenDeal = world.deals.create("Alex", ApplianceCategory.OVEN)
        world.deals.linkStock(ovenDeal.id, oven.id)
        world.deals.sell(ovenDeal.id, Money.of(300))

        val suggestion = world.pricing.suggestFor(fridge.id)
        assertEquals(1, suggestion.sampleSize)
        assertEquals(Money.of(450), suggestion.suggested)
    }

    @Test
    fun `Sniper prices for the same category count`() {
        val fridge = world.stock.add("Fridge", Money.of(120), category = ApplianceCategory.FRIDGE)
        world.sniper.addSearch("Fridges", "fridge", category = ApplianceCategory.FRIDGE)
        world.sniper.recordCards(
            listOf(MarketplaceCard("1", "Westinghouse fridge", Money.of(500), null, "https://x/1")),
        )
        val suggestion = world.pricing.suggestFor(fridge.id)
        assertEquals(1, suggestion.sampleSize)
    }

    @Test
    fun `unknown stock is rejected`() {
        assertThrows(IllegalArgumentException::class.java) { world.pricing.suggestFor("missing") }
    }
}
