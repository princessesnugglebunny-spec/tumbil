package com.tumbil.core.rules

import com.tumbil.core.model.Customer
import com.tumbil.core.model.Segment

/**
 * Builds the standard customer segments.
 *
 * Segments are derived, never stored: they follow the customer records
 * (wants, channel, spend, NPS) so they cannot go stale.
 */
object SegmentRules {

    /** Returns every non-empty segment, starting with all customers. */
    fun build(customers: List<Customer>): List<Segment> {
        if (customers.isEmpty()) return emptyList()
        val segments = mutableListOf(Segment("all", "All customers", customers.map { it.id }))

        customers.flatMap { it.wants }
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()
            .forEach { want ->
                val ids = customers.filter { customer -> customer.wants.any { it.equals(want, true) } }.map { it.id }
                if (ids.isNotEmpty()) segments += Segment("want-$want", "Wants $want", ids)
            }

        customers.map { it.channel }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
            .forEach { channel ->
                segments += Segment(
                    "channel-$channel",
                    "Via $channel",
                    customers.filter { it.channel == channel }.map { it.id },
                )
            }

        val top = customers
            .filter { it.totalSpent.cents > 0 }
            .sortedByDescending { it.totalSpent }
            .take(5)
            .map { it.id }
        if (top.isNotEmpty()) segments += Segment("top-spenders", "Top spenders", top)

        val promoters = customers.filter { (it.npsScore ?: -1) >= 9 }.map { it.id }
        if (promoters.isNotEmpty()) segments += Segment("promoters", "Promoters (NPS 9+)", promoters)

        return segments
    }
}
