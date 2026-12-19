package com.tumbil.core.rules

import com.tumbil.core.model.ApplianceCategory
import com.tumbil.core.model.Money
import com.tumbil.core.model.SniperSearch
import com.tumbil.core.model.MarketplaceCard
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Sniper relevance scoring and filtering. */
class SniperRulesTest {

    private val card = MarketplaceCard(
        itemId = "1",
        title = "Westinghouse fridge 350L",
        price = Money.of(250),
        city = "Sydney, NSW",
        url = "https://www.facebook.com/marketplace/item/1",
        text = "Westinghouse fridge 350L good working order",
    )

    private val search = SniperSearch(
        id = "q1",
        name = "Cheap fridges",
        query = "westinghouse fridge",
        maxPrice = Money.of(300),
        keywords = listOf("westinghouse"),
        excludeKeywords = listOf("parts only"),
        category = ApplianceCategory.FRIDGE,
    )

    @Test
    fun `matching card scores above the threshold`() {
        val score = SniperRules.score(search, card, setOf(ApplianceCategory.FRIDGE))
        assertTrue(score != null && score >= SniperRules.MATCH_THRESHOLD)
    }

    @Test
    fun `over-budget card is rejected`() {
        assertNull(SniperRules.score(search, card.copy(price = Money.of(400))))
    }

    @Test
    fun `excluded keyword rejects`() {
        assertNull(SniperRules.score(search, card.copy(text = "westinghouse fridge parts only")))
    }

    @Test
    fun `missing required keyword rejects`() {
        assertNull(SniperRules.score(search, card.copy(title = "Samsung fridge", text = "Samsung fridge")))
    }

    @Test
    fun `outside radius rejects`() {
        assertNull(SniperRules.score(search.copy(radiusKm = 10), card, distanceKm = 40.0))
    }

    @Test
    fun `wanted category adds score`() {
        val plain = SniperRules.score(search, card)!!
        val wanted = SniperRules.score(search, card, setOf(ApplianceCategory.FRIDGE))!!
        assertEquals(plain + 10, wanted)
    }

    @Test
    fun `a marketplace url becomes a search`() {
        val search = SniperRules.searchFromUrl(
            "https://www.facebook.com/marketplace/search/?query=bosch%20washer",
        )!!
        assertEquals("bosch washer", search.query)
        assertEquals(ApplianceCategory.WASHER, search.category)

        val category = SniperRules.searchFromUrl("https://www.facebook.com/marketplace/category/fridges")!!
        assertEquals("fridges", category.query)
        assertEquals(ApplianceCategory.FRIDGE, category.category)
    }

    @Test
    fun `urls without a query or category are ignored`() {
        assertNull(SniperRules.searchFromUrl("https://www.facebook.com/marketplace/item/1"))
        assertNull(SniperRules.searchFromUrl("https://www.facebook.com/messages/"))
        assertNull(SniperRules.searchFromUrl("nonsense"))
    }
}
