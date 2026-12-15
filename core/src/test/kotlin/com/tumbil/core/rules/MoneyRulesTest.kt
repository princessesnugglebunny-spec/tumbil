package com.tumbil.core.rules

import com.tumbil.core.Fixtures
import com.tumbil.core.model.Invoice
import com.tumbil.core.model.InvoiceLine
import com.tumbil.core.model.InvoiceStatus
import com.tumbil.core.model.Money
import com.tumbil.core.model.PartNeed
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** Labour, margin, GST and BAS arithmetic. */
class MoneyRulesTest {

    @Test
    fun `labour converts minutes at the hourly rate`() {
        assertEquals(Money.of(25), MoneyRules.laborCost(60))
        assertEquals(Money.of(37, 50), MoneyRules.laborCost(90))
        assertEquals(Money.ZERO, MoneyRules.laborCost(0))
    }

    @Test
    fun `margin subtracts purchase, parts and labour`() {
        val parts = listOf(PartNeed(id = "p1", name = "Seal", estimatedCost = Money.of(65)))
        val margin = MoneyRules.margin(
            salePrice = Money.of(450),
            purchaseCost = Money.of(120),
            parts = parts,
            laborMinutes = 90,
        )
        assertEquals(Money.of(227, 50), margin)
    }

    @Test
    fun `GST split of an inclusive amount`() {
        val split = MoneyRules.gstSplit(Money.of(110))
        assertEquals(Money.of(10), split.gst)
        assertEquals(Money.of(100), split.exGst)
        assertEquals(Money.of(110), split.incGst)
    }

    @Test
    fun `BAS counts issued and paid invoices only`() {
        val issued = Invoice(
            id = "i1", number = "INV-1", dealId = "d1", stockId = "s1", buyerName = "Sam",
            lines = listOf(InvoiceLine("Fridge", 1, Money.of(110))),
            status = InvoiceStatus.ISSUED,
        )
        val paid = issued.copy(id = "i2", number = "INV-2", status = InvoiceStatus.PAID)
        val draft = issued.copy(id = "i3", number = "INV-3", status = InvoiceStatus.DRAFT)
        val summary = MoneyRules.basSummary(listOf(issued, paid, draft))
        assertEquals(2, summary.invoiceCount)
        assertEquals(Money.of(220), summary.totalIncGst)
        assertEquals(Money.of(20), summary.gstOnSales)
        assertEquals(Money.of(200), summary.salesExGst)
    }

    @Test
    fun `stock fixture margin is stable`() {
        val stock = Fixtures.stock()
        assertEquals(Money.of(330), MoneyRules.margin(stock.salePrice!!, stock.purchaseCost))
    }
}
