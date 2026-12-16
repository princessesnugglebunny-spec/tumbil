package com.tumbil.core.service

import com.tumbil.core.TestWorld
import com.tumbil.core.model.ApplianceCategory
import com.tumbil.core.model.ChecklistStatus
import com.tumbil.core.model.JobStage
import com.tumbil.core.model.Money
import com.tumbil.core.model.StockStatus
import com.tumbil.core.model.XpEventType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Stock intake, job pipeline, parts, labour and margin. */
class StockJobFlowTest {

    private val world = TestWorld()

    @Test
    fun `adding stock creates a job with the category checklist`() {
        val item = world.stock.add("Fridge", Money.of(120), category = ApplianceCategory.FRIDGE)
        val job = world.jobRepo.findByStock(item.id)
        assertEquals(5, job!!.checklist.size)
        assertEquals(JobStage.RECEIVED, job.stage)
        assertTrue(world.activity.events.any { it.first == XpEventType.STOCK_ADDED })
    }

    @Test
    fun `stage advance is guarded and sold marks the stock sold`() {
        val item = world.stock.add("Fridge", Money.of(120))
        var job = world.jobRepo.findByStock(item.id)!!
        assertThrows(IllegalArgumentException::class.java) {
            world.jobs.advance(job.id, JobStage.REPAIR)
        }
        listOf(
            JobStage.DIAGNOSING, JobStage.PARTS_ORDERED, JobStage.REPAIR, JobStage.POLISH,
            JobStage.PHOTO_QA, JobStage.LISTED, JobStage.SOLD,
        ).forEach { stage -> job = world.jobs.advance(job.id, stage) }
        assertEquals(JobStage.SOLD, job.stage)
        assertEquals(StockStatus.SOLD, world.stock.find(item.id)!!.status)
    }

    @Test
    fun `checklist pass is recorded once`() {
        val item = world.stock.add("Washer", Money.of(100), category = ApplianceCategory.WASHER)
        val job = world.jobRepo.findByStock(item.id)!!
        val entry = job.checklist.first()
        world.jobs.setChecklistStatus(job.id, entry.id, ChecklistStatus.PASS)
        world.jobs.setChecklistStatus(job.id, entry.id, ChecklistStatus.PASS)
        assertEquals(1, world.activity.events.count { it.first == XpEventType.CHECKLIST_ITEM })
    }

    @Test
    fun `research items are prefixed and deduplicated`() {
        val item = world.stock.add("Oven", Money.of(100), category = ApplianceCategory.OVEN)
        val job = world.jobRepo.findByStock(item.id)!!
        val once = world.jobs.addResearchItems(job.id, listOf("Check element", "Check element"))
        val twice = world.jobs.addResearchItems(once.id, listOf("Check element", "Check thermostat"))
        assertEquals(7, twice.checklist.size)
        assertEquals(1, twice.checklist.count { it.label == "[research] Check element" })
    }

    @Test
    fun `catalogue part decrements stock and lands on the job`() {
        val part = world.catalog.add("Door seal", stockQty = 2, cost = Money.of(30))
        val item = world.stock.add("Fridge", Money.of(120))
        val job = world.jobRepo.findByStock(item.id)!!
        val updated = world.jobs.addPartFromCatalog(job.id, part.id)
        assertEquals(1, updated.parts.size)
        assertEquals(1, world.catalog.find(part.id)!!.stockQty)
        assertThrows(IllegalArgumentException::class.java) {
            world.jobs.addPartFromCatalog(job.id, part.id, 5)
        }
    }

    @Test
    fun `labour and margin`() {
        val item = world.stock.add("Fridge", Money.of(120), salePrice = Money.of(450))
        val job = world.jobRepo.findByStock(item.id)!!
        world.jobs.logLabour(job.id, 60)
        assertEquals(Money.of(305), world.jobs.margin(job.id))
    }

    @Test
    fun `unknown stock update is rejected`() {
        val item = world.stock.add("Fridge", Money.of(120))
        assertThrows(IllegalArgumentException::class.java) {
            world.stock.update(item.copy(id = "missing", name = "Ghost"))
        }
    }

    @Test
    fun `deleting stock removes its job`() {
        val item = world.stock.add("Fridge", Money.of(120))
        assertEquals(1, world.jobRepo.all().size)
        world.stock.delete(item.id)
        assertNull(world.stock.find(item.id))
        assertTrue(world.jobRepo.all().isEmpty())
    }
}
