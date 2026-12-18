package com.tumbil.core.service

import com.tumbil.core.TestWorld
import com.tumbil.core.model.Money
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

/** The pricing service exposes the market position for a stock item. */
class PricingPositionTest {

    private val world = TestWorld()

    @Test
    fun `an unpriced or uncomparable item has no position`() {
        val priced = world.stock.add(name = "Fridge", purchaseCost = Money.of(100), salePrice = Money.of(250))
        assertNull(world.pricing.positionFor(priced.id))
        val unpriced = world.stock.add(name = "Washer", purchaseCost = Money.of(50))
        assertNull(world.pricing.positionFor(unpriced.id))
    }

    @Test
    fun `an unknown item is an error`() {
        assertThrows(IllegalArgumentException::class.java) { world.pricing.positionFor("nope") }
    }
}
