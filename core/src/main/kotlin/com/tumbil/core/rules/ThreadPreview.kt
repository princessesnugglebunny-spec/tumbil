package com.tumbil.core.rules

/** Sender and last-message preview parsed from a Messenger thread row. */
data class ThreadPreview(
    val sender: String,
    val lastMessage: String,
)

/**
 * Parses the text of one Messenger conversation row in the web UI.
 *
 * A row looks roughly like:
 * ```
 * Sam
 * Hello, is the fridge still available?
 * · 2h
 * ```
 * Time markers and unread counts are dropped; the first remaining line is the
 * sender and the longest remaining line is treated as the last message.
 */
object ThreadPreviewParser {

    private val timeMarker = Regex("""^(\u00b7\s*)?(\d+\s*[mhdw]|yesterday|just now|\d{1,2}/\d{1,2}/\d{2,4})[.]?$""", RegexOption.IGNORE_CASE)

    private val unreadMarker = Regex("""^\d+$""")

    /** Returns the parsed preview, or null when the row has no message. */
    fun parse(raw: String): ThreadPreview? {
        val lines = raw.split('\n')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .filterNot { timeMarker.matches(it) || unreadMarker.matches(it) }
        if (lines.size < 2) return null
        val sender = lines.first()
        val message = lines.drop(1).maxByOrNull { it.length } ?: return null
        if (sender.length > 80 || message.length > 400) return null
        return ThreadPreview(sender = sender, lastMessage = message)
    }
}
