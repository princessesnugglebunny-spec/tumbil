package com.tumbil.app.notify

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.tumbil.app.AppContainer
import com.tumbil.app.TumbilApplication
import com.tumbil.core.model.AutomationEffect
import com.tumbil.core.model.Job
import com.tumbil.core.model.JobStage
import com.tumbil.core.rules.AutomationInputs
import com.tumbil.core.backup.BackupBundle
import com.tumbil.core.model.ProposalStatus
import com.tumbil.core.rules.AutomationRules
import com.tumbil.core.rules.ProactiveRules
import java.util.concurrent.TimeUnit
import kotlin.time.Duration.Companion.days

/**
 * Runs the enabled automation rules once, records what fired, and posts one
 * notification per effect. Deposit rules also create a follow-up task, and
 * early-stage jobs get their research lines.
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
        if (result.effects.isNotEmpty()) {
            container.repositories.automation.saveState(result.state)
            execute(container, result.effects)
        }
        research(container, data.jobs)
        learn(container, data.jobs)
        proactive(container, data)
        return Result.success()
    }

    /** Runs effects: follow-ups for deals and one notification each. */
    private fun execute(container: AppContainer, effects: List<AutomationEffect>) {
        effects.forEachIndexed { index, effect ->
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
    }

    /** Adds research lines to a few early-stage jobs that have none yet. */
    private fun research(container: AppContainer, jobs: List<Job>) {
        jobs.filter { it.stage == JobStage.RECEIVED || it.stage == JobStage.DIAGNOSING }
            .filter { job -> job.checklist.none { it.label.startsWith("[research]") } }
            .take(MAX_RESEARCH)
            .forEach { job ->
                runCatching { container.research.research(job.id) }
            }
    }

    /** Captures knowledge from a few sold jobs that have not been captured yet. */
    private fun learn(container: AppContainer, jobs: List<Job>) {
        jobs.filter { it.stage == JobStage.SOLD && it.learningDocId == null }
            .take(MAX_RESEARCH)
            .forEach { job ->
                runCatching { container.learning.capture(job.id) }
            }
    }

    /** Queues agent proposals for waiting work, one per distinct action. */
    private fun proactive(container: AppContainer, data: BackupBundle) {
        ProactiveRules.build(
            now = container.clock.now(),
            deals = data.deals,
            deliveries = data.deliveries,
            warranties = data.warranties,
            claims = data.warrantyClaims,
            conversations = data.conversations,
            messages = data.messages,
            staffResponseMinutes = container.repositories.settings.slaPolicy().staffResponseMinutes,
        ).forEach { action ->
            val queued = container.agent.proposals().any {
                it.status == ProposalStatus.PENDING &&
                    it.toolName == action.toolName &&
                    it.arguments == action.arguments
            }
            if (!queued) container.agent.propose(action.toolName, action.arguments)
        }
    }

    private companion object {
        const val NOTIFICATION_BASE = 200
        const val MAX_RESEARCH = 3
    }
}

/** Schedules the daily automation pass exactly once. */
object AutomationScheduler {

    private const val WORK_NAME = "tumbil-automations"

    /** Enqueues the periodic worker, keeping any existing schedule. */
    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<AutomationWorker>(1, TimeUnit.DAYS)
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
