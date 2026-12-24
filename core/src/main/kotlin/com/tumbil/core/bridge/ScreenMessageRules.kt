package com.tumbil.core.bridge

import kotlinx.datetime.Instant

/**
 * Turns the visible text of a Messenger conversation into bridge events.
 *
 * Accessibility only sees what is on screen, so this is a deliberate
 * foreground capture: it never sends anything, never reads hidden windows,
 * and deduplicates against the event signature before handing lines to
 * [com.tumbil.core.service.BridgeSyncService].
 */
object ScreenMessageRules {

    private val TIME_LINE = Regex("""^\d{1,2}:\d{2}\s*(?:am|pm)?$""", RegexOption.IGNORE_CASE)
    private val DATE_LINE = Regex(
        """^(?:(?:today|yesterday|mon(?:day)?|tue(?:sday)?|wed(?:nesday)?|thu(?:rsday)?|fri(?:day)?|sat(?:urday)?|sun(?:day)?)(?:\s+AT\s+\d{1,2}:\d{2}\s*(?:AM|PM)?)?|\d{1,2}\s+(?:jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*)""",
        RegexOption.IGNORE_CASE,
    )
    private val NOISE = setOf(
        "message", "message...", "write a message", "search", "messenger",
        "back", "call", "video call", "profile", "more options", "send",
        "unread messages",
        "messages and calls are secured with end-to-end encryption.",
    )

    /**
     * Parses [screenText] into encoded [ChatMessageEvent] lines.
     *
     * [threadTitle] names the conversation; [host] tags its source; [now] is
     * the capture time, which the dedupe journal anchors events to.
     *
     * The Marketplace filter is mandatory: a personal chat produces no events
     * even when the operator names it in the capture field.
     */
    fun capture(
        screenText: String,
        threadTitle: String,
        host: BridgeHost = BridgeHost.ORCA,
        now: Instant,
    ): List<String> {
        val title = threadTitle.trim()
        if (title.isEmpty()) return emptyList()
        val threadId = title.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
        val bodyLines = screenText.lineSequence()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .filter { it.lowercase() !in NOISE && !TIME_LINE.matches(it) && !DATE_LINE.matches(it) }
            .filter { !it.equals(title, ignoreCase = true) }
            .filter { !it.startsWith("Learn more", ignoreCase = true) }
            .toList()
        if (!MarketplaceThreadRules.isMarketplace(title, bodyLines.joinToString(" "))) {
            return emptyList()
        }
        return bodyLines
            .distinct()
            .map { body ->
                BridgeCodec.encode(
                    ChatMessageEvent(
                        host = host,
                        threadId = threadId,
                        threadTitle = title,
                        sender = title,
                        body = body.take(1000),
                        inbound = true,
                        marketplace = true,
                        at = now,
                    ),
                )
            }
    }
}
