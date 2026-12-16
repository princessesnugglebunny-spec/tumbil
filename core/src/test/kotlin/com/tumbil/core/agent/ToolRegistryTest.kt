package com.tumbil.core.agent

import com.tumbil.core.TestWorld
import com.tumbil.core.model.JobStage
import com.tumbil.core.model.Money
import org.junit.jupiter.api.Assertions.assertEquals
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
        assertTrue(world.tools.execute("gamify.state", emptyMap()).startsWith("Level"))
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
