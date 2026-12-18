package com.tumbil.core.rules

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Research query and URL rules. */
class ResearchRulesTest {

    @Test
    fun `queries are encoded into a search URL`() {
        assertEquals(
            ResearchRules.SEARCH_BASE + "westinghouse+fridge+fault+code",
            ResearchRules.searchUrl("westinghouse fridge fault code"),
        )
        assertTrue(ResearchRules.searchUrl("a&b").endsWith("a%26b"))
    }

    @Test
    fun `queries combine appliance and topic`() {
        assertEquals("Westinghouse WBB3700 specs", ResearchRules.queryFor("Westinghouse WBB3700"))
        assertEquals("Bosch washer fault code", ResearchRules.queryFor(" Bosch washer ", "fault code"))
        assertEquals("fridge", ResearchRules.queryFor("fridge", " "))
    }

    @Test
    fun `only web urls are allowed`() {
        assertTrue(ResearchRules.isResearchUrl("https://www.westinghouse.com.au/manual"))
        assertTrue(ResearchRules.isResearchUrl(" http://example.com "))
        assertFalse(ResearchRules.isResearchUrl("javascript:alert(1)"))
        assertFalse(ResearchRules.isResearchUrl("intent://scan/#Intent;scheme=zxing;end"))
        assertFalse(ResearchRules.isResearchUrl("file:///etc/passwd"))
        assertFalse(ResearchRules.isResearchUrl("duckduckgo.com"))
    }
}
