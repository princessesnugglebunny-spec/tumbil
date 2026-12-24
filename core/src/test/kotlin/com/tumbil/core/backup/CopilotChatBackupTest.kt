package com.tumbil.core.backup

import com.tumbil.core.Fixtures
import com.tumbil.core.model.CopilotLine
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** The Copilot conversation survives backup export and import. */
class CopilotChatBackupTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `copilot chat round-trips`() {
        val bundle = BackupBundle(
            exportedAt = Fixtures.at,
            copilotChat = listOf(
                CopilotLine("Is the fridge available?", true),
                CopilotLine("Yes, A$450.", false),
            ),
        )
        val encoded = json.encodeToString(BackupBundle.serializer(), bundle)
        val restored = json.decodeFromString(BackupBundle.serializer(), encoded)
        assertEquals(bundle.copilotChat, restored.copilotChat)
    }

    @Test
    fun `older backups without chat still load`() {
        val legacy = """{"version":1,"exportedAt":"2026-12-24T00:00:00Z"}"""
        val restored = json.decodeFromString(BackupBundle.serializer(), legacy)
        assertEquals(emptyList<CopilotLine>(), restored.copilotChat)
    }
}
