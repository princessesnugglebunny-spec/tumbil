package com.tumbil.core.agent

import com.tumbil.core.Fixtures
import com.tumbil.core.TestWorld
import com.tumbil.core.model.ApplianceCategory
import com.tumbil.core.model.InvoiceStatus
import com.tumbil.core.model.JobStage
import com.tumbil.core.model.Money
import com.tumbil.core.model.StockStatus
import kotlin.time.Duration.Companion.minutes
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** The standard agent tool set. */
class ToolRegistryTest {

    private val world = TestWorld()

    @Test
    fun `read tools summarise the workspace`() {
        world.stock.add("Fridge", Money.of(120), salePrice = Money.of(450))
        assertTrue(world.tools.execute("stock.list", emptyMap()).contains("Fridge"))
        assertTrue(world.tools.execute("dashboard.kpis", emptyMap()).contains("active jobs"))
        assertTrue(world.tools.execute("job.list", emptyMap()).contains("Fridge"))
    }

    @Test
    fun `price tool updates stock`() {
        val item = world.stock.add("Fridge", Money.of(120))
        val out = world.tools.execute("stock.setPrice", mapOf("id" to item.id, "price" to "500"))
        assertTrue(out.contains("A$500.00"))
        assertEquals(Money.of(500), world.stock.find(item.id)!!.salePrice)
    }

    @Test
    fun `job advance moves exactly one stage`() {
        val item = world.stock.add("Fridge", Money.of(120))
        val job = world.jobRepo.findByStock(item.id)!!
        world.tools.execute("job.advance", mapOf("id" to job.id))
        assertEquals(JobStage.DIAGNOSING, world.jobRepo.find(job.id)!!.stage)
    }

    @Test
    fun `listing generate reports the photo gate instead of crashing`() {
        val item = world.stock.add("Fridge", Money.of(120), salePrice = Money.of(450))
        val job = world.jobRepo.findByStock(item.id)!!
        assertTrue(world.tools.execute("listing.generate", mapOf("jobId" to job.id)).contains("Could not generate"))
    }

    @Test
    fun `today brief names waiting buyers and low parts`() {
        val now = Fixtures.at
        val conversation = world.inbox.open("Sam")
        world.inbox.postInbound(conversation.id, "Is the fridge still available?", now - 45.minutes)
        world.catalog.add("Compressor", cost = Money.of(90), stockQty = 1)
        val brief = world.tools.execute("today.brief", mapOf("now" to now.toString()))
        assertTrue(brief.contains("Buyer waiting"))
        assertTrue(brief.contains("Sam"))
        assertTrue(brief.contains("Compressor"))
    }

    @Test
    fun `today brief ignores a fresh inbound message`() {
        val now = Fixtures.at
        val conversation = world.inbox.open("Alex")
        world.inbox.postInbound(conversation.id, "hello", now - 5.minutes)
        val brief = world.tools.execute("today.brief", mapOf("now" to now.toString()))
        assertFalse(brief.contains("Buyer waiting"))
    }

    @Test
    fun `offer evaluate uses listing age and demand`() {
        val item = world.stock.add("Fridge", Money.of(120), salePrice = Money.of(400))
        assertTrue(
            world.tools.execute("offer.evaluate", mapOf("id" to item.id, "days" to "45"))
                .contains("20%"),
        )
        assertTrue(
            world.tools.execute("offer.evaluate", mapOf("id" to item.id, "days" to "45", "demand" to "6"))
                .contains("10%"),
        )
        assertTrue(world.tools.execute("offer.evaluate", emptyMap()).contains("Unknown stock item"))
    }

    @Test
    fun `invoice tools create a draft and mark it paid`() {
        val item = world.stock.add("Fridge", Money.of(120), salePrice = Money.of(450))
        val deal = world.deals.create("Sam", ApplianceCategory.FRIDGE)
        world.deals.linkStock(deal.id, item.id)
        assertTrue(world.tools.execute("invoice.create", mapOf("dealId" to deal.id)).contains("Draft"))
        val invoice = world.billingRepo.invoices().single()
        world.invoices.issue(invoice.id)
        assertTrue(world.tools.execute("invoice.markPaid", mapOf("id" to invoice.id)).contains("marked paid"))
        assertEquals(InvoiceStatus.PAID, world.billingRepo.findInvoice(invoice.id)!!.status)
    }

