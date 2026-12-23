package com.tumbil.bridge

import com.tumbil.core.bridge.BridgeCodec
import com.tumbil.core.bridge.BridgeEvent
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

/** The last few Marketplace-looking bridge events, kept across restarts. */
object NotificationBuffer {

    private const val LIMIT = 50
    private const val FILE = "tumbil-bridge-events.jsonl"

    private val items = CopyOnWriteArrayList<String>()
    private val seen = AtomicInteger()

    @Volatile
    private var loaded = false

    private var file: File? = null

    /** Points the buffer at [directory] and loads what was pending. */
    fun attach(directory: File?) {
        if (loaded) return
        loaded = true
        file = directory?.let { File(it, FILE) }
        runCatching {
            file?.takeIf { it.exists() }?.readLines()?.filter { it.isNotBlank() }?.forEach { items.add(it) }
        }
        trim()
    }

    /** Counts every notification the hook observed, kept or not. */
    fun noteSeen() {
        seen.incrementAndGet()
    }

    /** How many notifications were observed in this process. */
    fun seenCount(): Int = seen.get()

    /** Adds one event, encoded for the wire, dropping the oldest. */
    fun add(event: BridgeEvent) {
        val line = BridgeCodec.encode(event)
        if (items.contains(line)) return
        items.add(line)
        trim()
        persist()
    }

    /** A snapshot of encoded events, oldest first. */
    fun lines(): List<String> = items.toList()

    /** Drops everything after the client imported it, returning the count. */
    fun ack(): Int {
        val count = items.size
        items.clear()
        persist()
        return count
    }

    private fun trim() {
        while (items.size > LIMIT) items.removeAt(0)
    }

    private fun persist() {
        runCatching { file?.writeText(items.joinToString("\n") { it } + if (items.isEmpty()) "" else "\n") }
    }
}
