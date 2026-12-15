package com.tumbil.core.service

import com.tumbil.core.TestWorld
import com.tumbil.core.model.ApplianceCategory
import com.tumbil.core.model.Money
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Research lines from safety rules and the knowledge base. */
class ResearchServiceTest {

    private val world = TestWorld()

    @Test
    fun `research adds safety lines once`() {
        val item = world.stock.add("Westinghouse fridge", Money.of(120), category = ApplianceCategory.FRIDGE)
        val job = world.jobRepo.findByStock(item.id)!!
        val first = world.research.research(job.id)
        assertEquals(3, first.added.size)
        assertTrue(first.added.all { it.startsWith("[research] ") })
        val second = world.research.research(job.id)
        assertTrue(second.added.isEmpty())
    }

    @Test
    fun `gas ovens get a gas note`() {
        val item = world.stock.add("Gas oven", Money.of(100), category = ApplianceCategory.OVEN)
        val job = world.jobRepo.findByStock(item.id)!!
        val result = world.research.research(job.id)
        assertTrue(result.added.any { it.contains("gas fitter", ignoreCase = true) })
    }

    @Test
    fun `matching knowledge adds a sourced line`() {
        world.knowledge.addDocument(
            "Fridge manual",
            "Compressor start relay and thermostat diagnostics for fridge models.",
        )
        val item = world.stock.add("Fridge", Money.of(120), category = ApplianceCategory.FRIDGE)
        val job = world.jobRepo.findByStock(item.id)!!
        val result = world.research.research(job.id)
        assertTrue(result.sources.contains("Fridge manual"))
        assertTrue(result.added.any { it.startsWith("[research] Fridge manual:") })
    }

    @Test
    fun `unknown job is rejected`() {
        assertThrows(IllegalArgumentException::class.java) { world.research.research("missing") }
    }
}
