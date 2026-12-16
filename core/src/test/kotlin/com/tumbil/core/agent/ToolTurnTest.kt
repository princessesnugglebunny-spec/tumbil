package com.tumbil.core.agent

import com.tumbil.core.TestWorld
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** The model tool protocol. */
class ToolTurnTest {

    private val world = TestWorld()

    @Test
    fun `a plain json call is parsed`() {
        val call = ToolTurnParser.parse("""{"tool":"stock.search","arguments":{"q":"fridge"}}""")
        assertEquals("stock.search", call!!.name)
        assertEquals("fridge", call.arguments["q"])
    }

    @Test
    fun `a fenced call inside prose is parsed`() {
        val reply = """
            Let me look that up.
            ```json
            {"tool":"stock.search","arguments":{"q":"oven"}}
            ```
        """.trimIndent()
        assertEquals("stock.search", ToolTurnParser.parse(reply)!!.name)
    }

    @Test
    fun `non-string arguments are stringified`() {
        val call = ToolTurnParser.parse("""{"tool":"stock.setPrice","arguments":{"id":"s1","price":500}}""")
        assertEquals("500", call!!.arguments["price"])
    }

    @Test
    fun `text without a call parses to null`() {
        assertNull(ToolTurnParser.parse("The fridge is worth about A$400."))
        assertNull(ToolTurnParser.parse("""{"arguments":{}}"""))
    }

    @Test
    fun `known tools become calls with their mutation flag`() {
        val read = ToolTurnParser.step("""{"tool":"stock.search","arguments":{"q":"fridge"}}""", world.tools)
        assertTrue(read is ToolStep.Call && !read.mutating)
        val write = ToolTurnParser.step("""{"tool":"deal.create","arguments":{"buyer":"Sam"}}""", world.tools)
        assertTrue(write is ToolStep.Call && write.mutating)
    }

    @Test
    fun `unknown tools fall back to an answer`() {
        val step = ToolTurnParser.step("""{"tool":"nope","arguments":{}}""", world.tools)
        assertTrue(step is ToolStep.Answer)
        assertEquals("""{"tool":"nope","arguments":{}}""", (step as ToolStep.Answer).text)
    }

    @Test
    fun `the prompt lists every tool and the protocol`() {
        val prompt = ToolPrompt.describe(world.tools.all())
        assertTrue(prompt.contains("stock.search"))
        assertTrue(prompt.contains("deal.create"))
        assertTrue(prompt.contains("\"tool\""))
    }
}
