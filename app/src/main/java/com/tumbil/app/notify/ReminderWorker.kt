package com.tumbil.app.notify

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.tumbil.app.TumbilApplication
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
        if (reminders.isNotEmpty()) {
            Notifier.post(
                context = applicationContext,
                id = NOTIFICATION_ID,
                channelId = Notifier.REMINDER_CHANNEL,
                channelName = "Tumbil reminders",
                title = "${reminders.size} thing${if (reminders.size == 1) "" else "s"} need you",
                text = reminders.take(3).joinToString(" \u00b7 ") { it.title },
            )
        }
        return Result.success()
    }

    private companion object {
        const val NOTIFICATION_ID = 101
    }
}
