package com.tumbil.core.rules

import com.tumbil.core.Fixtures
import com.tumbil.core.model.Quest
import com.tumbil.core.model.QuestPeriod
import com.tumbil.core.model.XpEvent
import com.tumbil.core.model.XpEventType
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
}
