package com.tumbil.core.service

import com.tumbil.core.model.IdGenerator
import com.tumbil.core.model.ListingDraft
import com.tumbil.core.model.Money
import com.tumbil.core.rules.ListingQuality
import com.tumbil.core.rules.ListingQualityRules
import com.tumbil.core.rules.ListingRules
import com.tumbil.core.rules.PhotoQaRules
import com.tumbil.core.support.TimeSource

/**
 * Generates Marketplace listing drafts.
 *
 * The photo QA gate is enforced here: a draft cannot be created until all five
 * required slots have valid photos.
 */
class ListingService(
    private val media: MediaRepository,
    private val jobs: JobRepository,
    private val stock: StockRepository,
    private val ids: IdGenerator,
    private val time: TimeSource,
) {

    /** Returns the drafts of [jobId], newest first. */
    fun forJob(jobId: String): List<ListingDraft> =
        media.listingsForJob(jobId).sortedByDescending { it.createdAt }

    /**
     * Generates and stores a listing draft for [jobId].
     *
     * Throws [com.tumbil.core.rules.PhotoQaException] when the photo gate is
     * incomplete.
     */
    fun generate(jobId: String): ListingDraft {
        val job = jobs.find(jobId) ?: throw IllegalArgumentException("Unknown job $jobId")
        val item = stock.find(job.stockItemId)
            ?: throw IllegalArgumentException("Unknown stock item ${job.stockItemId}")
        val photos = media.photosForJob(jobId)
        PhotoQaRules.requirePassed(photos)
        val content = ListingRules.generate(item, job)
        val draft = ListingDraft(
            id = ids.next(),
            jobId = jobId,
            stockItemId = item.id,
            title = content.title,
            description = content.description,
            price = content.price,
            photoIds = photos.map { it.id },
            createdAt = time.now(),
        )
        media.saveListing(draft)
        return draft
    }

    /**
     * Scores the listing for [jobId] before it goes live.
     *
     * [comparableMedian] is the observed market price when known; without it
     * the price is not judged against the market.
     */
    fun quality(jobId: String, comparableMedian: Money? = null): ListingQuality {
        val job = jobs.find(jobId) ?: throw IllegalArgumentException("Unknown job $jobId")
        val item = stock.find(job.stockItemId)
            ?: throw IllegalArgumentException("Unknown stock item ${job.stockItemId}")
        val qa = PhotoQaRules.evaluate(media.photosForJob(jobId))
        val draft = forJob(jobId).firstOrNull()
        return ListingQualityRules.score(
            photoCount = qa.present.size,
            qaPassed = qa.passed,
            title = draft?.title.orEmpty(),
            description = draft?.description.orEmpty(),
            price = draft?.price ?: item.salePrice,
            comparableMedian = comparableMedian,
        )
    }

    /** Marks a draft as exported (copied to Marketplace). */
    fun markExported(id: String): ListingDraft {
        val draft = media.listings().firstOrNull { it.id == id }
            ?: throw IllegalArgumentException("Unknown listing draft $id")
        val updated = draft.copy(exported = true)
        media.saveListing(updated)
        return updated
    }
}
