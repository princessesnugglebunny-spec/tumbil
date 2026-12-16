package com.tumbil.core.service

import com.tumbil.core.model.IdGenerator
import com.tumbil.core.model.KnowledgeDocument
import com.tumbil.core.support.TimeSource

/**
 * Turns finished jobs into knowledge.
 *
 * A sold job that had repairs or parts fitted becomes one knowledge document
 * (category, symptoms fixed, parts, labour) so future research can find it.
 * Each job is captured once.
 */
class LearningService(
    private val jobs: JobRepository,
    private val stock: StockRepository,
    private val knowledge: KnowledgeService,
    private val time: TimeSource,
) {

    /**
     * Captures [jobId] if it is sold and not captured yet.
     *
     * Returns the new document, or null when there is nothing to learn or it
     * was already captured.
     */
    fun capture(jobId: String): KnowledgeDocument? {
        val job = jobs.find(jobId) ?: throw IllegalArgumentException("Unknown job $jobId")
        if (job.learningDocId != null) return null
        if (job.stage != com.tumbil.core.model.JobStage.SOLD) return null
        val item = stock.find(job.stockItemId) ?: return null
        val fixed = job.fixes()
        val fitted = job.fittedParts()
        if (fixed.isEmpty() && fitted.isEmpty()) return null
        val text = buildString {
            appendLine("${item.category.label} \u00b7 ${item.name}")
            if (fixed.isNotEmpty()) appendLine("Fixed: ${fixed.joinToString(", ")}")
            if (fitted.isNotEmpty()) appendLine("Parts: ${fitted.joinToString(", ")}")
            if (job.laborMinutes > 0) appendLine("Labour: ${job.laborMinutes} min")
        }
        val document = knowledge.addDocument(
            title = "Job: ${item.name}",
            text = text,
            kind = "job",
            category = item.category,
        )
        jobs.save(job.copy(learningDocId = document.id))
        return document
    }
}
