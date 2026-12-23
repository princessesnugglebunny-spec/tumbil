package com.tumbil.core.rules

import com.tumbil.core.Fixtures
import com.tumbil.core.model.AutomationKind
import com.tumbil.core.model.AutomationSettings
import com.tumbil.core.model.AutomationState
import com.tumbil.core.model.CatalogPart
import com.tumbil.core.model.Conversation
import com.tumbil.core.model.ConversationStatus
import com.tumbil.core.model.DealStage
import com.tumbil.core.model.Deal
import com.tumbil.core.model.Delivery
import com.tumbil.core.model.DeliveryMethod
import com.tumbil.core.model.DeliveryStatus
import com.tumbil.core.model.Invoice
import com.tumbil.core.model.InvoiceLine
import com.tumbil.core.model.InvoiceStatus
import com.tumbil.core.model.Job
import com.tumbil.core.model.JobStage
import com.tumbil.core.model.Message
import com.tumbil.core.model.MessageDirection
import com.tumbil.core.model.Money
import com.tumbil.core.model.StockStatus
import com.tumbil.core.model.Warranty
import com.tumbil.core.model.WarrantyStatus
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Built-in automation rules, dedupe and cooldown. */
class AutomationRulesTest {

    private val now = Fixtures.at
    private val allOn = AutomationSettings(AutomationKind.entries.map { it.id }.toSet())

    private fun evaluate(
        inputs: AutomationInputs = AutomationInputs(),
        settings: AutomationSettings = allOn,
        state: AutomationState = AutomationState(),
        at: kotlinx.datetime.Instant = now,
    ) = AutomationRules.evaluate(at, settings, state, inputs)

    @Test
    fun `buyer waiting fires only after the SLA`() {
        val conversation = Conversation("c1", "Sam", lastMessageAt = now)
        val waited = Message("m1", "c1", MessageDirection.INBOUND, "Hello?", now - 20.minutes)
        val early = Message("m1", "c1", MessageDirection.INBOUND, "Hello?", now - 5.minutes)
        assertEquals(
            1,
            evaluate(AutomationInputs(conversations = listOf(conversation), messages = listOf(waited)))
                .effects.count { it.ruleId == AutomationKind.BUYER_WAITING.id },
        )
        assertEquals(
            0,
            evaluate(AutomationInputs(conversations = listOf(conversation), messages = listOf(early)))
                .effects.count { it.ruleId == AutomationKind.BUYER_WAITING.id },
        )
    }

    @Test
    fun `stale listing fires after the threshold`() {
        fun job(changed: kotlinx.datetime.Instant) = Job(
            "j1", "s1", stage = JobStage.LISTED, createdAt = now - 60.days, updatedAt = changed,
        )
        assertEquals(1, evaluate(AutomationInputs(jobs = listOf(job(now - 30.days)))).effects.count { it.ruleId == AutomationKind.STALE_LISTING.id })
        assertEquals(0, evaluate(AutomationInputs(jobs = listOf(job(now - 2.days)))).effects.count { it.ruleId == AutomationKind.STALE_LISTING.id })
    }

    @Test
    fun `invoice overdue fires only for old issued invoices`() {
        fun invoice(status: InvoiceStatus, issued: kotlinx.datetime.Instant?) = Invoice(
            "i1", "INV-1", "d1", "s1", "Sam",
            listOf(InvoiceLine("Fridge", 1, Money.of(100))), status = status, issuedAt = issued,
        )
        val old = now - 30.days
        assertEquals(1, evaluate(AutomationInputs(invoices = listOf(invoice(InvoiceStatus.ISSUED, old)))).effects.count { it.ruleId == AutomationKind.INVOICE_OVERDUE.id })
        assertEquals(0, evaluate(AutomationInputs(invoices = listOf(invoice(InvoiceStatus.ISSUED, now)))).effects.count { it.ruleId == AutomationKind.INVOICE_OVERDUE.id })
        assertEquals(0, evaluate(AutomationInputs(invoices = listOf(invoice(InvoiceStatus.PAID, old)))).effects.count { it.ruleId == AutomationKind.INVOICE_OVERDUE.id })
        assertEquals(0, evaluate(AutomationInputs(invoices = listOf(invoice(InvoiceStatus.DRAFT, null)))).effects.count { it.ruleId == AutomationKind.INVOICE_OVERDUE.id })
    }

