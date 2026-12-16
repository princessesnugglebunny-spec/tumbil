package com.tumbil.core.rules

import kotlinx.datetime.Instant

/** Decides whether the app lock re-engages after the app was backgrounded. */
object AppLockRules {

    /** Minutes in the background before re-locking. */
    const val TIMEOUT_MINUTES: Int = 5

    /** True when the app was away long enough at [now] to lock again. */
    fun shouldLock(
        lastBackgroundAt: Instant?,
        now: Instant,
        timeoutMinutes: Int = TIMEOUT_MINUTES,
    ): Boolean {
        require(timeoutMinutes >= 0) { "Timeout cannot be negative" }
        if (lastBackgroundAt == null) return false
        return (now - lastBackgroundAt).inWholeMinutes >= timeoutMinutes
    }
}
