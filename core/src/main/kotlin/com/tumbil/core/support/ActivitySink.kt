package com.tumbil.core.support

import com.tumbil.core.model.XpEventType

/** Receives meaningful domain actions so gamification and history stay decoupled. */
fun interface ActivitySink {
    /** Records one activity [type] with a human-readable [detail]. */
    fun record(type: XpEventType, detail: String)
}

/** [ActivitySink] that ignores everything, used when gamification is not wired. */
object NoopActivitySink : ActivitySink {
    override fun record(type: XpEventType, detail: String) = Unit
}
