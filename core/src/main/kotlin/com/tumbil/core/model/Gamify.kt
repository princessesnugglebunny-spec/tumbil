package com.tumbil.core.model

import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

/** One XP award. */
@Serializable
data class XpEvent(
    val id: String,
    val type: XpEventType,
    val detail: String = "",
    val at: Instant,
)

/** An earned achievement. */
@Serializable
data class Badge(
    val id: String,
    val name: String,
    val description: String,
    val earnedAt: Instant,
)

/** A generated daily or weekly goal. */
@Serializable
data class Quest(
    val id: String,
    val title: String,
    val period: QuestPeriod,
    val target: Int,
    val progress: Int = 0,
    val xp: Int,
    val periodKey: String,
    val eventType: XpEventType,
) {
    /** Returns true when the quest reached its target. */
    fun isComplete(): Boolean = progress >= target
}

/** The whole persisted gamification state. */
@Serializable
data class GamifyState(
    val xp: Int = 0,
    val streakDays: Int = 0,
    val lastActiveDay: LocalDate? = null,
    val badges: List<Badge> = emptyList(),
    val quests: List<Quest> = emptyList(),
    val enabled: Boolean = true,
)

/** A computed level with its title and progress to the next level. */
@Serializable
data class LevelInfo(
    val level: Int,
    val title: String,
    val xp: Int,
    val nextLevelXp: Int?,
    val progress: Double,
)
