package com.tumbil.core.service

import com.tumbil.core.TestWorld
import com.tumbil.core.model.ChecklistStatus
import com.tumbil.core.model.JobStage
import com.tumbil.core.model.Money
import com.tumbil.core.model.PartNeed
import com.tumbil.core.model.PartStatus
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Turning sold jobs into knowledge. */
class LearningServiceTest {

    private val world = TestWorld()

    /** Adds stock, marks a fix and a part, and sells the job. */
    private fun soldJob(): String {
        val item = world.stock.add("Fridge", Money.of(120), salePrice = Money.of(450))
        var job = world.jobRepo.findByStock(item.id)!!
        job = world.jobs.setChecklistStatus(job.id, job.checklist.first().id, ChecklistStatus.FIX)
        job = world.jobs.addPart(job.id, "Door seal", Money.of(20))
        job = world.jobs.setPartStatus(job.id, job.parts.first().id, PartStatus.ORDERED)
        job = world.jobs.setPartStatus(job.id, job.parts.first().id, PartStatus.RECEIVED)
        job = world.jobs.setPartStatus(job.id, job.parts.first().id, PartStatus.FITTED)
        listOf(
            JobStage.DIAGNOSING, JobStage.PARTS_ORDERED, JobStage.REPAIR, JobStage.POLISH,
            JobStage.PHOTO_QA, JobStage.LISTED, JobStage.SOLD,
        ).forEach { stage -> job = world.jobs.advance(job.id, stage) }
        return job.id
    }

    @Test
    fun `a sold job becomes one knowledge document`() {
        val jobId = soldJob()
        val document = world.learning.capture(jobId)!!
        assertEquals("Job: Fridge", document.title)
        assertEquals("job", document.kind)
        assertTrue(document.chunks.any { it.text.contains("Door seal") })
        assertEquals(document.id, world.jobRepo.find(jobId)!!.learningDocId)
        assertNull(world.learning.capture(jobId))
    }

    @Test
    fun `an unsold job teaches nothing`() {
        val item = world.stock.add("Fridge", Money.of(120))
        val job = world.jobRepo.findByStock(item.id)!!
        assertNull(world.learning.capture(job.id))
    }

    @Test
    fun `a job with nothing fixed or fitted teaches nothing`() {
        val item = world.stock.add("Fridge", Money.of(120))
        var job = world.jobRepo.findByStock(item.id)!!
        listOf(
            JobStage.DIAGNOSING, JobStage.PARTS_ORDERED, JobStage.REPAIR, JobStage.POLISH,
            JobStage.PHOTO_QA, JobStage.LISTED, JobStage.SOLD,
        ).forEach { stage -> job = world.jobs.advance(job.id, stage) }
        assertNull(world.learning.capture(job.id))
    }

    @Test
    fun `unknown jobs are rejected`() {
        assertThrows(IllegalArgumentException::class.java) { world.learning.capture("missing") }
    }
}
