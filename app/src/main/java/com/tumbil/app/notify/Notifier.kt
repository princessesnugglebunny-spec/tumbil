package com.tumbil.app.notify

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import androidx.core.content.ContextCompat
import com.tumbil.app.MainActivity
import com.tumbil.app.R

/** Shared notification posting for reminders and automations. */
object Notifier {

    /** Channel for due reminders. */
    const val REMINDER_CHANNEL = "tumbil_reminders"

    /** Channel for automation results. */
    const val AUTOMATION_CHANNEL = "tumbil_automations"

    /**
     * Posts a notification when permission is granted.
     *
     * Returns false when permission is missing (the caller can ignore it).
     */
    fun post(
        context: Context,
        id: Int,
        channelId: String,
        channelName: String,
        title: String,
        text: String,
        deepLink: String? = null,
    ): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(channelId, channelName, NotificationManager.IMPORTANCE_DEFAULT),
        )
        val openTarget = if (deepLink != null) {
            Intent(Intent.ACTION_VIEW, Uri.parse(deepLink), context, MainActivity::class.java)
        } else {
            Intent(context, MainActivity::class.java)
        }
        val open = PendingIntent.getActivity(
            context,
            deepLink?.hashCode() ?: 0,
            openTarget,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = Notification.Builder(context, channelId)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_stat_tumbil)
            .setContentIntent(open)
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(context, R.drawable.ic_stat_tumbil),
                    "Open",
                    open,
                ).build(),
            )
            .setAutoCancel(true)
            .build()
        manager.notify(id, notification)
        return true
    }
}
