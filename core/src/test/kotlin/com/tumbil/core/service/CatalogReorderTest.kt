package com.tumbil.core.service

import com.tumbil.core.TestWorld
import com.tumbil.core.model.Money
import com.tumbil.core.rules.ReorderUrgency
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** The parts catalogue exposes its reorder list. */
class CatalogReorderTest {

    private val world = TestWorld()

    @Test
    fun `low parts become a purchase list`() {
        val seal = world.catalog.add(name = "Door seal", stockQty = 0, cost = Money.of(15), leadDays = 2)
        world.catalog.add(name = "Pump", stockQty = 9)
        val suggestion = world.catalog.reorderSuggestions().single()
        assertEquals(seal.id, suggestion.partId)
        assertEquals(4, suggestion.quantity)
        assertEquals(Money.of(60), suggestion.cost)
        assertEquals(ReorderUrgency.URGENT, suggestion.urgency)
    }

    @Test
    fun `an empty catalogue has nothing to order`() {
        assertTrue(world.catalog.reorderSuggestions().isEmpty())
    }
}
