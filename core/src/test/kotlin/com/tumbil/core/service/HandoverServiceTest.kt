package com.tumbil.core.service

import com.tumbil.core.TestWorld
import com.tumbil.core.model.ApplianceCategory
import com.tumbil.core.model.DealStage
import com.tumbil.core.model.DeliveryMethod
import com.tumbil.core.model.DeliveryStatus
import com.tumbil.core.model.Money
import com.tumbil.core.model.WarrantyStatus
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

/** Trade-ins, warranty claims and no-shows. */
class HandoverServiceTest {

    private val world = TestWorld()

    @Test
    fun `trade-in creates zero-cost stock and links it to the deal`() {
        val deal = world.deals.create("Sam", ApplianceCategory.WASHER)
        val item = world.handover.captureTradeIn(deal.id, "Old Bosch washer", ApplianceCategory.WASHER)
        assertEquals(Money.ZERO, item.purchaseCost)
        assertEquals("Old Bosch washer", item.name)
        assertEquals(item.id, world.deals.find(deal.id)!!.tradeInStockId)
        assertEquals(item.id, world.handover.tradeInFor(world.deals.find(deal.id)!!)!!.id)
        assertEquals(1, world.jobRepo.findByStock(item.id)?.let { 1 } ?: 0)
    }

    @Test
    fun `a warranty claim is stored`() {
        val item = world.stock.add("Fridge", Money.of(120), salePrice = Money.of(450))
        val deal = world.deals.create("Sam")
        world.deals.linkStock(deal.id, item.id)
        val warranty = world.deals.sell(deal.id, Money.of(450))
        val claim = world.handover.recordClaim(warranty.id, "Not cooling", "Gas top-up", Money.of(40))
        assertEquals("Not cooling", claim.issue)
        assertEquals(Money.of(40), claim.cost)
        assertEquals(1, world.salesRepo.claims(warranty.id).size)
        assertEquals(WarrantyStatus.CLAIMED, world.salesRepo.warranties().single().status)
        assertThrows(IllegalArgumentException::class.java) {
            world.handover.recordClaim("missing", "issue")
        }
    }

    @Test
    fun `a no-show loses the deal and raises the buyer count`() {
        val deal = world.deals.create("Sam")
        val lost = world.handover.markNoShow(deal.id)
        assertEquals(DealStage.LOST, lost.stage)
        val customer = world.customerRepo.all().single()
        assertEquals("Sam", customer.name)
        assertEquals(1, customer.noShowCount)
        world.handover.markNoShow(deal.id)
        assertEquals(2, world.customerRepo.all().single().noShowCount)
    }

    @Test
    fun `completing a delivery with old-unit removal takes it in once`() {
        val deal = world.deals.create("Sam")
        val delivery = world.deals.scheduleDelivery(deal.id, DeliveryMethod.DELIVERY, removeOldUnit = true)
        val done = world.handover.completeDelivery(delivery.id)
        assertEquals(DeliveryStatus.DELIVERED, done.status)
        val tradeIn = world.deals.find(deal.id)!!.tradeInStockId
        assertEquals(true, tradeIn != null)
        assertEquals(1, world.stockRepo.all().count { it.name.contains("Old unit") })
        world.handover.completeDelivery(delivery.id)
        assertEquals(1, world.stockRepo.all().count { it.name.contains("Old unit") })
    }

    @Test
    fun `no old unit without the flag`() {
        val deal = world.deals.create("Sam")
        val delivery = world.deals.scheduleDelivery(deal.id)
        world.handover.completeDelivery(delivery.id)
        assertEquals(null, world.deals.find(deal.id)!!.tradeInStockId)
    }

    @Test
    fun `a sold deal cannot be a no-show`() {
        val item = world.stock.add("Fridge", Money.of(120), salePrice = Money.of(450))
        val deal = world.deals.create("Sam")
        world.deals.linkStock(deal.id, item.id)
        world.deals.sell(deal.id, Money.of(450))
        assertThrows(IllegalArgumentException::class.java) { world.handover.markNoShow(deal.id) }
    }

    @Test
    fun `warranty status can still be claimed`() {
        val item = world.stock.add("Fridge", Money.of(120), salePrice = Money.of(450))
        val deal = world.deals.create("Sam")
        world.deals.linkStock(deal.id, item.id)
        val warranty = world.deals.sell(deal.id, Money.of(450))
        val claimed = world.deals.markWarrantyClaimed(warranty.id)
        assertEquals(WarrantyStatus.CLAIMED, claimed.status)
        assertThrows(IllegalArgumentException::class.java) { world.deals.markWarrantyClaimed("missing") }
    }
}
