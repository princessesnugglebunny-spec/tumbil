package com.tumbil.core.rules

import com.tumbil.core.Fixtures
import com.tumbil.core.model.Quest
import com.tumbil.core.model.QuestPeriod
import com.tumbil.core.model.XpEvent
import com.tumbil.core.model.XpEventType
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** XP, levels, streaks, quests and badges. */
class GamifyRulesTest {

    @Test
    fun `level thresholds grow`() {
        assertEquals(1, GamifyRules.levelFor(0).level)
        assertEquals(1, GamifyRules.levelFor(99).level)
        assertEquals(2, GamifyRules.levelFor(100).level)
        assertEquals(3, GamifyRules.levelFor(300).level)
        assertEquals("Rookie", GamifyRules.levelFor(0).title)
        assertEquals("Wheeler", GamifyRules.levelFor(300).title)
        assertTrue(GamifyRules.levelFor(150).progress in 0.0..1.0)
    }

    @Test
    fun `streak increments on consecutive days and resets after a gap`() {
        val day = LocalDate(2026, 12, 15)
        assertEquals(1, GamifyRules.streakAfter(null, 0, day))
        assertEquals(5, GamifyRules.streakAfter(day, 5, day))
        assertEquals(6, GamifyRules.streakAfter(LocalDate(2026, 12, 14), 5, day))
        assertEquals(1, GamifyRules.streakAfter(LocalDate(2026, 12, 1), 5, day))
    }

    @Test
    fun `quests are deterministic per day`() {
        val day = LocalDate(2026, 12, 15)
        val first = GamifyRules.questsFor(day)
        val second = GamifyRules.questsFor(day)
        assertEquals(first, second)
        assertEquals(3, first.size)
        assertEquals(2, first.count { it.period == QuestPeriod.DAILY })
        assertEquals(1, first.count { it.period == QuestPeriod.WEEKLY })
    }

    @Test
    fun `quests progress only on their event`() {
        val quests = listOf(
            Quest("q1", "Clear", QuestPeriod.DAILY, 2, 0, 10, "k", XpEventType.CHECKLIST_ITEM),
        )
        val event = XpEvent("e1", XpEventType.CHECKLIST_ITEM, at = Fixtures.at)
        assertEquals(1, GamifyRules.progressQuests(quests, event).first().progress)
        val other = XpEvent("e2", XpEventType.STOCK_ADDED, at = Fixtures.at)
        assertEquals(0, GamifyRules.progressQuests(quests, other).first().progress)
    }

    @Test
    fun `badges are earned once`() {
        val sale = XpEvent("e1", XpEventType.SALE_COMPLETED, at = Fixtures.at)
        val level = GamifyRules.levelFor(0)
        val first = GamifyRules.badgesFor(listOf(sale), 1, level, emptyList(), Fixtures.at)
        assertTrue(first.any { it.id == "first-sale" })
        val again = GamifyRules.badgesFor(listOf(sale), 1, level, first, Fixtures.at)
        assertEquals(emptyList<Any>(), again)
    }

    @Test
    fun `ten sales earn both sale badges`() {
        val events = (1..10).map { XpEvent("e$it", XpEventType.SALE_COMPLETED, at = Fixtures.at) }
        val badges = GamifyRules.badgesFor(events, 1, GamifyRules.levelFor(0), emptyList(), Fixtures.at)
        assertTrue(badges.any { it.id == "first-sale" })
        assertTrue(badges.any { it.id == "ten-sales" })
    }

    @Test
    fun `recap counts only the last seven days`() {
        val today = LocalDate(2026, 12, 15)
        val events = listOf(
            XpEvent("e1", XpEventType.SALE_COMPLETED, at = Instant.parse("2026-12-15T01:00:00Z")),
            XpEvent("e2", XpEventType.STOCK_ADDED, at = Instant.parse("2026-12-14T01:00:00Z")),
            XpEvent("e3", XpEventType.SALE_COMPLETED, at = Instant.parse("2026-12-10T01:00:00Z")),
            XpEvent("e4", XpEventType.STOCK_ADDED, at = Instant.parse("2026-12-01T01:00:00Z")),
        )
        val recap = GamifyRules.recap(events, today)
        assertEquals(60, recap.totalXp)
        assertEquals(3, recap.activeDays)
        assertEquals(XpEventType.SALE_COMPLETED, recap.topAction)
        assertEquals(7, recap.byDay.size)
        assertEquals(today, recap.byDay.last().day)
    }

    @Test
    fun `daily quests rotate through the whole pool`() {
        val days = (0..9).map { offset -> LocalDate(2026, 12, 1 + offset) }
        val seen = days
            .flatMap { day -> GamifyRules.questsFor(day).filter { it.period == QuestPeriod.DAILY } }
            .map { it.eventType }
            .toSet()
        assertEquals(5, seen.size)
        assertEquals(GamifyRules.questsFor(days.first()), GamifyRules.questsFor(days.first()))
    }
}
