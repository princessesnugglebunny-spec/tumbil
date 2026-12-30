package com.tumbil.core.model

import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** Backward-compatible Copilot transcript persistence. */
class CopilotChatTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `old transcript lines load with text defaults`() {
        val line = json.decodeFromString(CopilotLine.serializer(), """{"text":"hi","fromUser":true}""")
        assertEquals("hi", line.text)
        assertEquals(true, line.fromUser)
        assertEquals(CopilotLineKind.TEXT, line.kind)
        assertEquals("", line.detail)
    }

    @Test
    fun `tool rows keep kind and detail`() {
        val line = CopilotLine("Tool stock.list", false, CopilotLineKind.TOOL, "q=washer")
        val encoded = json.encodeToString(CopilotLine.serializer(), line)
        val decoded = json.decodeFromString(CopilotLine.serializer(), encoded)
        assertEquals(CopilotLineKind.TOOL, decoded.kind)
        assertEquals("q=washer", decoded.detail)
    }
}
