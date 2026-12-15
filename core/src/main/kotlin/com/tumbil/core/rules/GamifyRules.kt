package com.tumbil.core.rules

import com.tumbil.core.model.Badge
import com.tumbil.core.model.LevelInfo
import com.tumbil.core.model.Quest
import com.tumbil.core.model.QuestPeriod
import com.tumbil.core.model.XpEvent
import com.tumbil.core.model.XpEventType
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus

/** XP, level, streak, quest and badge rules. */
object GamifyRules {

    private val levelTitles = listOf(
        "Rookie", "Tinkerer", "Wheeler", "Dealer", "Operator", "Magnate", "Legend",
    )

    private val dailyPool = listOf(
        Triple("daily-stage", "Advance 3 job stages", XpEventType.JOB_STAGE),
        Triple("daily-check", "Clear 5 checklist items", XpEventType.CHECKLIST_ITEM),
        Triple("daily-qa", "Pass photo QA once", XpEventType.PHOTO_QA_PASSED),
    )

    private val weeklyPool = listOf(
        Triple("weekly-sale", "Complete 2 sales", XpEventType.SALE_COMPLETED),
        Triple("weekly-invoice", "Issue 3 invoices", XpEventType.INVOICE_ISSUED),
        Triple("weekly-stock", "Add 5 stock items", XpEventType.STOCK_ADDED),
    )

    /** Returns the XP needed to reach [level] (level 1 starts at 0). */
    fun thresholdFor(level: Int): Int = 50 * level * (level - 1)

    /** Returns the display title for [level]. */
    fun titleFor(level: Int): String = levelTitles.getOrElse(level - 1) { levelTitles.last() }

    /** Computes the level, title and progress for [xp]. */
    fun levelFor(xp: Int): LevelInfo {
        var level = 1
        while (thresholdFor(level + 1) <= xp) level += 1
        val current = thresholdFor(level)
        val next = thresholdFor(level + 1)
        val progress = if (next == current) 1.0 else (xp - current).toDouble() / (next - current)
        return LevelInfo(level, titleFor(level), xp, next, progress.coerceIn(0.0, 1.0))
    }

    /** Returns the streak after activity on [today]. */
    fun streakAfter(lastActiveDay: LocalDate?, streak: Int, today: LocalDate): Int = when {
        lastActiveDay == null -> 1
        lastActiveDay == today -> streak
        today.toEpochDays() - lastActiveDay.toEpochDays() == 1 -> streak + 1
        else -> 1
    }

    /** Generates the two daily quests and one weekly quest for [day]. */
    fun questsFor(day: LocalDate): List<Quest> {
        val dayIndex = day.toEpochDays().toInt()
        val first = dailyPool[Math.floorMod(dayIndex, dailyPool.size)]
        val second = dailyPool[Math.floorMod(dayIndex + 1, dailyPool.size)]
        val weekStart = day.minus(day.dayOfWeek.ordinal, DateTimeUnit.DAY)
        val weekly = weeklyPool[Math.floorMod(weekStart.toEpochDays().toInt() / 7, weeklyPool.size)]
        return listOf(
            first.toQuest(QuestPeriod.DAILY, target = 3, xp = 30, key = day.toString()),
            second.toQuest(QuestPeriod.DAILY, target = 5, xp = 25, key = day.toString()),
            weekly.toQuest(QuestPeriod.WEEKLY, target = 2, xp = 100, key = weekStart.toString()),
        )
    }

    /** Converts a pool entry into a quest for [period]. */
    private fun Triple<String, String, XpEventType>.toQuest(
        period: QuestPeriod,
        target: Int,
        xp: Int,
        key: String,
    ): Quest = Quest(
        id = "$first-$key",
        title = second,
        period = period,
        target = target,
        xp = xp,
        periodKey = key,
        eventType = third,
    )

    /** Increments matching incomplete quests for [event]. */
    fun progressQuests(quests: List<Quest>, event: XpEvent): List<Quest> = quests.map { quest ->
        if (quest.eventType == event.type && !quest.isComplete()) {
            quest.copy(progress = (quest.progress + 1).coerceAtMost(quest.target))
        } else {
            quest
        }
    }

    /** Returns badges newly earned from [events], [streak] and [level]. */
    fun badgesFor(
        events: List<XpEvent>,
        streak: Int,
        level: LevelInfo,
        existing: List<Badge>,
        now: Instant,
    ): List<Badge> {
        val earned = mutableListOf<Badge>()
        fun offer(id: String, name: String, description: String, condition: Boolean) {
            if (condition && existing.none { it.id == id } && earned.none { it.id == id }) {
                earned += Badge(id, name, description, now)
            }
        }
        offer("first-sale", "First Sale", "Complete your first sale.", events.any { it.type == XpEventType.SALE_COMPLETED })
        offer("qa-pro", "QA Pro", "Pass photo QA ten times.", events.count { it.type == XpEventType.PHOTO_QA_PASSED } >= 10)
        offer("sniper", "Sniper", "Find five Sniper matches.", events.count { it.type == XpEventType.SNIPER_MATCH } >= 5)
        offer("week-streak", "Week Streak", "Work seven days in a row.", streak >= 7)
        offer("operator", "Operator", "Reach level 5.", level.level >= 5)
        return earned
    }
}
