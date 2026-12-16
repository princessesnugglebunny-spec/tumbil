package com.tumbil.core.rules

import com.tumbil.core.Fixtures
import com.tumbil.core.model.Delivery
import com.tumbil.core.model.DeliveryMethod
import com.tumbil.core.model.DeliveryStatus
import com.tumbil.core.model.FollowUpTask
import kotlin.time.Duration.Companion.days
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

/** The bookings timeline. */
class BookingRulesTest {

    @Test
    fun `deliveries and follow-ups are merged in time order`() {
        val now = Fixtures.at
        val later = Delivery("dl1", "d1", DeliveryMethod.DELIVERY, scheduledAt = now + 3.days)
        val sooner = FollowUpTask("f1", "Call Sam", now + 1.days)
        val bookings = BookingRules.upcoming(now, deliveries = listOf(later), followUps = listOf(sooner))
        assertEquals(listOf("f1", "dl1"), bookings.map { it.refId })
        assertEquals("Call Sam", bookings.first().title)
    }

    @Test
    fun `past, done and unscheduled entries are excluded`() {
        val now = Fixtures.at
        val bookings = BookingRules.upcoming(
            now,
            deliveries = listOf(
                Delivery("dl1", "d1", DeliveryMethod.PICKUP, scheduledAt = now - 1.days),
                Delivery("dl2", "d1", DeliveryMethod.PICKUP, scheduledAt = now + 1.days, status = DeliveryStatus.DELIVERED),
                Delivery("dl3", "d1", DeliveryMethod.PICKUP),
            ),
            followUps = listOf(
                FollowUpTask("f1", "Done", now + 1.days, done = true),
                FollowUpTask("f2", "Far", now + 40.days),
            ),
        )
        assertEquals(emptyList<Any>(), bookings)
    }

    @Test
    fun `the horizon is respected`() {
        val now = Fixtures.at
        val task = FollowUpTask("f1", "Later", now + 10.days)
        assertEquals(0, BookingRules.upcoming(now, horizonDays = 5, followUps = listOf(task)).size)
        assertEquals(1, BookingRules.upcoming(now, horizonDays = 14, followUps = listOf(task)).size)
        assertThrows(IllegalArgumentException::class.java) {
            BookingRules.upcoming(now, horizonDays = -1)
        }
    }
}
