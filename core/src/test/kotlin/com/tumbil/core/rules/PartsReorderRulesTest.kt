package com.tumbil.core.rules

import com.tumbil.core.model.CatalogPart
import com.tumbil.core.model.Money
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Low stock becomes a purchase list with quantities, money and urgency. */
class PartsReorderRulesTest {

    private fun part(
        id: String,
        stock: Int,
        lead: Int = 3,
        cost: Money = Money.of(20),
    ) = CatalogPart(id, "Part $id", cost = cost, stockQty = stock, leadDays = lead, supplier = "Supplier")

    @Test
    fun `an empty shelf is urgent`() {
        val suggestion = PartsReorderRules.suggest(listOf(part("a", 0))).single()
        assertEquals(ReorderUrgency.URGENT, suggestion.urgency)
        assertEquals(4, suggestion.quantity)
        assertEquals(Money.of(80), suggestion.cost)
        assertTrue(suggestion.reason.contains("0 left"))
    }

    @Test
    fun `low stock is topped up to the target`() {
        val suggestion = PartsReorderRules.suggest(listOf(part("a", 2))).single()
        assertEquals(2, suggestion.quantity)
        assertEquals(ReorderUrgency.SOON, suggestion.urgency)
    }

    @Test
    fun `a slow supplier is now`() {
        val suggestion = PartsReorderRules.suggest(listOf(part("a", 2, lead = 10))).single()
        assertEquals(ReorderUrgency.NOW, suggestion.urgency)
    }

    @Test
    fun `healthy stock is not suggested`() {
        assertTrue(PartsReorderRules.suggest(listOf(part("a", 5))).isEmpty())
    }

    @Test
    fun `the most urgent comes first`() {
        val suggestions = PartsReorderRules.suggest(
            listOf(part("soon", 2), part("empty", 0), part("slow", 1, lead = 14)),
        )
        assertEquals(listOf("empty", "slow", "soon"), suggestions.map { it.partId })
    }

    @Test
    fun `a negative threshold is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            PartsReorderRules.suggest(emptyList(), threshold = -1)
        }
    }
}
