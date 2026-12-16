package com.tumbil.core.agent

import com.tumbil.core.Fixtures
import com.tumbil.core.backup.BackupBundle
import com.tumbil.core.model.CatalogPart
import com.tumbil.core.model.Conversation
import com.tumbil.core.model.Invoice
import com.tumbil.core.model.InvoiceLine
import com.tumbil.core.model.KnowledgeHit
import com.tumbil.core.model.Message
import com.tumbil.core.model.MemoryFact
import com.tumbil.core.model.MessageDirection
import com.tumbil.core.model.Money
import com.tumbil.core.model.SniperMatch
import com.tumbil.core.service.DashboardKpis
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** The workspace snapshot handed to an LLM. */
class AgentSnapshotTest {

    private fun kpis() = DashboardKpis(
        activeStock = 1,
        stockValue = Money.of(120),
        activeJobs = 1,
        listedItems = 0,
        soldThisMonth = 0,
        profitThisMonth = Money.ZERO,
        agingStock = 0,
        lowParts = 1,
        openDeals = 1,
        pendingDeliveries = 0,
        unreadInbox = 2,
        pendingProposals = 0,
        funnel = emptyMap(),
    )

    private fun bundle() = BackupBundle(
        exportedAt = Fixtures.at,
        stock = listOf(Fixtures.stock()),
        jobs = listOf(Fixtures.job()),
        deals = listOf(Fixtures.deal()),
        conversations = listOf(Conversation("c1", "Sam", lastMessageAt = Fixtures.at, unread = 2)),
        messages = listOf(Message("m1", "c1", MessageDirection.INBOUND, "Is it available?", Fixtures.at)),
        invoices = listOf(
            Invoice(
                "i1", "INV-0001", "d1", "s1", "Sam",
                listOf(InvoiceLine("Fridge", 1, Money.of(450))),
            ),
        ),
        catalogParts = listOf(CatalogPart("p1", "Seal", stockQty = 1)),
        sniperMatches = listOf(
            SniperMatch("m1", "q1", "1", "Cheap fridge", Money.of(200), null, "https://x", 70, Fixtures.at),
        ),
    )

    @Test
    fun `snapshot has the main sections`() {
        val text = AgentSnapshot.build(bundle(), kpis())
        listOf("KPIs:", "STOCK:", "JOBS:", "DEALS:", "INBOX:", "INVOICES:", "LOW PARTS:", "SNIPER:")
            .forEach { marker -> assertTrue(text.contains(marker), marker) }
        assertTrue(text.contains("Is it available?"))
        assertTrue(text.contains("INV-0001"))
    }

    @Test
    fun `marketplace page and knowledge are included`() {
        val text = AgentSnapshot.build(
            bundle(),
            kpis(),
            knowledge = listOf(KnowledgeHit("k1", "Washer notes", "ch1", "pump replacement", 40)),
            marketplaceUrl = "https://m.facebook.com/marketplace/item/1",
            marketplaceText = "Westinghouse fridge A\$250",
        )
        assertTrue(text.contains("MARKETPLACE PAGE: https://m.facebook.com/marketplace/item/1"))
        assertTrue(text.contains("Westinghouse fridge"))
        assertTrue(text.contains("KNOWLEDGE:"))
        assertTrue(text.contains("Washer notes"))
    }

    @Test
    fun `memory is included`() {
        val text = AgentSnapshot.build(
            bundle(),
            kpis(),
            memory = listOf(MemoryFact("labor_rate", "30", Fixtures.at)),
        )
        assertTrue(text.contains("MEMORY:"))
        assertTrue(text.contains("labor_rate: 30"))
    }

    @Test
    fun `memory links are included`() {
        val text = AgentSnapshot.build(
            bundle(),
            kpis(),
            links = listOf("Westinghouse fridge --takes part--> door seal"),
        )
        assertTrue(text.contains("LINKS:"))
        assertTrue(text.contains("door seal"))
    }

    @Test
    fun `snapshot is capped`() {
        val long = Fixtures.stock(name = "Fridge ".repeat(900))
        val text = AgentSnapshot.build(bundle().copy(stock = listOf(long)), kpis())
        assertTrue(text.length <= AgentSnapshot.MAX_LENGTH)
        assertTrue(text.endsWith("\u2026"))
    }

    @Test
    fun `empty workspace still gives the KPI line`() {
        val text = AgentSnapshot.build(
            BackupBundle(exportedAt = Fixtures.at),
            kpis(),
        )
        assertTrue(text.startsWith("KPIs:"))
        assertTrue(!text.contains("STOCK:"))
    }
}
