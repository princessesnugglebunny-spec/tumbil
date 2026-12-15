package com.tumbil.core.service

import com.tumbil.core.model.IdGenerator
import com.tumbil.core.model.PhotoAsset
import com.tumbil.core.model.PhotoSlot
import com.tumbil.core.rules.ImageQuality
import com.tumbil.core.rules.QaResult
import com.tumbil.core.rules.PhotoQaRules
import com.tumbil.core.rules.QualityVerdict
import com.tumbil.core.support.TimeSource

/**
 * Stores QA photos and exposes the five-slot gate.
 *
 * File I/O stays in the Android layer; this service owns the metadata and the
 * pass/fail decision.
 */
class PhotoService(
    private val media: MediaRepository,
    private val ids: IdGenerator,
    private val time: TimeSource,
) {

    /** Returns the photos of [jobId]. */
    fun forJob(jobId: String): List<PhotoAsset> = media.photosForJob(jobId)

    /**
     * Attaches a photo to a slot, replacing any existing photo in that slot.
     *
     * A photo is validated unless the pixel analysis says it is blurry.
     */
    fun attach(
        jobId: String,
        slot: PhotoSlot,
        filename: String,
        path: String,
        quality: ImageQuality? = null,
        width: Int? = null,
        height: Int? = null,
    ): PhotoAsset {
        require(path.isNotBlank()) { "Photo path is required" }
        media.photosForJob(jobId)
            .filter { it.slot == slot }
            .forEach { media.deletePhoto(it.id) }
        val photo = PhotoAsset(
            id = ids.next(),
            jobId = jobId,
            slot = slot,
            filename = filename,
            path = path,
            validated = quality?.verdict != QualityVerdict.BLURRY,
            width = width,
            height = height,
            capturedAt = time.now(),
        )
        media.savePhoto(photo)
        return photo
    }

    /** Removes a photo record. */
    fun delete(id: String) {
        media.deletePhoto(id)
    }

    /** Evaluates the gate for [jobId]. */
    fun qa(jobId: String): QaResult = PhotoQaRules.evaluate(media.photosForJob(jobId))
}
