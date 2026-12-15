package com.tumbil.core.rules

import com.tumbil.core.model.BasSummary
import com.tumbil.core.model.Invoice
import com.tumbil.core.model.InvoiceStatus
import com.tumbil.core.model.Money
import com.tumbil.core.model.PartNeed

/** The GST component of an inclusive amount. */
data class GstSplit(
    val exGst: Money,
    val gst: Money,
    val incGst: Money,
)

/** Money rules shared by jobs, deals and invoices. */
object MoneyRules {

    /** Default workshop labour rate, AUD per hour. */
    val DEFAULT_LABOR_RATE: Money = Money.of(25)

    /** Converts [minutes] of labour to money at [rate] per hour. */
    fun laborCost(minutes: Int, rate: Money = DEFAULT_LABOR_RATE): Money =
        rate.scaledBy(minutes / 60.0)

    /** Sums the cost of [parts]. */
    fun partsCost(parts: List<PartNeed>): Money = PartRules.cost(parts)

    /** Returns sale price minus purchase, parts and labour costs. */
    fun margin(
        salePrice: Money,
        purchaseCost: Money,
        parts: List<PartNeed> = emptyList(),
        laborMinutes: Int = 0,
        rate: Money = DEFAULT_LABOR_RATE,
    ): Money = salePrice - purchaseCost - partsCost(parts) - laborCost(laborMinutes, rate)

    /** Splits a GST-inclusive amount into ex-GST, GST (10%) and inclusive parts. */
    fun gstSplit(incGst: Money): GstSplit {
        val gst = Money(Math.round(incGst.cents / 11.0))
        return GstSplit(exGst = incGst - gst, gst = gst, incGst = incGst)
    }

    /** Aggregates issued or paid [invoices] into a BAS summary. */
    fun basSummary(invoices: List<Invoice>): BasSummary {
        val counted = invoices.filter {
            it.status == InvoiceStatus.ISSUED || it.status == InvoiceStatus.PAID
        }
        val total = counted.fold(Money.ZERO) { sum, invoice -> sum + invoice.totalIncGst() }
        val split = gstSplit(total)
        return BasSummary(
            invoiceCount = counted.size,
            totalIncGst = total,
            gstOnSales = split.gst,
            salesExGst = split.exGst,
        )
    }
}
