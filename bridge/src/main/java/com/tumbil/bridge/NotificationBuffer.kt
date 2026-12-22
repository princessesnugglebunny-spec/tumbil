package com.tumbil.bridge

import com.tumbil.core.bridge.BridgeCodec
import com.tumbil.core.bridge.BridgeEvent
import java.util.concurrent.CopyOnWriteArrayList

/** The last few Marketplace-looking bridge events, in memory only. */
object NotificationBuffer {

    private const val LIMIT = 50

    private val items = CopyOnWriteArrayList<String>()

    private val seen = java.util.concurrent.atomic.AtomicInteger()

    /** Counts every notification the hook observed, kept or not. */
    fun noteSeen() {
        seen.incrementAndGet()
    }

    /** How many notifications were observed in this process. */
    fun seenCount(): Int = seen.get()

    /** Adds one event, encoded for the wire, dropping the oldest. */
    fun add(event: BridgeEvent) {
        items.add(BridgeCodec.encode(event))
        while (items.size > LIMIT) items.removeAt(0)
    }

    /** A snapshot of encoded events, oldest first. */
    fun lines(): List<String> = items.toList()
}
