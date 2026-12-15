package com.tumbil.core.support

import kotlinx.datetime.Clock
import kotlinx.datetime.Instant

/** Supplies the current instant so services stay deterministic in tests. */
fun interface TimeSource {
    /** Returns the current instant. */
    fun now(): Instant
}

/** Production [TimeSource] backed by the system clock. */
object SystemTimeSource : TimeSource {
    override fun now(): Instant = Clock.System.now()
}

/** Test [TimeSource] that only moves when [advance] is called. */
class FixedTimeSource(private var current: Instant) : TimeSource {
    override fun now(): Instant = current

    /** Moves the clock forward by [millis]. */
    fun advance(millis: Long) {
        current = Instant.fromEpochMilliseconds(current.toEpochMilliseconds() + millis)
    }
}
