package com.tumbil.app.ui.format

import java.time.Instant as JavaInstant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant

/** en-AU date and time formatting for the UI. */
object TumbilDates {

    private val locale = Locale("en", "AU")
    private val zone: ZoneId get() = ZoneId.systemDefault()

    /** Formats as `Tue 16 Dec`. */
    fun date(instant: Instant): String = format(instant, "EEE d MMM")

    /** Formats as `4:51 pm`. */
    fun time(instant: Instant): String = format(instant, "h:mm a")

    /** Formats as `16 Dec, 4:51 pm`. */
    fun short(instant: Instant): String = format(instant, "d MMM, h:mm a")

    /** Returns `now`, `12m ago`, `3h ago`, or the date when older than a day. */
    fun relative(instant: Instant, now: Instant = Clock.System.now()): String {
        val minutes = (now - instant).inWholeMinutes
        return when {
            minutes < 1 -> "now"
            minutes < 60 -> "${minutes}m ago"
            minutes < 24 * 60 -> "${minutes / 60}h ago"
            else -> date(instant)
        }
    }

    /** Applies an en-AU pattern in the device zone. */
    private fun format(instant: Instant, pattern: String): String =
        DateTimeFormatter.ofPattern(pattern, locale)
            .withZone(zone)
            .format(JavaInstant.ofEpochMilli(instant.toEpochMilliseconds()))
}
