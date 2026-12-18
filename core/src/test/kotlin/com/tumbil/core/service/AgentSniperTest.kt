package com.tumbil.core.service

import com.tumbil.core.TestWorld
import com.tumbil.core.agent.AgentFacts
import com.tumbil.core.agent.BriefInputs
import com.tumbil.core.model.AgentIntent
import com.tumbil.core.model.ApplianceCategory
import com.tumbil.core.model.MarketplaceCard
import com.tumbil.core.model.Money
import com.tumbil.core.model.ProposalStatus
import com.tumbil.core.model.StockStatus
import com.tumbil.core.rules.CityIndex
import com.tumbil.core.rules.GeoPoint
import com.tumbil.core.rules.ParsedCity
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Agent tools/approvals, Sniper matching and gamification. */
class AgentSniperTest {

    private val world = TestWorld()

    @Test
    fun `rule provider classifies intents`() {
        assertEquals(AgentIntent.PRICE, world.ruleProvider.classify("How much is it?"))
        assertEquals(AgentIntent.DELIVERY, world.ruleProvider.classify("Can you deliver?"))
        assertEquals(AgentIntent.PICKUP, world.ruleProvider.classify("Pickup available?"))
        assertEquals(AgentIntent.WARRANTY, world.ruleProvider.classify("What warranty?"))
        assertEquals(AgentIntent.AVAILABILITY, world.ruleProvider.classify("Is it still available?"))
        assertEquals(AgentIntent.GENERAL, world.ruleProvider.classify("Hello"))
    }

    @Test
    fun `chat answers from facts and records a run`() {
        val run = world.agent.chat("Is it available?", AgentFacts(stockStatus = StockStatus.IN_STOCK))
        assertTrue(run.reply.contains("available"))
        assertEquals("rule", run.provider)
        assertEquals(1, world.agent.runs().size)
    }

    @Test
    fun `mutating tool waits for approval then executes`() {
        val proposal = world.agent.propose(
            "followup.create",
            mapOf("title" to "Call buyer", "dueAt" to "2026-12-20T00:00:00Z"),
        )
        assertEquals(ProposalStatus.PENDING, proposal.status)
        assertEquals(0, world.deals.followUps().size)
        val executed = world.agent.approve(proposal.id)
        assertEquals(ProposalStatus.EXECUTED, executed.status)
        assertEquals(1, world.deals.followUps().size)
    }

    @Test
    fun `autopilot executes a mutating tool immediately`() {
        world.agent.setAutopilot("deal.create", true)
        val proposal = world.agent.propose(
            "deal.create",
            mapOf("buyer" to "Alex", "category" to "washer"),
        )
        assertEquals(ProposalStatus.EXECUTED, proposal.status)
        assertEquals(1, world.deals.deals().size)
    }

    @Test
    fun `read-only tools cannot be proposed and rejected proposals change nothing`() {
        assertThrows(IllegalArgumentException::class.java) {
            world.agent.propose("stock.search", mapOf("q" to "fridge"))
        }
        val proposal = world.agent.propose("deal.create", mapOf("buyer" to "Alex"))
        world.agent.reject(proposal.id)
        assertEquals(0, world.deals.deals().size)
        assertEquals(ProposalStatus.REJECTED, world.agent.proposals().first().status)
    }

    @Test
    fun `memory upserts by key`() {
        world.agent.remember("labor_rate", "25")
        world.agent.remember("labor_rate", "30")
        assertEquals(1, world.agent.memory().size)
        assertEquals("30", world.agent.memory().first().value)
    }

    @Test
    fun `brief prioritises business lines`() {
        val kpis = world.dashboard.kpis()
        val lines = world.agent.brief(
            BriefInputs(
                kpis = kpis.copy(activeJobs = 2, agingStock = 1, pendingProposals = 1),
                inboxFollowUps = listOf(InboxFollowUp("staff_reply_due", "c1", "Sam is waiting")),
            ),
        )
        assertTrue(lines.any { it.contains("2 jobs in the pipeline") })
        assertTrue(lines.any { it.contains("inbox items need a reply") })
        assertTrue(lines.any { it.contains("wait for approval") })
    }

    @Test
    fun `sniper matches a card once and closes the buy loop`() {
        world.sniper.addSearch("Fridges", "fridge", maxPrice = Money.of(300))
        val card = MarketplaceCard(
            itemId = "1",
            title = "Westinghouse fridge",
            price = Money.of(250),
            city = "Sydney, NSW",
            url = "https://www.facebook.com/marketplace/item/1",
        )
        val index = CityIndex(points = mapOf("sydney|nsw" to GeoPoint(-33.8688, 151.2093)))
        val center = ParsedCity("Sydney", "NSW")
        val matches = world.sniper.recordCards(listOf(card), center = center, index = index)
        assertEquals(1, matches.size)
        assertTrue(matches.first().score >= 50)
        assertEquals(0, world.sniper.recordCards(listOf(card), center = center, index = index).size)
        assertEquals(1, world.sniper.priceHistory("1").size)

        val item = world.sniper.recordBuy(matches.first().id, Money.of(200), category = ApplianceCategory.FRIDGE)
        assertEquals("Westinghouse fridge", item.name)
        assertEquals(1, world.sniper.buyLog().size)

        world.sniper.dismiss(matches.first().id)
        assertEquals(0, world.sniper.matches().size)
    }

    @Test
    fun `a saved search can be deleted with its matches`() {
        world.sniper.addSearch("Fridges", "fridge")
        world.sniper.recordCards(
            listOf(MarketplaceCard("1", "fridge", Money.of(200), null, "https://x/1")),
        )
        val search = world.sniper.searches().single()
        assertEquals(1, world.sniper.matches().size)
        world.sniper.deleteSearch(search.id)
        assertTrue(world.sniper.searches().isEmpty())
        assertTrue(world.sniper.matches().isEmpty())
        assertThrows(IllegalArgumentException::class.java) { world.sniper.deleteSearch(search.id) }
    }

    @Test
    fun `over-budget cards are not matched`() {
        world.sniper.addSearch("Fridges", "fridge", maxPrice = Money.of(100))
        val card = MarketplaceCard("2", "fridge", Money.of(250), null, "https://x/2")
        assertTrue(world.sniper.recordCards(listOf(card)).isEmpty())
    }

    @Test
    fun `dashboard counts live stock, deals and proposals`() {
        val item = world.stock.add("Fridge", Money.of(120))
        world.stock.setStatus(item.id, StockStatus.LISTED)
        world.deals.create("Sam")
        world.agent.propose("deal.create", mapOf("buyer" to "Alex"))
        val kpis = world.dashboard.kpis()
        assertEquals(1, kpis.activeStock)
        assertEquals(Money.of(120), kpis.stockValue)
        assertEquals(1, kpis.listedItems)
        assertEquals(1, kpis.openDeals)
        assertEquals(1, kpis.pendingProposals)
    }

    @Test
    fun `a failing tool marks the proposal failed instead of crashing`() {
        val proposal = world.agent.propose("followup.create", mapOf("title" to "No date"))
        val result = world.agent.approve(proposal.id)
        assertEquals(ProposalStatus.FAILED, result.status)
        assertTrue(result.result!!.contains("dueAt"))
    }
}
