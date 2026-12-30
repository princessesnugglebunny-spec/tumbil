package com.tumbil.core.bridge

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/** Host-aware bridge tool routing. */
class BridgeHostRulesTest {

    @Test
    fun `messenger url maps to orca tools`() {
        val host = BridgeHostRules.hostForUrl("http://127.0.0.1:38571")
        assertEquals(BridgeHost.ORCA, host)
        assertEquals("orca.threads", BridgeHostRules.threadsTool(host))
        assertEquals("orca.diagnostics", BridgeHostRules.diagnosticsTool(host))
        assertEquals("orca.ack", BridgeHostRules.ackTool(host))
    }

    @Test
    fun `facebook url maps to katana tools without ack`() {
        val host = BridgeHostRules.hostForUrl("http://127.0.0.1:38572")
        assertEquals(BridgeHost.KATANA, host)
        assertEquals("katana.threads", BridgeHostRules.threadsTool(host))
        assertEquals("katana.diagnostics", BridgeHostRules.diagnosticsTool(host))
        assertNull(BridgeHostRules.ackTool(host))
    }
}
