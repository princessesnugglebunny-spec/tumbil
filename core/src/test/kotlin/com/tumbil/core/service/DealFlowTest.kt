package com.tumbil.core.service

import com.tumbil.core.Fixtures
import com.tumbil.core.TestWorld
import com.tumbil.core.model.ApplianceCategory
import com.tumbil.core.model.DealStage
import com.tumbil.core.model.DeliveryMethod
import com.tumbil.core.model.DeliveryStatus
import com.tumbil.core.model.Money
import com.tumbil.core.model.WarrantyStatus
import com.tumbil.core.rules.WarrantyRules
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Deal pipeline, deposits, delivery, sale and warranty. */
class DealFlowTest {

    private val world = TestWorld()

    @Test
    fun `deal moves through deposit and sale into warranty`() {
        val item = world.stock.add("Fridge", Money.of(120), salePrice = Money.of(450))
        val deal = world.deals.create("Sam", ApplianceCategory.FRIDGE)
        val linked = world.deals.linkStock(deal.id, item.id)
        assertEquals(DealStage.NEGOTIATING, linked.stage)

        val deposited = world.deals.recordDeposit(deal.id, Money.of(100), "cash")
        assertEquals(DealStage.DEPOSIT, deposited.stage)

        val warranty = world.deals.sell(deal.id, Money.of(450))
        assertEquals(WarrantyStatus.ACTIVE, warranty.status)
        assertEquals(WarrantyRules.until(Fixtures.at, ApplianceCategory.FRIDGE), warranty.warrantyUntil)
        assertEquals(DealStage.SOLD, world.deals.find(deal.id)!!.stage)
        assertEquals(com.tumbil.core.model.StockStatus.SOLD, world.stock.find(item.id)!!.status)
    }

    @Test
    fun `selling without linked stock is rejected`() {
        val deal = world.deals.create("Sam")
        assertThrows(IllegalStateException::class.java) {
            world.deals.sell(deal.id, Money.of(100))
        }
    }

    @Test
    fun `profit subtracts purchase, parts, labour and delivery`() {
        val item = world.stock.add("Fridge", Money.of(120), salePrice = Money.of(450))
        val job = world.jobRepo.findByStock(item.id)!!
        world.jobs.logLabour(job.id, 60)
        val deal = world.deals.create("Sam")
        world.deals.linkStock(deal.id, item.id)
        world.deals.scheduleDelivery(deal.id, DeliveryMethod.DELIVERY, "1 Test St", cost = Money.of(10))
        world.deals.sell(deal.id, Money.of(450))
        val profit = world.deals.profit(deal.id)
        assertEquals(Money.of(450), profit.saleAmount)
        assertEquals(Money.of(25), profit.laborCost)
        assertEquals(Money.of(10), profit.deliveryCost)
        assertEquals(Money.of(295), profit.profit)
    }

    @Test
    fun `delivery status and proof are tracked`() {
        val deal = world.deals.create("Sam")
        val delivery = world.deals.scheduleDelivery(deal.id)
        assertEquals(DeliveryStatus.SCHEDULED, delivery.status)
        val out = world.deals.updateDelivery(delivery.id, DeliveryStatus.OUT)
        assertEquals(DeliveryStatus.OUT, out.status)
        val proved = world.deals.attachProof(delivery.id, "/proof.jpg")
        assertEquals("/proof.jpg", proved.proofPath)
    }

    @Test
    fun `follow-ups can be added and completed`() {
        val task = world.deals.addFollowUp("Call buyer", Fixtures.at)
        assertEquals(1, world.deals.followUps().size)
        world.deals.completeFollowUp(task.id)
        assertEquals(true, world.deals.followUps().first().done)
    }

    @Test
    fun `deposit must be positive`() {
        val deal = world.deals.create("Sam")
        assertThrows(IllegalArgumentException::class.java) {
            world.deals.recordDeposit(deal.id, Money.ZERO)
        }
    }

    @Test
    fun `a deal can be marked lost with a reason`() {
        val deal = world.deals.create("Sam")
        val lost = world.deals.lose(deal.id, "bought elsewhere")
        assertEquals(DealStage.LOST, lost.stage)
        assertEquals("bought elsewhere", lost.lostReason)
        assertThrows(IllegalArgumentException::class.java) { world.deals.lose(deal.id, "  ") }
    }

    @Test
    fun `a sold deal cannot be lost`() {
        val item = world.stock.add("Fridge", Money.of(120), salePrice = Money.of(450))
        val deal = world.deals.create("Sam")
        world.deals.linkStock(deal.id, item.id)
        world.deals.sell(deal.id, Money.of(450))
        assertThrows(IllegalArgumentException::class.java) { world.deals.lose(deal.id, "nope") }
    }

    @Test
    fun `a sold deal cannot be sold or deposited again`() {
        val item = world.stock.add("Fridge", Money.of(120), salePrice = Money.of(450))
        val deal = world.deals.create("Sam")
        world.deals.linkStock(deal.id, item.id)
        world.deals.sell(deal.id, Money.of(450))
        assertThrows(IllegalArgumentException::class.java) { world.deals.sell(deal.id, Money.of(450)) }
        assertThrows(IllegalArgumentException::class.java) { world.deals.recordDeposit(deal.id, Money.of(50)) }
    }

    @Test
    fun `a deal can be deleted unless it is sold`() {
        val deal = world.deals.create("Sam")
        world.deals.scheduleDelivery(deal.id)
        world.deals.delete(deal.id)
        assertEquals(null, world.deals.find(deal.id))
        assertTrue(world.deals.deliveries().isEmpty())

        val item = world.stock.add("Fridge", Money.of(120), salePrice = Money.of(450))
        val sold = world.deals.create("Alex")
        world.deals.linkStock(sold.id, item.id)
        world.deals.sell(sold.id, Money.of(450))
        assertThrows(IllegalArgumentException::class.java) { world.deals.delete(sold.id) }
    }
}
