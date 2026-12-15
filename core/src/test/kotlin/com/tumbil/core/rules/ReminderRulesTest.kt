package com.tumbil.core.rules

import com.tumbil.core.Fixtures
import com.tumbil.core.model.Delivery
import com.tumbil.core.model.DeliveryMethod
import com.tumbil.core.model.DeliveryStatus
import com.tumbil.core.model.FollowUpTask
import com.tumbil.core.model.ReminderKind
import com.tumbil.core.model.Warranty
import com.tumbil.core.model.WarrantyStatus
import kotlin.time.Duration.Companion.days
import kotlinx.datetime.Instant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Reminder selection and ordering. */
class ReminderRulesTest {

    private val now: Instant = Fixtures.at

    @Test
    fun `due follow-ups, deliveries and warranties are collected in order`() {
        val overdue = FollowUpTask("f1", "Call Sam", now - 1.days)
        val soon = FollowUpTask("f2", "Order seal", now + 2.days)
        val later = FollowUpTask("f3", "Service fridge", now + 9.days)
        val done = FollowUpTask("f4", "Old task", now - 2.days, done = true)
        val delivery = Delivery("d1", "deal", DeliveryMethod.DELIVERY, scheduledAt = now + 1.days)
        val unscheduled = Delivery("d2", "deal", DeliveryMethod.PICKUP)
        val warranty = Warranty(
            id = "w1",
            stockItemId = "s1",
            dealId = "deal",
            soldAt = now - 89.days,
            warrantyUntil = now + 1.days,
            status = WarrantyStatus.ACTIVE,
        )
        val expired = warranty.copy(id = "w2", status = WarrantyStatus.EXPIRED)

        val reminders = ReminderRules.due(
            now = now,
            followUps = listOf(overdue, soon, later, done),
            deliveries = listOf(delivery, unscheduled),
            warranties = listOf(warranty, expired),
        )

        assertEquals(4, reminders.size)
        assertEquals(overdue.id, reminders.first().refId)
        assertTrue(reminders.any { it.kind == ReminderKind.DELIVERY && it.refId == "d1" })
        assertTrue(reminders.any { it.kind == ReminderKind.WARRANTY && it.refId == "w1" })
        assertTrue(reminders.none { it.refId in setOf("f3", "f4", "d2", "w2") })
        assertTrue(reminders.zipWithNext().all { (a, b) -> a.dueAt <= b.dueAt })
    }

    @Test
    fun `overdue follow-ups say so`() {
        val overdue = FollowUpTask("f1", "Call Sam", now - 1.days)
        val reminder = ReminderRules.due(now, followUps = listOf(overdue)).single()
        assertEquals("Overdue", reminder.detail)
    }

    @Test
    fun `a zero horizon includes only what is already due`() {
        val due = FollowUpTask("f1", "Now", now)
        val soon = FollowUpTask("f2", "Later", now + 1.days)
        assertEquals(1, ReminderRules.due(now, horizonDays = 0, followUps = listOf(due, soon)).size)
    }
}
