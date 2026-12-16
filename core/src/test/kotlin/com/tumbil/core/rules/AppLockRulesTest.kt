package com.tumbil.core.rules

import kotlin.time.Duration.Companion.minutes
import kotlinx.datetime.Instant
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Re-lock timing. */
class AppLockRulesTest {

    private val at = Instant.parse("2026-12-16T08:00:00Z")

    @Test
    fun `no background time never locks`() {
        assertFalse(AppLockRules.shouldLock(null, at))
    }

    @Test
    fun `locks after the timeout`() {
        assertFalse(AppLockRules.shouldLock(at, at + 4.minutes))
        assertTrue(AppLockRules.shouldLock(at, at + 5.minutes))
        assertTrue(AppLockRules.shouldLock(at, at + 60.minutes))
    }

    @Test
    fun `a custom timeout is honoured`() {
        assertTrue(AppLockRules.shouldLock(at, at + 1.minutes, timeoutMinutes = 1))
        assertFalse(AppLockRules.shouldLock(at, at + 1.minutes, timeoutMinutes = 10))
    }

    @Test
    fun `negative timeouts are rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            AppLockRules.shouldLock(at, at, timeoutMinutes = -1)
        }
    }
}
