package com.tumbil.app.marketplace

import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * Bounded in-memory log of WebView navigation events.
 *
 * Consecutive identical events are collapsed with a count, so an SPA that
 * re-pushes the same URL ten times stays readable. Shown in the Marketplace
 * "Page log" dialog for support.
 */
object PageLog {

    private const val MAX_ENTRIES = 80
    private val formatter = DateTimeFormatter.ofPattern("HH:mm:ss")
    private val entries = ArrayDeque<Entry>()
    private val lock = Any()

    /** One log line with its repeat count. */
    private data class Entry(val text: String, var count: Int, val time: String)

    /** Records one event with a timestamp, collapsing immediate repeats. */
    fun record(tag: String, message: String) {
        val text = "$tag ${message.take(220)}"
        synchronized(lock) {
            val last = entries.lastOrNull()
            if (last != null && last.text == text) {
                last.count += 1
                return
            }
            entries.addLast(Entry(text, 1, LocalTime.now().format(formatter)))
            while (entries.size > MAX_ENTRIES) entries.removeFirst()
        }
    }

    /** Returns a snapshot, oldest first, with repeat counts. */
    fun lines(): List<String> = synchronized(lock) {
        entries.map { entry ->
            if (entry.count > 1) {
                "${entry.time} ${entry.text} (x${entry.count})"
            } else {
                "${entry.time} ${entry.text}"
            }
        }
    }

    /** Clears the log. */
    fun clear() {
        synchronized(lock) { entries.clear() }
    }
}
