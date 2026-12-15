package com.tumbil.app.messaging

import android.app.Notification
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.tumbil.app.TumbilApplication
import com.tumbil.core.model.MessageSource

/**
 * Captures buyer messages from messaging notifications.
 *
 * Only Messenger, Facebook and WhatsApp notifications are read, only while the
 * user has granted notification access and has not paused capture. Content is
 * stored locally in the inbox and never uploaded.
 */
class MessagingListenerService : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName !in SUPPORTED_PACKAGES) return
        val notification = sbn.notification
        if (notification.flags and Notification.FLAG_ONGOING_EVENT != 0) return
        if (notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        val application = applicationContext as? TumbilApplication ?: return
        val container = application.container
        if (!container.agentSettings.captureEnabled()) return
        val (sender, text) = extract(notification) ?: return
        container.inbox.captureInbound(
            sender = sender,
            body = text,
            source = MessageSource.NOTIFICATION,
            channel = channelFor(sbn.packageName),
        )
    }

    /** Returns the sender and message text of a notification, or null. */
    private fun extract(notification: Notification): Pair<String, String>? {
        val style = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(notification)
        if (style != null) {
            val last = style.messages.lastOrNull()
            val sender = last?.person?.name?.toString() ?: style.user?.name?.toString()
            val text = last?.text?.toString()
            if (!sender.isNullOrBlank() && !text.isNullOrBlank()) return sender to text
        }
        val extras = notification.extras ?: return null
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        if (title.isNullOrBlank() || text.isNullOrBlank()) return null
        return title to text
    }

    companion object {
        /** Messaging packages whose notifications are captured. */
        val SUPPORTED_PACKAGES = setOf(
            "com.facebook.orca",
            "com.facebook.katana",
            "com.whatsapp",
            "com.whatsapp.w4b",
        )

        /** True when the user granted notification access to Tumbil. */
        fun hasAccess(context: Context): Boolean =
            NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

        /** Inbox channel label for a messaging package. */
        fun channelFor(packageName: String): String = when (packageName) {
            "com.whatsapp", "com.whatsapp.w4b" -> "whatsapp"
            "com.facebook.orca" -> "messenger"
            else -> "facebook"
        }
    }
}
