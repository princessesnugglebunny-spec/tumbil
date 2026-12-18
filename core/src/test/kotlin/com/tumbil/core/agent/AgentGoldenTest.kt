package com.tumbil.core.agent

import com.tumbil.core.TestWorld
import com.tumbil.core.model.AgentIntent
import com.tumbil.core.skills.Skill
import com.tumbil.core.skills.SkillAction
import com.tumbil.core.skills.SkillEngine
import com.tumbil.core.skills.SkillVariable
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** End-to-end decisions across the agent surface (classification, skills, tools). */
class AgentGoldenTest {

    @Test
    fun `buyer messages classify as expected`() {
        val provider = RuleProvider()
        val scenarios = listOf(
            "Is the fridge still available?" to AgentIntent.AVAILABILITY,
            "How much for the washer?" to AgentIntent.PRICE,
            "Can you deliver to Traralgon?" to AgentIntent.DELIVERY,
            "What warranty do I get?" to AgentIntent.WARRANTY,
            "Can I pick it up today?" to AgentIntent.PICKUP,
            "Hello there" to AgentIntent.GENERAL,
        )
        scenarios.forEach { (message, intent) ->
            assertEquals(intent, provider.classify(message), message)
        }
    }

    @Test
    fun `a skill command fills its variables`() {
        val engine = SkillEngine(
            listOf(
                Skill(
                    id = "call-contact",
                    name = "Call",
                    triggerPhrases = listOf("call *"),
                    variables = listOf(SkillVariable("contact")),
                    llmHint = "Call {contact}",
                    actionTemplate = listOf(SkillAction(action = "type", value = "{contact}")),
                ),
            ),
        )
        val match = engine.find("please call Sam")!!
        assertEquals("call-contact", match.skill.id)
        assertEquals("Sam", match.variables["contact"])
        assertTrue(engine.context(match).contains("Call Sam"))
    }

    @Test
    fun `model replies route to the expected step`() {
        val world = TestWorld()
        val cases = listOf(
            """{"tool":"stock.search","arguments":{"q":"fridge"}}""" to "stock.search",
            """{"tool":"deal.create","arguments":{"buyer":"Sam"}}""" to "deal.create",
        )
        cases.forEach { (reply, expected) ->
            val step = ToolTurnParser.step(reply, world.tools)
            assertTrue(step is ToolStep.Call, reply)
            assertEquals(expected, (step as ToolStep.Call).call.name)
        }
        val answer = ToolTurnParser.step("I could not find it.", world.tools)
        assertTrue(answer is ToolStep.Answer)
    }
}
