package com.tumbil.app.notify

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.tumbil.app.TumbilApplication
import com.tumbil.core.rules.DigestRules
import java.util.concurrent.TimeUnit

/** Posts one weekly review notification. */
class WeeklyDigestWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as TumbilApplication).container
        val data = container.repositories.data.value
        val lines = DigestRules.build(
            now = container.clock.now(),
            stock = data.stock,
            deals = data.deals,
            warranties = data.warranties,
            catalogParts = data.catalogParts,
        )
        Notifier.post(
            context = applicationContext,
            id = NOTIFICATION_ID,
            channelId = Notifier.AUTOMATION_CHANNEL,
            channelName = "Tumbil automations",
            title = "Weekly review",
            text = lines.take(3).joinToString(" \u00b7 "),
        )
        return Result.success()
    }

    private companion object {
        const val NOTIFICATION_ID = 300
    }
}

/** Schedules the weekly digest exactly once. */
object WeeklyDigestScheduler {

    private const val WORK_NAME = "tumbil-weekly-digest"

    /** Enqueues the periodic worker, keeping any existing schedule. */
    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<WeeklyDigestWorker>(7, TimeUnit.DAYS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiresBatteryNotLow(true)
                    .build(),
            )
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }
}
