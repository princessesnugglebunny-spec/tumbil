package com.tumbil.core.rules

/**
 * Cleans text coming from messaging notifications.
 *
 * Notifications carry previews, not full messages: they can be empty, contain
 * "typing" indicators, or repeat the sender. This keeps only real content and
 * caps the length so one noisy notification cannot bloat the inbox.
 */
object NotificationText {

    /** Maximum stored characters. */
    const val MAX_LENGTH: Int = 1000

    private val whitespace = Regex("\\s+")

    private val nonContent = listOf(
        Regex("""^typing[.…]*$""", RegexOption.IGNORE_CASE),
        Regex("""^is typing[.…]*$""", RegexOption.IGNORE_CASE),
        Regex("""^sent (a|an) (photo|attachment|sticker|video|voice message|file)[.]*$""", RegexOption.IGNORE_CASE),
        Regex("""^you (missed|received) (a|an) (call|video call)[.]*$""", RegexOption.IGNORE_CASE),
        Regex("""^message sent[.]*$""", RegexOption.IGNORE_CASE),
        Regex("""^\d+ new messages?[.]*$""", RegexOption.IGNORE_CASE),
    )

    /**
     * Returns the cleaned text, or null when there is nothing worth storing.
     *
     * Collapses whitespace, drops known non-content previews and caps at
     * [MAX_LENGTH].
     */
    fun clean(raw: String): String? {
        val collapsed = raw.replace(whitespace, " ").trim()
        if (collapsed.isEmpty()) return null
        if (nonContent.any { it.matches(collapsed) }) return null
        return collapsed.take(MAX_LENGTH).trimEnd()
    }
}
