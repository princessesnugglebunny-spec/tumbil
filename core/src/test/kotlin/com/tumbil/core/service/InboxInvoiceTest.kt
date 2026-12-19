package com.tumbil.core.service

import com.tumbil.core.TestWorld
import com.tumbil.core.model.DeliveryMethod
import com.tumbil.core.model.InvoiceLine
import com.tumbil.core.model.InvoiceStatus
import com.tumbil.core.model.Money
import com.tumbil.core.rules.MoneyRules
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Inbox SLA/lead behaviour and GST invoicing. */
class InboxInvoiceTest {

    private val world = TestWorld()

    private fun soldDealId(): String {
        val item = world.stock.add("Fridge", Money.of(120), salePrice = Money.of(450))
        val deal = world.deals.create("Sam")
        world.deals.linkStock(deal.id, item.id)
        world.deals.scheduleDelivery(deal.id, DeliveryMethod.DELIVERY, cost = Money.of(10))
        world.deals.sell(deal.id, Money.of(450))
        return deal.id
    }

    @Test
    fun `inbound message raises a staff-reply SLA breach`() {
        val conversation = world.inbox.open("Sam")
        world.inbox.postInbound(conversation.id, "Is it still available?")
        world.clock.advance(20 * 60_000)
        val status = world.inbox.slaStatus(conversation.id)
        assertTrue(status.needsStaffReply)
        assertEquals(false, status.needsCustomerNudge)
        assertEquals(1, world.inbox.followUpQueue().size)
    }

    @Test
    fun `reply clears unread and starts the customer nudge clock`() {
        val conversation = world.inbox.open("Sam")
        world.inbox.postInbound(conversation.id, "Hello")
        val reply = world.inbox.reply(conversation.id, "Hi, yes it is")
        assertEquals(0, world.inboxRepo.findConversation(conversation.id)!!.unread)
        world.clock.advance(31 * 60_000)
        val status = world.inbox.slaStatus(conversation.id)
        assertTrue(status.needsCustomerNudge)
        assertEquals(false, status.needsStaffReply)
        assertEquals(com.tumbil.core.model.MessageDirection.OUTBOUND, reply.direction)
    }

    @Test
    fun `paused conversations do not raise SLA items`() {
        val conversation = world.inbox.open("Sam")
        world.inbox.postInbound(conversation.id, "Hello")
        world.inbox.pause(conversation.id, paused = true)
        world.clock.advance(20 * 60_000)
        assertEquals(false, world.inbox.slaStatus(conversation.id).needsStaffReply)
        assertTrue(world.inbox.followUpQueue().isEmpty())
    }

    @Test
    fun `templates and lead capture are idempotent`() {
        val conversation = world.inbox.open("Sam")
        world.inbox.addTemplate("Greeting", "Hi there")
        assertEquals(1, world.inbox.templates().size)
        val first = world.inbox.captureLead(conversation.id)
        val second = world.inbox.captureLead(conversation.id)
        assertEquals(first.id, second.id)
        assertEquals(1, world.customerRepo.all().size)
        assertEquals(true, world.inboxRepo.findConversation(conversation.id)!!.leadCaptured)
    }

    @Test
    fun `invoice splits GST and BAS aggregates issued invoices`() {
        val dealId = soldDealId()
        val invoice = world.invoices.createForDeal(dealId, abn = "123")
        assertEquals("INV-0001", invoice.number)
        assertEquals(Money.of(460), invoice.totalIncGst())
        val issued = world.invoices.issue(invoice.id)
        assertEquals(InvoiceStatus.ISSUED, issued.status)
        val split = MoneyRules.gstSplit(Money.of(460))
        val bas = world.invoices.basSummary()
        assertEquals(1, bas.invoiceCount)
        assertEquals(Money.of(460), bas.totalIncGst)
        assertEquals(split.gst, bas.gstOnSales)
        world.invoices.markPaid(invoice.id)
        assertEquals(InvoiceStatus.PAID, world.invoices.find(invoice.id)!!.status)
    }

    @Test
    fun `draft invoices stay out of BAS and numbers increment`() {
        val first = world.invoices.createForDeal(soldDealId())
        val second = world.invoices.createForDeal(soldDealId())
        assertEquals("INV-0001", first.number)
        assertEquals("INV-0002", second.number)
        assertEquals(0, world.invoices.basSummary().invoiceCount)
    }

    @Test
    fun `deleting a conversation removes its messages`() {
        val conversation = world.inbox.open("Sam")
        world.inbox.postInbound(conversation.id, "Hello")
        world.inboxRepo.deleteConversation(conversation.id)
        assertTrue(world.inboxRepo.conversations().isEmpty())
        assertTrue(world.inboxRepo.messages(conversation.id).isEmpty())
    }

    @Test
    fun `draft invoices can be deleted but issued ones cannot`() {
        val draft = world.invoices.createForDeal(soldDealId())
        world.invoices.deleteDraft(draft.id)
        assertEquals(null, world.invoices.find(draft.id))

        val issued = world.invoices.createForDeal(soldDealId())
        world.invoices.issue(issued.id)
        assertThrows(IllegalArgumentException::class.java) { world.invoices.deleteDraft(issued.id) }
    }

    @Test
    fun `draft invoice lines can be edited`() {
        val invoice = world.invoices.createForDeal(soldDealId())
        val edited = world.invoices.replaceLines(
            invoice.id,
            listOf(InvoiceLine("Fridge", 1, Money.of(500)), InvoiceLine("Delivery", 1, Money.of(20))),
        )
        assertEquals(Money.of(520), edited.totalIncGst())
        assertEquals(Money.of(520), world.invoices.find(invoice.id)!!.totalIncGst())
        world.invoices.issue(invoice.id)
        assertThrows(IllegalArgumentException::class.java) {
            world.invoices.replaceLines(invoice.id, listOf(InvoiceLine("x", 1, Money.of(1))))
        }
        assertThrows(IllegalArgumentException::class.java) {
            world.invoices.replaceLines(invoice.id, emptyList())
        }
    }
}
