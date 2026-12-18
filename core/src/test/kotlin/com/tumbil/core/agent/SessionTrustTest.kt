package com.tumbil.core.agent

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Session-long action trust. */
class SessionTrustTest {

    @Test
    fun `trust only the chosen type`() {
        val trust = SessionTrust()
        assertTrue(trust.needsConfirmation("tap"))
        trust.trust("tap")
        assertFalse(trust.needsConfirmation("tap"))
        assertTrue(trust.needsConfirmation("type"))
        assertEquals(setOf("tap"), trust.trustedTypes())
    }

    @Test
    fun `the snapshot is a copy`() {
        val trust = SessionTrust()
        trust.trust("tap")
        val snapshot = trust.trustedTypes()
        trust.trust("type")
        assertEquals(setOf("tap"), snapshot)
        assertEquals(setOf("tap", "type"), trust.trustedTypes())
    }
}
