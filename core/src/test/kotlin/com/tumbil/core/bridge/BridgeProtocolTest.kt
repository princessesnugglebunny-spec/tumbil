package com.tumbil.core.bridge

import kotlinx.datetime.Instant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Events round-trip and tools carry their risk. */
class BridgeProtocolTest {

    private val at = Instant.parse("2026-12-21T10:00:00Z")

    @Test
    fun `every event round-trips`() {
        val events: List<BridgeEvent> = listOf(
            ChatMessageEvent(BridgeHost.ORCA, "t1", "Sam", "Sam", "Still available?", true, true, at),
            ThreadEvent(BridgeHost.ORCA, "t1", "Sam", "Fridge", marketplace = true, at = at),
            SessionEvent(BridgeHost.KATANA, SessionState.CHECKPOINT, at),
        )
        for (event in events) {
            assertEquals(event, BridgeCodec.decode(BridgeCodec.encode(event)))
        }
    }

    @Test
    fun `write tools need approval`() {
        assertTrue(BridgeToolCatalog.isMutating("orca.reply"))
        assertTrue(BridgeToolCatalog.isMutating("katana.listingFill"))
        assertFalse(BridgeToolCatalog.isMutating("orca.threads"))
        assertTrue(BridgeToolCatalog.isMutating("orca.ack"))
        assertFalse(BridgeToolCatalog.isMutating("orca.diagnostics"))
        assertFalse(BridgeToolCatalog.isMutating("katana.sessionState"))
    }

    @Test
    fun `an unknown tool is treated as a write`() {
        assertTrue(BridgeToolCatalog.isMutating("orca.somethingNew"))
    }

    @Test
    fun `the catalog covers both hosts`() {
        assertEquals(BridgeToolCatalog.ORCA.size + BridgeToolCatalog.KATANA.size, BridgeToolCatalog.all().size)
        assertTrue(BridgeToolCatalog.ORCA.all { it.name.startsWith("orca.") })
        assertTrue(BridgeToolCatalog.KATANA.all { it.name.startsWith("katana.") })
    }
}
