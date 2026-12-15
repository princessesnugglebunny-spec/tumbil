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
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

/** XP earned on one day. */
data class DayXp(val day: LocalDate, val xp: Int)

/** Last-seven-days summary for the progress screen. */
data class WeeklyRecap(
    val totalXp: Int,
    val activeDays: Int,
    val topAction: XpEventType?,
    val byDay: List<DayXp>,
)

/** XP, level, streak, quest, badge and recap rules. */
object GamifyRules {

    private data class QuestTemplate(
        val id: String,
        val title: String,
        val event: XpEventType,
        val target: Int,
        val xp: Int,
    )

    private val levelTitles = listOf(
        "Rookie", "Tinkerer", "Wheeler", "Dealer", "Operator", "Magnate", "Legend",
    )

    private val dailyPool = listOf(
        QuestTemplate("daily-stage", "Advance 3 job stages", XpEventType.JOB_STAGE, 3, 30),
        QuestTemplate("daily-check", "Clear 5 checklist items", XpEventType.CHECKLIST_ITEM, 5, 25),
        QuestTemplate("daily-qa", "Pass photo QA once", XpEventType.PHOTO_QA_PASSED, 1, 20),
        QuestTemplate("daily-stock", "Take in 1 stock item", XpEventType.STOCK_ADDED, 1, 15),
        QuestTemplate("daily-match", "Find a Sniper match", XpEventType.SNIPER_MATCH, 1, 15),
    )

    private val weeklyPool = listOf(
        QuestTemplate("weekly-sale", "Complete 2 sales", XpEventType.SALE_COMPLETED, 2, 100),
        QuestTemplate("weekly-invoice", "Issue 3 invoices", XpEventType.INVOICE_ISSUED, 3, 60),
        QuestTemplate("weekly-stock", "Add 5 stock items", XpEventType.STOCK_ADDED, 5, 50),
        QuestTemplate("weekly-stage", "Advance 10 stages", XpEventType.JOB_STAGE, 10, 70),
        QuestTemplate("weekly-approve", "Approve 5 agent actions", XpEventType.AGENT_APPROVAL, 5, 40),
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
            first.toQuest(QuestPeriod.DAILY, day.toString()),
            second.toQuest(QuestPeriod.DAILY, day.toString()),
            weekly.toQuest(QuestPeriod.WEEKLY, weekStart.toString()),
        )
    }

    /** Converts a template into a quest for [period]. */
    private fun QuestTemplate.toQuest(period: QuestPeriod, key: String): Quest = Quest(
        id = "$id-$key",
        title = title,
        period = period,
        target = target,
        xp = xp,
        periodKey = key,
        eventType = event,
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
        val sales = events.count { it.type == XpEventType.SALE_COMPLETED }
        val stock = events.count { it.type == XpEventType.STOCK_ADDED }
        offer("first-stock", "First Find", "Take in your first stock item.", stock >= 1)
        offer("first-listing", "On the Market", "Draft your first listing.", events.any { it.type == XpEventType.LISTING_CREATED })
        offer("first-sale", "First Sale", "Complete your first sale.", sales >= 1)
        offer("ten-sales", "Wheeler Dealer", "Complete ten sales.", sales >= 10)
        offer("qa-pro", "QA Pro", "Pass photo QA ten times.", events.count { it.type == XpEventType.PHOTO_QA_PASSED } >= 10)
        offer("sniper", "Sniper", "Find five Sniper matches.", events.count { it.type == XpEventType.SNIPER_MATCH } >= 5)
        offer("bookkeeper", "Bookkeeper", "Issue ten invoices.", events.count { it.type == XpEventType.INVOICE_ISSUED } >= 10)
        offer("first-run", "First Run", "Finish the guided tour.", events.any { it.type == XpEventType.ONBOARDING_COMPLETED })
        offer("week-streak", "Week Streak", "Work seven days in a row.", streak >= 7)
        offer("month-streak", "Month Streak", "Work thirty days in a row.", streak >= 30)
        offer("operator", "Operator", "Reach level 5.", level.level >= 5)
        return earned
    }

    /** Summarises the last seven days ending on [today]. */
    fun recap(
        events: List<XpEvent>,
        today: LocalDate,
        zone: TimeZone = TimeZone.UTC,
    ): WeeklyRecap {
        val start = today.minus(6, DateTimeUnit.DAY)
        val byDay = (0..6).map { offset ->
            val day = start.plus(offset, DateTimeUnit.DAY)
            DayXp(day, events.filter { it.at.toLocalDateTime(zone).date == day }.sumOf { it.type.xp })
        }
        val topAction = events
            .filter { it.at.toLocalDateTime(zone).date >= start }
            .groupingBy { it.type }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key
        return WeeklyRecap(
            totalXp = byDay.sumOf { it.xp },
            activeDays = byDay.count { it.xp > 0 },
            topAction = topAction,
            byDay = byDay,
        )
    }
}
