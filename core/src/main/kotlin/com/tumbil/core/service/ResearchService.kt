package com.tumbil.core.service

import com.tumbil.core.model.ApplianceCategory

/** What a research pass found and added. */
data class ResearchResult(
    val jobId: String,
    val added: List<String>,
    val sources: List<String>,
)

/**
 * Builds research checklist lines for a job from safety rules and the local
 * knowledge base.
 *
 * This is the offline half of the original research flow: it never calls a
 * model, so it is safe to run automatically.
 */
class ResearchService(
    private val jobs: JobRepository,
    private val stock: StockRepository,
    private val knowledge: KnowledgeRepository,
    private val jobService: JobService,
) {

    /** Adds research lines to [jobId] and reports exactly what was new. */
    fun research(jobId: String): ResearchResult {
        val job = jobs.find(jobId) ?: throw IllegalArgumentException("Unknown job $jobId")
        val item = stock.find(job.stockItemId)
            ?: throw IllegalArgumentException("Unknown stock item ${job.stockItemId}")
        val terms = (item.category.label + " " + item.name)
            .lowercase()
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length > 3 }
            .toSet()
        val hits = knowledge.documents()
            .flatMap { document -> document.chunks.map { chunk -> document to chunk } }
            .filter { (_, chunk) ->
                chunk.text.lowercase().split(Regex("[^a-z0-9]+")).any { it in terms }
            }
            .take(3)
        val labels = (
            safetyNotes(item.category) +
                hits.map { (document, chunk) -> "${document.title}: ${chunk.text.take(90)}" }
            ).distinct()
        val before = job.checklist.map { it.label }.toSet()
        val after = jobService.addResearchItems(jobId, labels)
        val added = after.checklist.map { it.label }.filter { it !in before }
        return ResearchResult(jobId, added, hits.map { it.first.title }.distinct())
    }

    /** Safety lines that always apply (or category-specific ones). */
    fun safetyNotes(category: ApplianceCategory): List<String> = buildList {
        when (category) {
            ApplianceCategory.OVEN -> add("Gas oven: licensed gas fitter required")
            else -> add("Test electrical safety and tag before listing")
        }
        add("Check the ACCC product recall list for this model")
        add("Photograph the rating label before repairs")
    }
}
