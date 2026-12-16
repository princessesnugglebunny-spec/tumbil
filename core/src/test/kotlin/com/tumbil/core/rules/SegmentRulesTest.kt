package com.tumbil.core.rules

import com.tumbil.core.Fixtures
import com.tumbil.core.model.Customer
import com.tumbil.core.model.Money
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Derived customer segments. */
class SegmentRulesTest {

    private fun customer(
        id: String,
        wants: List<String> = emptyList(),
        channel: String = "marketplace",
        spent: Money = Money.ZERO,
        nps: Int? = null,
    ) = Customer(
        id = id,
        name = "Buyer $id",
        wants = wants,
        channel = channel,
        totalSpent = spent,
        npsScore = nps,
        lastContactAt = Fixtures.at,
    )

    @Test
    fun `empty customers give no segments`() {
        assertTrue(SegmentRules.build(emptyList()).isEmpty())
    }

    @Test
    fun `all, wants and channels are derived`() {
        val segments = SegmentRules.build(
            listOf(
                customer("c1", wants = listOf("fridge"), channel = "messenger"),
                customer("c2", wants = listOf("Fridge", "washer"), channel = "whatsapp"),
                customer("c3", channel = "messenger"),
            ),
        )
        assertEquals(listOf("c1", "c2", "c3"), segments.first().customerIds)
        assertEquals(listOf("c1", "c2"), segments.single { it.id == "want-fridge" }.customerIds)
        assertEquals(listOf("c1", "c3"), segments.single { it.id == "channel-messenger" }.customerIds)
        assertEquals(listOf("c2"), segments.single { it.id == "want-washer" }.customerIds)
    }

    @Test
    fun `top spenders and promoters need evidence`() {
        val segments = SegmentRules.build(
            listOf(
                customer("c1", spent = Money.of(500), nps = 10),
                customer("c2", spent = Money.of(100), nps = 5),
                customer("c3", spent = Money.ZERO),
            ),
        )
        assertEquals(listOf("c1", "c2"), segments.single { it.id == "top-spenders" }.customerIds)
        assertEquals(listOf("c1"), segments.single { it.id == "promoters" }.customerIds)
    }
}
