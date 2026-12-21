package com.tumbil.core.model

import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable

/** One buyer conversation, local to the device. */
@Serializable
data class Conversation(
    val id: String,
    val customerName: String,
    val channel: String = "marketplace",
    val status: ConversationStatus = ConversationStatus.OPEN,
    val lastMessageAt: Instant,
    val unread: Int = 0,
    val leadCaptured: Boolean = false,
    val paused: Boolean = false,
)

/** Where a message entered the inbox. */
enum class MessageSource(val label: String) {
    MANUAL("Manual"),
    NOTIFICATION("Notification"),
    WEBVIEW("Web"),
    SHARE("Share"),
    BRIDGE("Bridge"),
}

/** One message inside a conversation. */
@Serializable
data class Message(
    val id: String,
    val conversationId: String,
    val direction: MessageDirection,
    val body: String,
    val at: Instant,
    val source: MessageSource = MessageSource.MANUAL,
)

/** A reusable reply template. */
@Serializable
data class ReplyTemplate(
    val id: String,
    val name: String,
    val body: String,
)

/** SLA and quiet-hour policy for the inbox. */
@Serializable
data class SlaPolicy(
    val customerSilenceMinutes: Int = 30,
    val staffResponseMinutes: Int = 15,
    val quietHoursStartHour: Int = 22,
    val quietHoursEndHour: Int = 8,
) {
    /** Returns true when [hour] falls inside quiet hours. */
    fun isQuietHour(hour: Int): Boolean =
        if (quietHoursStartHour <= quietHoursEndHour) {
            hour in quietHoursStartHour until quietHoursEndHour
        } else {
            hour >= quietHoursStartHour || hour < quietHoursEndHour
        }
}

/** One inbox notification. */
@Serializable
data class InboxNotification(
    val id: String,
    val kind: String,
    val title: String,
    val body: String,
    val at: Instant,
    val read: Boolean = false,
)
