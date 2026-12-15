package com.tumbil.core.model

import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable

/** One billable line on an invoice; the unit price includes GST. */
@Serializable
data class InvoiceLine(
    val description: String,
    val quantity: Int = 1,
    val unitPriceIncGst: Money,
) {
    /** Returns the line total including GST. */
    fun totalIncGst(): Money = unitPriceIncGst * quantity
}

/** A GST invoice for a sold deal. All amounts are AUD. */
@Serializable
data class Invoice(
    val id: String,
    val number: String,
    val dealId: String,
    val stockId: String,
    val buyerName: String,
    val lines: List<InvoiceLine>,
    val status: InvoiceStatus = InvoiceStatus.DRAFT,
    val issuedAt: Instant? = null,
    val abn: String = "",
    val notes: String = "",
) {
    /** Returns the total including GST. */
    fun totalIncGst(): Money = lines.fold(Money.ZERO) { sum, line -> sum + line.totalIncGst() }
}

/** Aggregated GST position for a period (BAS summary). */
@Serializable
data class BasSummary(
    val invoiceCount: Int,
    val totalIncGst: Money,
    val gstOnSales: Money,
    val salesExGst: Money,
)
