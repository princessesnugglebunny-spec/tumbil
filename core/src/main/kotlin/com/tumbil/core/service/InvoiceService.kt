package com.tumbil.core.service

import com.tumbil.core.model.BasSummary
import com.tumbil.core.model.IdGenerator
import com.tumbil.core.model.Invoice
import com.tumbil.core.model.InvoiceLine
import com.tumbil.core.model.InvoiceStatus
import com.tumbil.core.model.Money
import com.tumbil.core.rules.MoneyRules
import com.tumbil.core.support.TimeSource
import java.util.Locale
import kotlinx.datetime.Instant

/** Creates and issues GST invoices for sold deals. */
class InvoiceService(
    private val billing: BillingRepository,
    private val sales: SalesRepository,
    private val stock: StockRepository,
    private val ids: IdGenerator,
    private val time: TimeSource,
) {

    /** Returns every invoice. */
    fun all(): List<Invoice> = billing.invoices()

    /** Returns the invoice with [id], or null. */
    fun find(id: String): Invoice? = billing.findInvoice(id)

    /**
     * Drafts an invoice for [dealId] from its sale amount and delivery costs.
     *
     * Throws when the deal has no linked stock or no agreed price.
     */
    fun createForDeal(dealId: String, abn: String = "", notes: String = ""): Invoice {
        val deal = sales.findDeal(dealId) ?: throw IllegalArgumentException("Unknown deal $dealId")
        val stockId = deal.stockItemId ?: throw IllegalStateException("Link stock before invoicing")
        val item = stock.find(stockId) ?: throw IllegalArgumentException("Unknown stock item $stockId")
        val price = deal.saleAmount ?: item.salePrice
            ?: throw IllegalStateException("No sale price on the deal or stock")
        val lines = mutableListOf(InvoiceLine("${item.name} (${item.category.label})", 1, price))
        val deliveryCost = sales.deliveries(dealId).fold(Money.ZERO) { sum, entry -> sum + entry.cost }
        if (deliveryCost.cents > 0) lines += InvoiceLine("Delivery", 1, deliveryCost)
        val invoice = Invoice(
            id = ids.next(),
            number = nextNumber(),
            dealId = dealId,
            stockId = stockId,
            buyerName = deal.buyerName,
            lines = lines,
            abn = abn,
            notes = notes,
        )
        billing.saveInvoice(invoice)
        return invoice
    }

    /** Issues a draft invoice with [abn] and the current instant. */
    fun issue(invoiceId: String, abn: String = ""): Invoice {
        val invoice = requireInvoice(invoiceId)
        require(invoice.status == InvoiceStatus.DRAFT) { "Only drafts can be issued" }
        val updated = invoice.copy(
            status = InvoiceStatus.ISSUED,
            issuedAt = time.now(),
            abn = abn.ifBlank { invoice.abn },
        )
        billing.saveInvoice(updated)
        return updated
    }

    /** Marks an issued invoice paid. */
    fun markPaid(invoiceId: String): Invoice {
        val invoice = requireInvoice(invoiceId)
        require(invoice.status == InvoiceStatus.ISSUED || invoice.status == InvoiceStatus.PAID) {
            "Only issued invoices can be paid"
        }
        val updated = invoice.copy(status = InvoiceStatus.PAID)
        billing.saveInvoice(updated)
        return updated
    }

    /** Aggregates invoices issued within the optional [from]..[to] window. */
    fun basSummary(from: Instant? = null, to: Instant? = null): BasSummary {
        val filtered = billing.invoices().filter { invoice ->
            val issued = invoice.issuedAt ?: return@filter from == null && to == null
            (from == null || issued >= from) && (to == null || issued < to)
        }
        return MoneyRules.basSummary(filtered)
    }

    /**
     * Replaces the lines of a draft invoice.
     *
     * Issued invoices are records and refuse edits.
     */
    fun replaceLines(invoiceId: String, lines: List<InvoiceLine>): Invoice {
        require(lines.isNotEmpty()) { "An invoice needs at least one line" }
        val invoice = requireInvoice(invoiceId)
        require(invoice.status == InvoiceStatus.DRAFT) { "Only drafts can be edited" }
        val updated = invoice.copy(lines = lines)
        billing.saveInvoice(updated)
        return updated
    }

    /** Deletes a draft invoice; issued invoices are records and cannot be deleted. */
    fun deleteDraft(invoiceId: String) {
        val invoice = requireInvoice(invoiceId)
        require(invoice.status == InvoiceStatus.DRAFT) { "Only drafts can be deleted" }
        billing.deleteInvoice(invoiceId)
    }

    /** Returns the next sequential invoice number. */
    private fun nextNumber(): String {
        val highest = billing.invoices()
            .mapNotNull { it.number.removePrefix("INV-").toIntOrNull() }
            .maxOrNull() ?: 0
        return String.format(Locale.US, "INV-%04d", highest + 1)
    }

    /** Returns the invoice with [id] or throws. */
    private fun requireInvoice(id: String): Invoice =
        billing.findInvoice(id) ?: throw IllegalArgumentException("Unknown invoice $id")
}