    @Test
    fun `post-sale follow-up fires once in its window`() {
        fun sold(daysAgo: Long) = Deal(
            "d1", "Sam", stage = DealStage.SOLD, soldAt = now - daysAgo.days, createdAt = now - 60.days,
        )
        assertEquals(1, evaluate(AutomationInputs(deals = listOf(sold(10)))).effects.count { it.ruleId == AutomationKind.POST_SALE_FOLLOW_UP.id })
        assertEquals(0, evaluate(AutomationInputs(deals = listOf(sold(2)))).effects.count { it.ruleId == AutomationKind.POST_SALE_FOLLOW_UP.id })
        assertEquals(0, evaluate(AutomationInputs(deals = listOf(sold(30)))).effects.count { it.ruleId == AutomationKind.POST_SALE_FOLLOW_UP.id })
    }

    @Test
    fun `paused or closed conversations do not fire`() {
        val waited = Message("m1", "c1", MessageDirection.INBOUND, "Hello?", now - 20.minutes)
        assertEquals(0, evaluate(AutomationInputs(conversations = listOf(Conversation("c1", "Sam", paused = true, lastMessageAt = now)), messages = listOf(waited))).effects.size)
        assertEquals(0, evaluate(AutomationInputs(conversations = listOf(Conversation("c1", "Sam", status = ConversationStatus.CLOSED, lastMessageAt = now)), messages = listOf(waited))).effects.size)
    }

    @Test
    fun `warranty fires inside fourteen days only`() {
        fun warranty(until: kotlinx.datetime.Instant) = Warranty(
            "w1", "s1", "d1", soldAt = now - 80.days, warrantyUntil = until, status = WarrantyStatus.ACTIVE,
        )
        val inputs = { until: kotlinx.datetime.Instant ->
            AutomationInputs(warranties = listOf(warranty(until)))
        }
        assertEquals(1, evaluate(inputs(now + 5.days)).effects.size)
        assertEquals(0, evaluate(inputs(now + 20.days)).effects.size)
        assertEquals(0, evaluate(inputs(now - 1.days)).effects.size)
        assertEquals(0, evaluate(AutomationInputs(warranties = listOf(warranty(now + 5.days).copy(status = WarrantyStatus.EXPIRED)))).effects.size)
    }

    @Test
    fun `low parts fire with their count`() {
        val result = evaluate(
            AutomationInputs(
                catalogParts = listOf(
                    CatalogPart("p1", "Seal", stockQty = 1),
                    CatalogPart("p2", "Pump", stockQty = 9),
                ),
            ),
        )
        val effect = result.effects.single { it.ruleId == AutomationKind.LOW_PARTS.id }
        assertTrue(effect.title.contains("Seal"))
        assertTrue(effect.body.contains("1 left"))
    }

    @Test
    fun `deposit without handover asks for a follow-up`() {
        val deal = Fixtures.deal().copy(stage = DealStage.DEPOSIT)
        val effect = evaluate(AutomationInputs(deals = listOf(deal))).effects
            .single { it.ruleId == AutomationKind.DEPOSIT_PICKUP.id }
        assertTrue(effect.createFollowUp)
        assertEquals(deal.id, effect.dealId)

        val booked = Delivery("dl1", deal.id, DeliveryMethod.PICKUP, scheduledAt = now + 1.days)
        assertEquals(
            0,
            evaluate(AutomationInputs(deals = listOf(deal), deliveries = listOf(booked)))
                .effects.count { it.ruleId == AutomationKind.DEPOSIT_PICKUP.id },
        )
    }

    @Test
    fun `aging stock ignores sold items`() {
        val old = Fixtures.stock().copy(createdAt = now - 31.days)
        assertEquals(1, evaluate(AutomationInputs(stock = listOf(old))).effects.count { it.ruleId == AutomationKind.AGING_STOCK.id })
        assertEquals(0, evaluate(AutomationInputs(stock = listOf(old.copy(status = StockStatus.SOLD)))).effects.size)
        assertEquals(0, evaluate(AutomationInputs(stock = listOf(old.copy(createdAt = now - 5.days)))).effects.size)
    }

