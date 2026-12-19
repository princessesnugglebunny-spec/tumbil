package com.tumbil.app.notify

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.tumbil.app.TumbilApplication
import com.tumbil.core.rules.BackupRetentionRules
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Writes a daily workspace backup and keeps the newest ones.
 *
 * Files live in the app's external files directory (`backups/`), inside the
 * app sandbox: they survive app-data loss of the database but not the phone.
 */
class AutoBackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as TumbilApplication).container
        val directory = File(
            applicationContext.getExternalFilesDir(null) ?: applicationContext.filesDir,
            "backups",
        ).apply { mkdirs() }
        val file = File(directory, "backup-${System.currentTimeMillis()}.json")
        file.writeText(container.backup.exportJson())
        BackupRetentionRules.toDelete(directory.list()?.toList().orEmpty()).forEach { name ->
            File(directory, name).delete()
        }
        container.mediaGc.clean(container.repositories.data.value)
        container.deviceSettings.saveLastBackup(container.clock.now())
        return Result.success()
    }
}

/** Schedules or cancels the daily backup. */
object AutoBackupScheduler {

    private const val WORK_NAME = "tumbil-auto-backup"

    /** Enqueues the daily worker, keeping an existing schedule. */
    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<AutoBackupWorker>(1, TimeUnit.DAYS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiresBatteryNotLow(true)
                    .build(),
            )
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    /** Stops the daily backup. */
    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
    }
}
