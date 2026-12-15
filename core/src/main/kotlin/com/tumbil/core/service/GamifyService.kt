package com.tumbil.core.service

import com.tumbil.core.model.GamifyState
import com.tumbil.core.model.IdGenerator
import com.tumbil.core.model.LevelInfo
import com.tumbil.core.model.Quest
import com.tumbil.core.model.XpEvent
import com.tumbil.core.model.XpEventType
import com.tumbil.core.rules.GamifyRules
import com.tumbil.core.support.ActivitySink
import com.tumbil.core.support.TimeSource
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/**
 * Records XP, streaks, quests and badges.
 *
 * Implements [ActivitySink] so domain services can award progress without
 * knowing about gamification.
 */
class GamifyService(
    private val gamify: GamifyRepository,
    private val ids: IdGenerator,
    private val time: TimeSource,
    private val zone: TimeZone = TimeZone.currentSystemDefault(),
) : ActivitySink {

    /** Awards XP for one activity and advances quests, streak and badges. */
    override fun record(type: XpEventType, detail: String) {
        val state = gamify.state()
        if (!state.enabled) return
        val now = time.now()
        val today = now.toLocalDateTime(zone).date
        val event = XpEvent(ids.next(), type, detail, now)
        gamify.saveEvent(event)

        val previousQuests = ensureQuests(state, today)
        val quests = GamifyRules.progressQuests(previousQuests, event)
        val completed = quests.filter { quest ->
            quest.isComplete() && previousQuests.none { it.id == quest.id && it.isComplete() }
        }
        val xp = state.xp + type.xp + completed.sumOf { it.xp }
        val streak = GamifyRules.streakAfter(state.lastActiveDay, state.streakDays, today)
        val level = GamifyRules.levelFor(xp)
        val badges = state.badges + GamifyRules.badgesFor(
            events = gamify.events() + event,
            streak = streak,
            level = level,
            existing = state.badges,
            now = now,
        )
        gamify.saveState(
            state.copy(
                xp = xp,
                streakDays = streak,
                lastActiveDay = today,
                quests = quests,
                badges = badges,
            ),
        )
    }

    /** Returns the current state, refreshing quests for today. */
    fun state(): GamifyState {
        val state = gamify.state()
        val today = time.now().toLocalDateTime(zone).date
        return state.copy(quests = ensureQuests(state, today))
    }

    /** Returns the computed level for the current XP. */
    fun level(): LevelInfo = GamifyRules.levelFor(state().xp)

    /** Returns today's quests. */
    fun quests(): List<Quest> = state().quests

    /** Turns gamification on or off and returns the updated state. */
    fun toggle(enabled: Boolean): GamifyState {
        val state = gamify.state()
        val updated = state.copy(enabled = enabled)
        gamify.saveState(updated)
        return updated
    }

    /** Keeps existing quest progress when the period keys still match. */
    private fun ensureQuests(state: GamifyState, today: kotlinx.datetime.LocalDate): List<Quest> {
        val fresh = GamifyRules.questsFor(today)
        val existing = state.quests.associateBy { it.id }
        return fresh.map { existing[it.id] ?: it }
    }
}