    @Test
    fun `aging stock suggests a price cut when one is priced`() {
        val old = Fixtures.stock().copy(
            createdAt = now - 31.days,
            purchaseCost = Money.of(50),
            salePrice = Money.of(200),
        )
        val effect = evaluate(AutomationInputs(stock = listOf(old))).effects
            .single { it.ruleId == AutomationKind.AGING_STOCK.id }
        assertTrue(effect.body.contains("Try A\$170.00"))
        assertTrue(effect.body.contains("A\$30.00 off"))

        val unpriced = old.copy(salePrice = null)
        val plain = evaluate(AutomationInputs(stock = listOf(unpriced))).effects
            .single { it.ruleId == AutomationKind.AGING_STOCK.id }
        assertFalse(plain.body.contains("Try"))
    }

    @Test
    fun `delivery due within two days`() {
        val soon = Delivery("dl1", "d1", DeliveryMethod.DELIVERY, scheduledAt = now + 1.days)
        val late = soon.copy(id = "dl2", scheduledAt = now + 9.days)
        val done = soon.copy(id = "dl3", status = DeliveryStatus.DELIVERED)
        assertEquals(1, evaluate(AutomationInputs(deliveries = listOf(soon, late, done))).effects.count { it.ruleId == AutomationKind.DELIVERY_DUE.id })
    }

    @Test
    fun `disabled rules do not run`() {
        val inputs = AutomationInputs(catalogParts = listOf(CatalogPart("p1", "Seal", stockQty = 0)))
        assertEquals(0, evaluate(inputs, settings = AutomationSettings(emptySet())).effects.size)
    }

    @Test
    fun `cooldown suppresses repeats then allows them again`() {
        val inputs = AutomationInputs(catalogParts = listOf(CatalogPart("p1", "Seal", stockQty = 0)))
        val first = evaluate(inputs)
        assertEquals(1, first.effects.size)
        assertTrue(first.state.lastFired.containsKey("low-parts:p1"))

        val immediately = evaluate(inputs, state = first.state)
        assertEquals(0, immediately.effects.size)

        val tomorrow = evaluate(inputs, state = first.state, at = now + 1.days + 1.seconds)
        assertEquals(1, tomorrow.effects.size)
    }

    @Test
    fun `default settings enable the informative rules`() {
        val defaults = AutomationSettings()
        assertTrue(defaults.isEnabled(AutomationKind.BUYER_WAITING))
        assertTrue(defaults.isEnabled(AutomationKind.WARRANTY_EXPIRING))
        assertTrue(defaults.isEnabled(AutomationKind.LOW_PARTS))
        assertFalse(defaults.isEnabled(AutomationKind.AGING_STOCK))
        val toggled = defaults.with(AutomationKind.AGING_STOCK, true)
        assertTrue(toggled.isEnabled(AutomationKind.AGING_STOCK))
        assertFalse(toggled.with(AutomationKind.LOW_PARTS, false).isEnabled(AutomationKind.LOW_PARTS))
    }

    @Test
    fun `thresholds follow the settings`() {
        val old = Fixtures.stock().copy(createdAt = now - 10.days)
        val inputs = AutomationInputs(stock = listOf(old))
        assertEquals(0, evaluate(inputs).effects.count { it.ruleId == AutomationKind.AGING_STOCK.id })
        val eager = allOn.withThreshold(AutomationKind.AGING_STOCK, 7)
        assertEquals(1, evaluate(inputs, settings = eager).effects.count { it.ruleId == AutomationKind.AGING_STOCK.id })
    }

    @Test
    fun `cooldown follows the settings`() {
        val inputs = AutomationInputs(catalogParts = listOf(CatalogPart("p1", "Seal", stockQty = 0)))
        val first = evaluate(inputs)
        assertEquals(1, first.effects.size)
        val oneHour = allOn.withCooldown(1)
        assertEquals(0, evaluate(inputs, settings = oneHour, state = first.state, at = now + 30.minutes).effects.size)
        assertEquals(1, evaluate(inputs, settings = oneHour, state = first.state, at = now + 61.minutes).effects.size)
    }

    @Test
    fun `thresholds are clamped and only exist for tunable rules`() {
        assertThrows(IllegalArgumentException::class.java) {
            allOn.withThreshold(AutomationKind.BUYER_WAITING, 5)
        }
        assertEquals(1, allOn.withThreshold(AutomationKind.LOW_PARTS, 0).threshold(AutomationKind.LOW_PARTS))
        assertEquals(6, allOn.withThreshold(AutomationKind.LOW_PARTS, 6).threshold(AutomationKind.LOW_PARTS))
        assertEquals(1, allOn.withCooldown(0).cooldownHours)
        assertEquals(720, allOn.withCooldown(9999).cooldownHours)
    }
}
