package com.tumbil.core.model

import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable

/** A buyer/customer record shared by deals, invoices and the inbox. */
@Serializable
data class Customer(
    val id: String,
    val name: String,
    val phone: String = "",
    val email: String = "",
    val channel: String = "marketplace",
    val tags: List<String> = emptyList(),
    val wants: List<String> = emptyList(),
    val totalSpent: Money = Money.ZERO,
    val lastContactAt: Instant? = null,
    val status: String = "new",
    val npsScore: Int? = null,
    val noShowCount: Int = 0,
) {
    /** Returns a copy with [amount] added to lifetime spend. */
    fun withSpend(amount: Money): Customer = copy(totalSpent = totalSpent + amount)
}
