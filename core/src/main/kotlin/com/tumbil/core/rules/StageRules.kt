package com.tumbil.core.rules

import com.tumbil.core.model.JobStage

/**
 * Ordering rules for the refurbishment pipeline.
 *
 * The order is a behavioural invariant: a job may only move to the very next
 * stage, never jump ahead or backwards.
 */
object StageRules {

    /** All stages in pipeline order. */
    val order: List<JobStage> = JobStage.entries

    /** Returns the stage after [stage], or null at the end of the pipeline. */
    fun next(stage: JobStage): JobStage? = order.getOrNull(order.indexOf(stage) + 1)

    /**
     * Throws [IllegalArgumentException] unless [target] is exactly the next stage
     * after [current].
     */
    fun validateAdvance(current: JobStage, target: JobStage) {
        val expected = next(current)
            ?: throw IllegalArgumentException("Job is already at final stage ${current.label}")
        if (target != expected) {
            throw IllegalArgumentException(
                "Cannot jump from ${current.label} to ${target.label}; next is ${expected.label}",
            )
        }
    }

    /** Returns completion in the range 0.0..1.0 for [stage]. */
    fun progress(stage: JobStage): Double =
        (order.indexOf(stage) + 1).toDouble() / order.size
}
