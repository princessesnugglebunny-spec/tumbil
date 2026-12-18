package com.tumbil.core.rules

import com.tumbil.core.model.ApplianceCategory
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Reading a few words into settings. */
class SetupRulesTest {

    private val cities = setOf("traralgon|VIC", "sydney|NSW", "moe|VIC")

    @Test
    fun `a sentence yields the city and the categories`() {
        val suggestion = SetupRules.suggest(
            "I sell refurbished whiteware in Traralgon, mostly fridges and washers",
            cities,
        )
        assertEquals(ParsedCity("Traralgon", "VIC"), suggestion.centreCity)
        assertEquals(listOf(ApplianceCategory.FRIDGE, ApplianceCategory.WASHER), suggestion.categories)
    }

    @Test
    fun `the most specific city wins`() {
        val suggestion = SetupRules.suggest("pickup from Moe", cities)
        assertEquals(ParsedCity("Moe", "VIC"), suggestion.centreCity)
    }

    @Test
    fun `unknown places and vague text degrade`() {
        val suggestion = SetupRules.suggest("I fix things", cities)
        assertNull(suggestion.centreCity)
        assertTrue(suggestion.categories.isEmpty())
        assertNull(SetupRules.suggest("somewhere else", cities).centreCity)
    }

    @Test
    fun `categories are deduplicated`() {
        val suggestion = SetupRules.suggest("fridge, refrigerator, washing machine", cities)
        assertEquals(2, suggestion.categories.size)
    }
}
