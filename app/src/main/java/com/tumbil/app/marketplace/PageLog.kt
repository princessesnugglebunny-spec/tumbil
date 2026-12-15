package com.tumbil.app.marketplace

import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * Bounded in-memory log of WebView navigation events.
 *
 * Shown in the Marketplace "Page log" dialog so a broken page can be reported
 * with the URLs and errors that led to it.
 */
object PageLog {

    private const val MAX_ENTRIES = 80
    private val formatter = DateTimeFormatter.ofPattern("HH:mm:ss")
    private val entries = ArrayDeque<String>()
    private val lock = Any()

    /** Records one event with a timestamp. */
    fun record(tag: String, message: String) {
        val line = "${LocalTime.now().format(formatter)} $tag ${message.take(220)}"
        synchronized(lock) {
            entries.addLast(line)
            while (entries.size > MAX_ENTRIES) entries.removeFirst()
        }
    }

    /** Returns a snapshot, oldest first. */
    fun lines(): List<String> = synchronized(lock) { entries.toList() }

    /** Clears the log. */
    fun clear() {
        synchronized(lock) { entries.clear() }
    }
}