    @Test
    fun `job parts tool lists parts and margin`() {
        val item = world.stock.add("Fridge", Money.of(120))
        val job = world.jobRepo.findByStock(item.id)!!
        world.jobs.addPart(job.id, "Compressor", Money.of(80))
        val out = world.tools.execute("job.parts", mapOf("id" to job.id))
        assertTrue(out.contains("Compressor"))
        assertTrue(out.contains("margin"))
    }

    @Test
    fun `stock status tool sets the status`() {
        val item = world.stock.add("Fridge", Money.of(120))
        assertTrue(
            world.tools.execute("stock.status", mapOf("id" to item.id, "status" to "listed"))
                .contains("listed"),
        )
        assertEquals(StockStatus.LISTED, world.stock.find(item.id)!!.status)
    }

    @Test
    fun `deal deposit tool records it`() {
        val deal = world.deals.create("Sam")
        assertTrue(
            world.tools.execute("deal.deposit", mapOf("dealId" to deal.id, "amount" to "50"))
                .contains("A\$50.00"),
        )
        assertEquals(Money.of(50), world.deals.find(deal.id)!!.deposit)
    }

    @Test
    fun `catalog restock adds quantity`() {
        val part = world.catalog.add("Door seal", stockQty = 0)
        world.tools.execute("catalog.restock", mapOf("id" to part.id, "qty" to "3"))
        assertEquals(3, world.catalog.find(part.id)!!.stockQty)
    }

    @Test
    fun `the agent can list its own tools`() {
        val out = world.tools.execute("agent.tools", emptyMap())
        assertTrue(out.contains("today.brief"))
        assertTrue(out.contains("invoice.create - Create a draft invoice for a deal (needs approval)"))
    }

    @Test
    fun `memory tools remember and list facts`() {
        assertTrue(world.tools.execute("memory.facts", emptyMap()).contains("Nothing remembered"))
        world.tools.execute("memory.add", mapOf("key" to "gate code", "value" to "1234"))
        assertTrue(world.tools.execute("memory.facts", emptyMap()).contains("gate code: 1234"))
        assertTrue(
            world.tools.execute(
                "memory.link",
                mapOf("from" to "Sam", "relation" to "bought", "to" to "Westinghouse fridge"),
            ).contains("bought"),
        )
    }

    @Test
    fun `money net subtracts costs and labour`() {
        val item = world.stock.add("Fridge", Money.of(100), salePrice = Money.of(400))
        val job = world.jobRepo.findByStock(item.id)!!
        world.jobs.addPart(job.id, "Compressor", Money.of(80))
        world.jobs.logLabour(job.id, 60)
        // 400 - 100 - 80 - (60m at A$25/h = 25) = 195
        assertTrue(world.tools.execute("money.net", mapOf("id" to item.id)).contains("A\$195.00"))
    }

    @Test
    fun `buyer check scores from deal history`() {
        world.deals.create("Sam")
        assertTrue(world.tools.execute("buyer.check", mapOf("name" to "sam")).contains("50/100"))
    }

    @Test
    fun `warranty list is empty without sales`() {
        assertTrue(world.tools.execute("warranty.list", emptyMap()).contains("No warranties"))
    }

    @Test
    fun `listing ready reports the quality gate`() {
        val item = world.stock.add("Fridge", Money.of(120), salePrice = Money.of(450))
        val job = world.jobRepo.findByStock(item.id)!!
        assertTrue(world.tools.execute("listing.ready", mapOf("jobId" to job.id)).contains("Not ready"))
    }

    @Test
    fun `inbox summarize reads a buyer`() {
        val conversation = world.inbox.open("Sam")
        world.inbox.postInbound(conversation.id, "Hi, is the fridge still available? I can offer 300")
        val out = world.tools.execute("inbox.summarize", mapOf("id" to conversation.id))
        assertTrue(out.contains("Sam"))
        assertTrue(out.contains("offer A\$300.00"))
    }

    @Test
    fun `unknown tool is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            world.tools.execute("nope", emptyMap())
        }
    }

    @Test
    fun `stock add creates stock and a job`() {
        val out = world.tools.execute(
            "stock.add",
            mapOf("name" to "Westinghouse fridge", "cost" to "120", "price" to "450", "category" to "fridge"),
        )
        assertTrue(out.contains("Added Westinghouse fridge"))
        assertEquals(1, world.stock.all().size)
        assertEquals(1, world.jobRepo.all().size)
        assertTrue(world.tools.execute("stock.add", emptyMap()).contains("name is required"))
    }
}
