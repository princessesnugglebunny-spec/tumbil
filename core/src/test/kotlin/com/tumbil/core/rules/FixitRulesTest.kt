package com.tumbil.core.rules

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** iFixit research links. */
class FixitRulesTest {

    @Test
    fun `a query becomes a search url`() {
        assertEquals(
            FixitRules.SEARCH_BASE + "westinghouse+fridge",
            FixitRules.searchUrl("westinghouse fridge"),
        )
        assertTrue(FixitRules.searchUrl("a&b").endsWith("a%26b"))
        assertEquals(FixitRules.SEARCH_BASE, FixitRules.searchUrl("  "))
    }

    @Test
    fun `the query drops a price`() {
        assertEquals("Westinghouse 350L fridge", FixitRules.queryFor("Westinghouse 350L fridge A\$250"))
        assertEquals("Bosch washer", FixitRules.queryFor("Bosch washer $180.00"))
        assertEquals("Fridge", FixitRules.queryFor("  Fridge  "))
    }
}
