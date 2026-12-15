package com.tumbil.core.rules

import com.tumbil.core.model.PhotoAsset
import com.tumbil.core.model.PhotoSlot

/** Result of the listing photo gate. */
data class QaResult(
    val passed: Boolean,
    val missing: List<PhotoSlot>,
    val present: List<PhotoSlot>,
    val invalidPhotoIds: List<String>,
)

/** Raised when a listing is attempted without a complete photo set. */
class PhotoQaException(
    val missing: List<PhotoSlot>,
) : IllegalStateException(
    "Photo QA incomplete: missing ${missing.joinToString(", ") { it.label }}",
)

/** Five-slot photo QA gate for listings. */
object PhotoQaRules {

    /** Slots every listing must have: front, label, interior, controls, damage. */
    val requiredSlots: List<PhotoSlot> = PhotoSlot.entries

    /**
     * Evaluates [photos] against the gate.
     *
     * A photo counts only when it is validated and has a stored path.
     */
    fun evaluate(photos: List<PhotoAsset>): QaResult {
        val invalid = photos.filter { !it.validated || it.path.isBlank() }.map { it.id }
        val present = photos
            .filter { it.validated && it.path.isNotBlank() }
            .map { it.slot }
            .distinct()
            .sorted()
        val missing = requiredSlots.filter { it !in present }
        return QaResult(
            passed = missing.isEmpty(),
            missing = missing,
            present = present,
            invalidPhotoIds = invalid,
        )
    }

    /** Throws [PhotoQaException] when [photos] do not satisfy the gate. */
    fun requirePassed(photos: List<PhotoAsset>) {
        val result = evaluate(photos)
        if (!result.passed) throw PhotoQaException(result.missing)
    }
}
