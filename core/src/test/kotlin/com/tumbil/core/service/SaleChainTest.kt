package com.tumbil.core.service

import com.tumbil.core.Fixtures
import com.tumbil.core.TestWorld
import com.tumbil.core.model.DealStage
import com.tumbil.core.model.Money
import com.tumbil.core.model.StockStatus
import kotlin.time.Duration.Companion.days
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** The close-the-sale chain. */
class SaleChainTest {

    private val world = TestWorld()

    /** A deal with linked stock, ready to sell. */
    private fun readyDeal(): Pair<String, String> {
        val item = world.stock.add("Fridge", Money.of(120), salePrice = Money.of(450))
        val deal = world.deals.create("Sam")
        world.deals.linkStock(deal.id, item.id)
        return deal.id to item.id
    }

    @Test
    fun `closing a sale sells, warranties and invoices`() {
        val (dealId, stockId) = readyDeal()
        val closed = world.saleChain.close(dealId, Money.of(450))
        assertEquals(DealStage.SOLD, closed.deal.stage)
        assertEquals(Money.of(450), closed.deal.saleAmount)
        assertEquals(StockStatus.SOLD, world.stock.find(stockId)!!.status)
        assertEquals(closed.warranty.id, world.salesRepo.warranties().single().id)
        assertEquals("INV-0001", closed.invoice.number)
        assertEquals(Money.of(450), closed.invoice.totalIncGst())
        assertTrue(closed.followUp.title.contains("Sam"))
        assertEquals(1, world.deals.followUps().size)
    }

    @Test
    fun `a retry is refused and creates nothing else`() {
        val (dealId, _) = readyDeal()
        world.saleChain.close(dealId, Money.of(450))
        assertThrows(IllegalArgumentException::class.java) {
            world.saleChain.close(dealId, Money.of(450))
        }
        assertEquals(1, world.invoices.all().size)
        assertEquals(1, world.deals.followUps().size)
        assertEquals(1, world.salesRepo.warranties().size)
    }

    @Test
    fun `an existing draft invoice is reused`() {
        val (dealId, _) = readyDeal()
        val draft = world.invoices.createForDeal(dealId)
        val closed = world.saleChain.close(dealId, Money.of(450))
        assertEquals(draft.id, closed.invoice.id)
        assertEquals(1, world.invoices.all().size)
    }

    @Test
    fun `the check-in is a week out`() {
        val (dealId, _) = readyDeal()
        val closed = world.saleChain.close(dealId, Money.of(450))
        assertEquals(Fixtures.at + 7.days, closed.followUp.dueAt)
    }
}
