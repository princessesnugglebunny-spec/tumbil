package com.tumbil.core.service

import com.tumbil.core.model.ChecklistEntry
import com.tumbil.core.model.ChecklistStatus
import com.tumbil.core.model.IdGenerator
import com.tumbil.core.model.Job
import com.tumbil.core.model.JobStage
import com.tumbil.core.model.Money
import com.tumbil.core.model.PartNeed
import com.tumbil.core.model.PartStatus
import com.tumbil.core.model.StockStatus
import com.tumbil.core.model.XpEventType
import com.tumbil.core.rules.MoneyRules
import com.tumbil.core.rules.PartRules
import com.tumbil.core.rules.StageRules
import com.tumbil.core.support.ActivitySink
import com.tumbil.core.support.NoopActivitySink
import com.tumbil.core.support.TimeSource

/** Drives refurbishment jobs: stages, checklists, parts, labour and margin. */
class JobService(
    private val jobs: JobRepository,
    private val stock: StockRepository,
    private val catalog: CatalogRepository,
    private val ids: IdGenerator,
    private val time: TimeSource,
    private val activity: ActivitySink = NoopActivitySink,
) {

    /** Returns every job. */
    fun all(): List<Job> = jobs.all()

    /** Returns the job with [id], or null. */
    fun find(id: String): Job? = jobs.find(id)

    /**
     * Moves a job to [target].
     *
     * Only the immediate next stage is accepted; reaching [JobStage.SOLD] also
     * marks the linked stock item sold.
     */
    fun advance(jobId: String, target: JobStage): Job {
        val job = requireJob(jobId)
        StageRules.validateAdvance(job.stage, target)
        val updated = job.advancedTo(target, time.now())
        jobs.save(updated)
        if (target == JobStage.SOLD) {
            stock.find(job.stockItemId)?.let { stock.save(it.copy(status = StockStatus.SOLD)) }
        }
        activity.record(XpEventType.JOB_STAGE, "${job.stage.label} to ${target.label}")
        return updated
    }

    /** Sets one checklist entry's status and returns the updated job. */
    fun setChecklistStatus(jobId: String, entryId: String, status: ChecklistStatus): Job {
        val job = requireJob(jobId)
        val entry = job.checklist.firstOrNull { it.id == entryId }
            ?: throw IllegalArgumentException("Unknown checklist entry $entryId")
        val updated = job.withChecklistEntry(entry.copy(status = status)).copy(updatedAt = time.now())
        jobs.save(updated)
        if (status == ChecklistStatus.PASS && entry.status != ChecklistStatus.PASS) {
            activity.record(XpEventType.CHECKLIST_ITEM, entry.label)
        }
        return updated
    }

    /** Appends `[research]` checklist lines that are not already present. */
    fun addResearchItems(jobId: String, labels: List<String>): Job {
        val job = requireJob(jobId)
        val existing = job.checklist.map { it.label }.toMutableSet()
        val additions = labels
            .filter { it.isNotBlank() }
            .map { "[research] ${it.trim()}" }
            .filter { existing.add(it) }
            .map { ChecklistEntry(ids.next(), it) }
        if (additions.isEmpty()) return job
        val updated = job.copy(checklist = job.checklist + additions, updatedAt = time.now())
        jobs.save(updated)
        return updated
    }

    /** Adds a manually sourced part need to a job. */
    fun addPart(jobId: String, name: String, estimatedCost: Money): Job {
        require(name.isNotBlank()) { "Part name is required" }
        val job = requireJob(jobId)
        val part = PartNeed(id = ids.next(), name = name.trim(), estimatedCost = estimatedCost)
        val updated = job.copy(parts = job.parts + part, updatedAt = time.now())
        jobs.save(updated)
        return updated
    }

    /**
     * Adds a part from the catalogue and decrements catalogue stock.
     *
     * Throws when the catalogue part is unknown or has too little stock.
     */
    fun addPartFromCatalog(jobId: String, catalogPartId: String, quantity: Int = 1): Job {
        require(quantity > 0) { "Quantity must be positive" }
        val catalogPart = catalog.findPart(catalogPartId)
            ?: throw IllegalArgumentException("Unknown catalogue part $catalogPartId")
        require(catalogPart.stockQty >= quantity) { "Not enough stock for ${catalogPart.name}" }
        catalog.savePart(catalogPart.copy(stockQty = catalogPart.stockQty - quantity))
        val job = requireJob(jobId)
        val need = PartNeed(
            id = ids.next(),
            name = catalogPart.name,
            estimatedCost = catalogPart.cost * quantity,
            catalogPartId = catalogPart.id,
        )
        val updated = job.copy(parts = job.parts + need, updatedAt = time.now())
        jobs.save(updated)
        return updated
    }

    /** Advances one part through procurement order. */
    fun setPartStatus(jobId: String, partId: String, target: PartStatus): Job {
        val job = requireJob(jobId)
        val part = job.parts.firstOrNull { it.id == partId }
            ?: throw IllegalArgumentException("Unknown part $partId")
        PartRules.validateAdvance(part.status, target)
        val updated = job.withPart(part.copy(status = target)).copy(updatedAt = time.now())
        jobs.save(updated)
        return updated
    }

    /** Adds [minutes] of labour to a job. */
    fun logLabour(jobId: String, minutes: Int): Job {
        require(minutes >= 0) { "Labour minutes cannot be negative" }
        val job = requireJob(jobId)
        val updated = job.copy(laborMinutes = job.laborMinutes + minutes, updatedAt = time.now())
        jobs.save(updated)
        return updated
    }

    /**
     * Updates the advisory compliance flags.
     *
     * Compliance never blocks a listing; it is recorded advice only.
     */
    fun setCompliance(
        jobId: String,
        electricalTested: Boolean? = null,
        gasLicensed: Boolean? = null,
        recallChecked: Boolean? = null,
    ): Job {
        val job = requireJob(jobId)
        val updated = job.copy(
            electricalTested = electricalTested ?: job.electricalTested,
            gasLicensed = gasLicensed ?: job.gasLicensed,
            recallChecked = recallChecked ?: job.recallChecked,
            updatedAt = time.now(),
        )
        jobs.save(updated)
        return updated
    }

    /** Returns sale price minus purchase, parts and labour for a job. */
    fun margin(jobId: String): Money {
        val job = requireJob(jobId)
        val item = stock.find(job.stockItemId)
            ?: throw IllegalArgumentException("Unknown stock item ${job.stockItemId}")
        val sale = item.salePrice ?: Money.ZERO
        return MoneyRules.margin(sale, item.purchaseCost, job.parts, job.laborMinutes)
    }

    /** Returns the job with [id] or throws [IllegalArgumentException]. */
    private fun requireJob(id: String): Job =
        jobs.find(id) ?: throw IllegalArgumentException("Unknown job $id")
}
