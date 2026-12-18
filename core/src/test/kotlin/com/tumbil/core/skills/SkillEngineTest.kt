package com.tumbil.core.skills

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Skill decoding, matching and context building. */
class SkillEngineTest {

    private val callSkill = Skill(
        id = "call-contact",
        name = "Call Contact",
        triggerPhrases = listOf("call *", "phone *"),
        variables = listOf(SkillVariable("contact", "Name")),
        llmHint = "Open Phone, search for {contact}, tap call",
        actionTemplate = listOf(
            SkillAction(action = "open_app", packageName = "com.google.android.dialer"),
            SkillAction(action = "type", value = "{contact}"),
        ),
        successVerification = "Call started",
    )

    private val smsSkill = Skill(
        id = "send-sms",
        name = "Send SMS",
        triggerPhrases = listOf("text * to *", "sms *"),
        variables = listOf(SkillVariable("contact"), SkillVariable("message")),
        llmHint = "Message {contact}: {message}",
        actionTemplate = listOf(SkillAction(action = "type", value = "{message}")),
    )

    private val engine = SkillEngine(listOf(callSkill, smsSkill))

    @Test
    fun `decodes a bundled skill and ignores unknown fields`() {
        val json = """
            {
              "id": "google-something",
              "name": "Google Search",
              "author": "someone",
              "triggerPhrases": ["google *"],
              "variables": [{"key": "query", "description": "What", "extractFrom": "trigger"}],
              "llmHint": "Search for {query}",
              "actionTemplate": [{"action": "type", "value": "{query}"}],
              "tags": ["search"],
              "usageCount": 4
            }
        """.trimIndent()
        val skill = SkillCodec.decode(json)
        assertEquals("google-something", skill.id)
        assertEquals("1.0", skill.version)
        assertEquals("query", skill.variables.first().key)
        assertEquals(1, skill.actionTemplate.size)
    }

    @Test
    fun `malformed json is rejected`() {
        assertThrows(Exception::class.java) { SkillCodec.decode("{not json") }
    }

    @Test
    fun `matches a wildcard phrase case-insensitively`() {
        val match = engine.find("Call Sam")!!
        assertEquals("call-contact", match.skill.id)
        assertEquals("Sam", match.variables["contact"])
    }

    @Test
    fun `the most specific phrase wins`() {
        val generic = Skill(id = "a-generic", name = "Search", triggerPhrases = listOf("search *"))
        val specific = Skill(id = "b-youtube", name = "YouTube", triggerPhrases = listOf("search youtube for *"))
        val match = SkillEngine(listOf(generic, specific)).find("search youtube for fridges")!!
        assertEquals("b-youtube", match.skill.id)
    }

    @Test
    fun `ties resolve deterministically by skill id`() {
        val first = Skill(id = "z-one", name = "One", triggerPhrases = listOf("open *"))
        val second = Skill(id = "a-two", name = "Two", triggerPhrases = listOf("open *"))
        assertEquals("a-two", SkillEngine(listOf(first, second)).find("open settings")!!.skill.id)
        assertEquals("a-two", SkillEngine(listOf(second, first)).find("open settings")!!.skill.id)
    }

    @Test
    fun `two wildcards fill two variables`() {
        val match = engine.find("text Sam to bring the fridge")!!
        assertEquals("send-sms", match.skill.id)
        assertEquals("Sam", match.variables["contact"])
        assertEquals("bring the fridge", match.variables["message"])
    }

    @Test
    fun `no match returns null`() {
        assertNull(engine.find("what is the weather"))
        assertNull(engine.find("   "))
    }

    @Test
    fun `context fills variables into the hint and actions`() {
        val context = engine.context(engine.find("call Sam")!!)
        assertTrue(context.contains("## Skill: Call Contact"))
        assertTrue(context.contains("search for Sam"))
        assertTrue(context.contains("\"value\":\"Sam\""))
    }

    @Test
    fun `encoding round-trips`() {
        val decoded = SkillCodec.decode(SkillCodec.encode(callSkill))
        assertEquals(callSkill, decoded)
    }

    @Test
    fun `fill replaces only known placeholders`() {
        assertEquals("Hi Sam, Sam", fillVariables("Hi {who}, {who}", mapOf("who" to "Sam")))
        assertEquals("Hi {who}", fillVariables("Hi {who}", emptyMap()))
    }

    @Test
    fun `context can be built without a command match`() {
        val context = engine.contextFor(callSkill, mapOf("contact" to "Alex"))
        assertTrue(context.contains("search for Alex"))
        assertTrue(context.contains("\"value\":\"Alex\""))
    }
}
