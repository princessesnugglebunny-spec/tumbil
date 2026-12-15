package com.tumbil.app.notify

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.tumbil.app.MainActivity
import com.tumbil.app.R
import com.tumbil.app.TumbilApplication
import com.tumbil.core.model.Reminder
import com.tumbil.core.rules.ReminderRules

/** Posts one summary notification for follow-ups, deliveries and warranties that are due. */
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as TumbilApplication).container
        val reminders = ReminderRules.due(
            now = container.clock.now(),
            followUps = container.repositories.sales.followUps(),
            deliveries = container.repositories.sales.deliveries(),
            warranties = container.repositories.sales.warranties(),
        )
        if (reminders.isNotEmpty()) notify(reminders)
        return Result.success()
    }

    /** Shows the summary when notification permission is granted. */
    private fun notify(reminders: List<Reminder>) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Tumbil reminders", NotificationManager.IMPORTANCE_DEFAULT),
        )
        val open = PendingIntent.getActivity(
            applicationContext,
            0,
            Intent(applicationContext, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = Notification.Builder(applicationContext, CHANNEL)
            .setContentTitle("${reminders.size} thing${if (reminders.size == 1) "" else "s"} need you")
            .setContentText(reminders.take(3).joinToString(" \u00b7 ") { it.title })
            .setSmallIcon(R.drawable.ic_stat_tumbil)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }

    private companion object {
        const val CHANNEL = "tumbil_reminders"
        const val NOTIFICATION_ID = 101
    }
}
