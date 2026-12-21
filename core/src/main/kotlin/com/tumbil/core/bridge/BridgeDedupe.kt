package com.tumbil.core.bridge

import kotlinx.datetime.Instant

/**
 * A bounded memory of messages already imported.
 *
 * The bridge can deliver the same message twice (a re-read after a hook
 * retry, or a reconnect). The key is the full thread, time and body, so a
 * collision cannot silently drop a different message. Old keys evict first.
 */
class BridgeDedupe(limit: Int = DEFAULT_LIMIT) {

    init {
        require(limit > 0) { "Limit must be positive" }
    }

    private val limit = limit
    private val order = ArrayDeque<String>()
    private val seen = HashSet<String>()

    /**
     * Returns true the first time a message is seen.
     *
     * The same thread, time and body returns false afterwards, until it is
     * evicted by newer traffic.
     */
    fun first(threadId: String, at: Instant, body: String): Boolean {
        val key = "$threadId|$at|$body"
        if (!seen.add(key)) return false
        order.addLast(key)
        while (order.size > limit) seen.remove(order.removeFirst())
        return true
    }

    /** Number of remembered messages. */
    fun size(): Int = seen.size

    /** Forgets everything. */
    fun clear() {
        seen.clear()
        order.clear()
    }

    companion object {
        /** Messages remembered by default. */
        const val DEFAULT_LIMIT: Int = 500
    }
}
