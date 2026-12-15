package com.tumbil.app.notify

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.tumbil.app.TumbilApplication
import com.tumbil.core.model.AutomationKind
import com.tumbil.core.rules.AutomationInputs
import com.tumbil.core.rules.AutomationRules
import kotlin.time.Duration.Companion.days

/**
 * Runs the enabled automation rules once, records what fired, and posts one
 * notification per effect. Deposit rules also create a follow-up task.
 */
class AutomationWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as TumbilApplication).container
        val data = container.repositories.data.value
        val result = AutomationRules.evaluate(
            now = container.clock.now(),
            settings = container.repositories.automation.settings(),
            state = container.repositories.automation.state(),
            inputs = AutomationInputs(
                deals = data.deals,
                deliveries = data.deliveries,
                warranties = data.warranties,
                conversations = data.conversations,
                messages = data.messages,
                catalogParts = data.catalogParts,
                stock = data.stock,
                staffResponseMinutes = container.repositories.settings.slaPolicy().staffResponseMinutes,
            ),
        )
        if (result.effects.isEmpty()) return Result.success()
        container.repositories.automation.saveState(result.state)
        result.effects.forEachIndexed { index, effect ->
            if (effect.createFollowUp && effect.dealId != null) {
                container.deals.addFollowUp(
                    title = effect.title,
                    dueAt = container.clock.now() + 1.days,
                    dealId = effect.dealId,
                )
            }
            Notifier.post(
                context = applicationContext,
                id = NOTIFICATION_BASE + index,
                channelId = Notifier.AUTOMATION_CHANNEL,
                channelName = "Tumbil automations",
                title = effect.title,
                text = effect.body,
            )
        }
        return Result.success()
    }

    private companion object {
        const val NOTIFICATION_BASE = 200
    }
}

/** Schedules the daily automation pass exactly once. */
object AutomationScheduler {

    private const val WORK_NAME = "tumbil-automations"

    /** Enqueues the periodic worker, keeping any existing schedule. */
    fun schedule(context: Context) {
        val request = androidx.work.PeriodicWorkRequestBuilder<AutomationWorker>(
            1,
            java.util.concurrent.TimeUnit.DAYS,
        )
            .setConstraints(
                androidx.work.Constraints.Builder()
                    .setRequiresBatteryNotLow(true)
                    .build(),
            )
            .build()
        androidx.work.WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(
                WORK_NAME,
                androidx.work.ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
    }
}
