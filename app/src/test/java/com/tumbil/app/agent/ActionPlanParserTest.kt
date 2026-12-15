package com.tumbil.app.agent

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Parsing and risk classification of model action plans. */
class ActionPlanParserTest {

    @Test
    fun `parses a plain JSON array`() {
        val actions = ActionPlanParser.parse(
            """[{"action":"open_app","package":"com.facebook.katana","label":"Facebook"},{"action":"wait_for","text":"Marketplace","timeout_ms":3000}]""",
        )
        assertEquals(2, actions.size)
        assertEquals("com.facebook.katana", actions.first().packageName)
        assertEquals(3000, actions.last().timeoutMs)
    }

    @Test
    fun `parses an array wrapped in prose and fences`() {
        val raw = """
            Sure, here is the plan:
            ```json
            [{"action":"tap","text":"Marketplace"}]
            ```
        """.trimIndent()
        val actions = ActionPlanParser.parse(raw)
        assertEquals(1, actions.size)
        assertEquals("tap", actions.first().action)
    }

    @Test
    fun `risky actions need confirmation`() {
        assertTrue(AgentAction(action = "tap", text = "Sell").isRisky())
        assertTrue(AgentAction(action = "type", value = "hello").isRisky())
        assertFalse(AgentAction(action = "press_back").isRisky())
        assertFalse(AgentAction(action = "read_screen").isRisky())
    }

    @Test
    fun `describes actions for the confirmation card`() {
        assertEquals("tap \"Sell\"", AgentAction(action = "tap", text = "Sell").describe())
        assertEquals("open Facebook", AgentAction(action = "open_app", label = "Facebook").describe())
    }

    @Test
    fun `rejects replies without a plan`() {
        assertThrows(IllegalArgumentException::class.java) {
            ActionPlanParser.parse("I cannot do that.")
        }
    }
}
