package com.tumbil.core.rules

import com.tumbil.core.model.Money
import com.tumbil.core.model.PartNeed
import com.tumbil.core.model.PartStatus

/** Ordering and cost rules for job parts. */
object PartRules {

    /** All part statuses in procurement order. */
    val order: List<PartStatus> = PartStatus.entries

    /** Returns the status after [status], or null at the end. */
    fun next(status: PartStatus): PartStatus? = order.getOrNull(order.indexOf(status) + 1)

    /** Throws [IllegalArgumentException] unless [target] follows [current]. */
    fun validateAdvance(current: PartStatus, target: PartStatus) {
        val expected = next(current)
            ?: throw IllegalArgumentException("Part is already at final status ${current.label}")
        if (target != expected) {
            throw IllegalArgumentException(
                "Cannot jump from ${current.label} to ${target.label}; next is ${expected.label}",
            )
        }
    }

    /** Sums actual costs where known and estimates otherwise. */
    fun cost(parts: List<PartNeed>): Money =
        parts.fold(Money.ZERO) { sum, part -> sum + (part.actualCost ?: part.estimatedCost) }
}
