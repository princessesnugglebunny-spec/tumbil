package com.tumbil.core

import com.tumbil.core.agent.AgentService
import com.tumbil.core.agent.RuleProvider
import com.tumbil.core.agent.ToolRegistry
import com.tumbil.core.agent.ToolServices
import com.tumbil.core.fakes.MemoryAgentRepository
import com.tumbil.core.fakes.MemoryBillingRepository
import com.tumbil.core.fakes.MemoryCatalogRepository
import com.tumbil.core.fakes.MemoryCustomerRepository
import com.tumbil.core.fakes.MemoryGamifyRepository
import com.tumbil.core.fakes.MemoryInboxRepository
import com.tumbil.core.fakes.MemoryJobRepository
import com.tumbil.core.fakes.MemoryKnowledgeRepository
import com.tumbil.core.fakes.MemoryMediaRepository
import com.tumbil.core.fakes.MemoryPromptRepository
import com.tumbil.core.fakes.MemorySalesRepository
import com.tumbil.core.fakes.MemorySettingsRepository
import com.tumbil.core.fakes.MemorySniperRepository
import com.tumbil.core.fakes.MemoryStockRepository
import com.tumbil.core.model.SequentialIdGenerator
import com.tumbil.core.model.XpEventType
import com.tumbil.core.service.AgentRepository
import com.tumbil.core.service.BillingRepository
import com.tumbil.core.service.CatalogRepository
import com.tumbil.core.service.CatalogService
import com.tumbil.core.service.CustomerRepository
import com.tumbil.core.service.DashboardService
import com.tumbil.core.service.DealService
import com.tumbil.core.service.GamifyRepository
import com.tumbil.core.service.GamifyService
import com.tumbil.core.service.InboxRepository
import com.tumbil.core.service.InboxService
import com.tumbil.core.service.InvoiceService
import com.tumbil.core.service.JobRepository
import com.tumbil.core.service.HandoverService
import com.tumbil.core.service.JobService
import com.tumbil.core.service.LearningService
import com.tumbil.core.service.MemoryGraphService
import com.tumbil.core.service.PromptLibrary
import com.tumbil.core.service.PromptRepository
import com.tumbil.core.service.KnowledgeRepository
import com.tumbil.core.service.KnowledgeService
import com.tumbil.core.service.PricingService
import com.tumbil.core.service.ResearchService
import com.tumbil.core.service.ListingService
import com.tumbil.core.service.MediaRepository
import com.tumbil.core.service.PhotoService
import com.tumbil.core.service.SalesRepository
import com.tumbil.core.service.SettingsRepository
import com.tumbil.core.service.SniperRepository
import com.tumbil.core.service.SniperService
import com.tumbil.core.service.StockRepository
import com.tumbil.core.service.StockService
import com.tumbil.core.service.StocktakeService
import com.tumbil.core.support.ActivitySink
import com.tumbil.core.support.FixedTimeSource
import kotlinx.datetime.TimeZone

/** Records activity events so tests can assert what the services reported. */
class RecordingActivitySink : ActivitySink {
    val events = mutableListOf<Pair<XpEventType, String>>()

    override fun record(type: XpEventType, detail: String) {
        events += type to detail
    }
}

/** Fully wired in-memory application used by the service tests. */
class TestWorld {
    val clock = FixedTimeSource(Fixtures.at)
    val ids = SequentialIdGenerator("id")
    val activity = RecordingActivitySink()

    val stockRepo: StockRepository = MemoryStockRepository()
    val jobRepo: JobRepository = MemoryJobRepository()
    val salesRepo: SalesRepository = MemorySalesRepository()
    val inboxRepo: InboxRepository = MemoryInboxRepository()
    val billingRepo: BillingRepository = MemoryBillingRepository()
    val catalogRepo: CatalogRepository = MemoryCatalogRepository()
    val customerRepo: CustomerRepository = MemoryCustomerRepository()
    val knowledgeRepo: KnowledgeRepository = MemoryKnowledgeRepository()
    val mediaRepo: MediaRepository = MemoryMediaRepository()
    val agentRepo: AgentRepository = MemoryAgentRepository()
    val sniperRepo: SniperRepository = MemorySniperRepository()
    val gamifyRepo: GamifyRepository = MemoryGamifyRepository()
    val settingsRepo: SettingsRepository = MemorySettingsRepository()
    val promptRepo: PromptRepository = MemoryPromptRepository()

    val stock = StockService(stockRepo, jobRepo, ids, clock, activity)
    val catalog = CatalogService(catalogRepo, ids)
    val jobs = JobService(jobRepo, stockRepo, catalogRepo, ids, clock, activity)
    val deals = DealService(salesRepo, stockRepo, jobRepo, ids, clock, activity)
    val handover = HandoverService(salesRepo, stockRepo, customerRepo, stock, ids, clock)
    val inbox = InboxService(inboxRepo, customerRepo, ids, clock, zone = TimeZone.UTC)
    val invoices = InvoiceService(billingRepo, salesRepo, stockRepo, ids, clock, activity)
    val knowledge = KnowledgeService(knowledgeRepo, ids, clock)
    val photos = PhotoService(mediaRepo, ids, clock)
    val listings = ListingService(mediaRepo, jobRepo, stockRepo, ids, clock)
    val sniper = SniperService(sniperRepo, stock, ids, clock, activity)
    val pricing = PricingService(stockRepo, salesRepo, jobRepo, sniperRepo)
    val research = ResearchService(jobRepo, stockRepo, knowledgeRepo, jobs)
    val memoryGraph = MemoryGraphService(agentRepo)
    val learning = LearningService(jobRepo, stockRepo, knowledge, clock)
    val promptLibrary = PromptLibrary(promptRepo, ids, clock)
    val gamify = GamifyService(gamifyRepo, ids, clock, TimeZone.UTC)
    val dashboard = DashboardService(
        stockRepo, jobRepo, salesRepo, inboxRepo, catalogRepo, agentRepo, deals, clock,
    )
    val ruleProvider = RuleProvider()
    val tools = ToolRegistry.standard(
        ToolServices(stock, jobs, deals, invoices, knowledge, sniper, catalog, inbox, listings, dashboard, gamify, pricing),
    )
    val agent = AgentService(agentRepo, ruleProvider, tools, ids, clock)
    val stocktake = StocktakeService(stockRepo, catalogRepo, ids, clock)
}
