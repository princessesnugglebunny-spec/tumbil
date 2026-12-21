package com.tumbil.bridge

import java.util.concurrent.CopyOnWriteArrayList

/** The last few Marketplace-looking notifications, in memory only. */
object NotificationBuffer {

    private const val LIMIT = 50

    private val items = CopyOnWriteArrayList<String>()

    /** Adds one line, dropping the oldest. */
    fun add(line: String) {
        if (line.isBlank()) return
        items.add(line)
        while (items.size > LIMIT) items.removeAt(0)
    }

    /** A snapshot, oldest first. */
    fun lines(): List<String> = items.toList()
}
