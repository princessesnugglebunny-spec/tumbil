package com.tumbil.core.agent

import com.tumbil.core.TestWorld
import com.tumbil.core.mcp.McpTool
import com.tumbil.core.skills.Skill
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Step routing across local tools, skills and MCP. */
class ToolRouterTest {

    private val world = TestWorld()

    @Test
    fun `names route by prefix`() {
        assertEquals(StepKind.LOCAL, ToolRouter.kindOf("stock.search"))
        assertEquals(StepKind.SKILL, ToolRouter.kindOf("skill.call-contact"))
        assertEquals(StepKind.MCP, ToolRouter.kindOf("mcp.search_listings"))
    }

    @Test
    fun `steps combine tools, skills and mcp tools`() {
        val steps = ToolRouter.steps(
            tools = world.tools.all(),
            skills = listOf(Skill(id = "call-contact", name = "Call", triggerPhrases = listOf("call *"))),
            mcpTools = listOf(McpTool("search_listings", "Find listings")),
        )
        assertTrue(steps.any { it.name == "stock.search" && it.kind == StepKind.LOCAL })
        assertTrue(steps.any { it.name == "skill.call-contact" && it.kind == StepKind.SKILL && !it.mutating })
        assertTrue(steps.any { it.name == "mcp.search_listings" && it.kind == StepKind.MCP && it.mutating })
    }

    @Test
    fun `bridge read-only mcp tools are not mutating`() {
        val steps = ToolRouter.steps(
            tools = emptyList(),
            mcpTools = listOf(
                McpTool("orca.threads", "List threads"),
                McpTool("orca.diagnostics", "Diagnostics"),
                McpTool("orca.ack", "Ack"),
                McpTool("katana.threads", "List threads"),
                McpTool("katana.diagnostics", "Diagnostics"),
            ),
        )
        assertTrue(steps.first { it.name == "mcp.orca.threads" }.mutating == false)
        assertTrue(steps.first { it.name == "mcp.orca.diagnostics" }.mutating == false)
        assertTrue(steps.first { it.name == "mcp.orca.ack" }.mutating == true)
        assertTrue(steps.first { it.name == "mcp.katana.threads" }.mutating == false)
        assertTrue(steps.first { it.name == "mcp.katana.diagnostics" }.mutating == false)
    }

    @Test
    fun `the description carries the protocol and the gates`() {
        val text = ToolRouter.describe(
            ToolRouter.steps(
                tools = world.tools.all(),
                skills = listOf(Skill(id = "s1", name = "Plan", triggerPhrases = listOf("x *"))),
                mcpTools = listOf(McpTool("remote_tool", "")),
            ),
        )
        assertTrue(text.contains("deal.create"))
        assertTrue(text.contains("needs the operator's approval"))
        assertTrue(text.contains("skill.s1"))
        assertTrue(text.contains("(returns a plan)"))
        assertTrue(text.contains("mcp.remote_tool"))
        assertTrue(text.contains("(remote, asks first)"))
        assertTrue(text.contains("\"tool\""))
    }
}
