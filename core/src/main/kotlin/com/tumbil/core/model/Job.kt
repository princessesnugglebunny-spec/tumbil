package com.tumbil.core.model

import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable

/** One checklist line on a refurbishment job. */
@Serializable
data class ChecklistEntry(
    val id: String,
    val label: String,
    val status: ChecklistStatus = ChecklistStatus.PENDING,
    val notes: String = "",
)

/** A part required for a job, optionally sourced from the catalogue. */
@Serializable
data class PartNeed(
    val id: String,
    val name: String,
    val estimatedCost: Money,
    val status: PartStatus = PartStatus.NEEDED,
    val actualCost: Money? = null,
    val catalogPartId: String? = null,
)

/** A repair/refurbishment job tracking exactly one stock item. */
@Serializable
data class Job(
    val id: String,
    val stockItemId: String,
    val stage: JobStage = JobStage.RECEIVED,
    val checklist: List<ChecklistEntry> = emptyList(),
    val parts: List<PartNeed> = emptyList(),
    val laborMinutes: Int = 0,
    val electricalTested: Boolean = false,
    val gasLicensed: Boolean = false,
    val recallChecked: Boolean = false,
    val learningDocId: String? = null,
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    /** Returns the number of checklist lines with [ChecklistStatus.PASS]. */
    fun passedChecks(): Int = checklist.count { it.status == ChecklistStatus.PASS }

    /** Returns the labels of checklist lines marked for repair. */
    fun fixes(): List<String> = checklist.filter { it.status == ChecklistStatus.FIX }.map { it.label }

    /** Returns the names of parts already fitted. */
    fun fittedParts(): List<String> = parts.filter { it.status == PartStatus.FITTED }.map { it.name }

    /** Returns a copy with [entry] replaced by id. */
    fun withChecklistEntry(entry: ChecklistEntry): Job =
        copy(checklist = checklist.map { if (it.id == entry.id) entry else it })

    /** Returns a copy with [part] replaced by id. */
    fun withPart(part: PartNeed): Job =
        copy(parts = parts.map { if (it.id == part.id) part else it })

    /** Returns a copy with the stage, labour and compliance flags replaced. */
    fun advancedTo(
        next: JobStage,
        at: Instant,
        labor: Int = laborMinutes,
    ): Job = copy(
        stage = next,
        laborMinutes = labor,
        updatedAt = at,
    )
}
