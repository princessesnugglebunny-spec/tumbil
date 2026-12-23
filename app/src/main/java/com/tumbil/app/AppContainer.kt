package com.tumbil.app

import com.tumbil.app.weather.WeatherStore

import com.tumbil.app.update.UpdateChecker

import com.tumbil.core.backup.PassphraseBackup

import android.content.Context
import com.tumbil.app.agent.AgentSettings
import com.tumbil.app.billing.Subscription
import com.tumbil.app.agent.SkillCatalog
import com.tumbil.app.agent.LlmClient
import com.tumbil.app.crash.CrashLog
import com.tumbil.app.data.AndroidBackupKey
import com.tumbil.app.data.DeviceSettings
import com.tumbil.app.data.LocalRepositories
import com.tumbil.app.data.SnapshotStore
import com.tumbil.app.marketplace.MarketplacePageContext
import com.tumbil.app.ui.AgentBarTitle
import com.tumbil.app.ui.DeepLinkIntent
import com.tumbil.app.ui.MarketplaceIntent
import com.tumbil.app.ui.ResearchIntent
import com.tumbil.app.media.MediaGc
import com.tumbil.app.media.PhotoStore
import com.tumbil.core.agent.AgentService
import com.tumbil.core.agent.RuleProvider
import com.tumbil.core.agent.UndoJournal
import com.tumbil.core.agent.ToolRegistry
import com.tumbil.core.agent.ToolServices
import com.tumbil.core.backup.BackupBundle
import com.tumbil.core.backup.EncryptedBackup
import com.tumbil.core.backup.BackupGateway
import com.tumbil.core.backup.BackupService
import com.tumbil.core.model.ReplyTemplate
import com.tumbil.core.model.UuidIdGenerator
import com.tumbil.core.service.BridgeSyncService
import com.tumbil.core.service.CatalogService
import com.tumbil.core.service.CustomerService
import com.tumbil.core.service.DashboardService
import com.tumbil.core.service.DealService
import com.tumbil.core.service.HandoverService
import com.tumbil.core.service.InboxService
import com.tumbil.core.service.InvoiceService
import com.tumbil.core.service.JobService
import com.tumbil.core.service.KnowledgeService
import com.tumbil.core.service.LearningService
import com.tumbil.core.service.ListingService
import com.tumbil.core.service.MemoryGraphService
import com.tumbil.core.service.PhotoService
import com.tumbil.core.service.PricingService
import com.tumbil.core.service.PromptLibrary
import com.tumbil.core.service.ResearchService
import com.tumbil.core.service.SaleChainService
import com.tumbil.core.service.SniperService
import com.tumbil.core.service.StockService
import com.tumbil.core.skills.SkillEngine
import com.tumbil.core.service.StocktakeService
import com.tumbil.core.support.SystemTimeSource
import com.tumbil.core.support.TimeSource

/** Wires the workspace, services and agent together for the whole app. */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext
    private val snapshotStore = SnapshotStore(appContext)

    /** Wall clock shared by every service. */
    val clock: TimeSource = SystemTimeSource

    private val ids = UuidIdGenerator()

    /** Every local repository, backed by one persisted workspace. */
    val repositories: LocalRepositories

    /** Saved LLM provider configuration. */
    val agentSettings: AgentSettings

    /** Configured LLM client for Copilot. */
    val llm: LlmClient

    /** Page open in the Marketplace WebView, for agent context. */
    val pageContext: MarketplacePageContext = MarketplacePageContext()

    /** Session stack of reversible agent actions. */
    val undoJournal = UndoJournal()

    /** Title the current screen wants in the global agent bar. */
    val agentBarTitle: AgentBarTitle = AgentBarTitle()

    /** A URL the Marketplace WebView should open next. */
    val marketplaceIntent = MarketplaceIntent()

    /** A URL the research browser should open next. */
    val researchIntent = ResearchIntent()

    /** A record link the app should open next. */
    val deepLinkIntent = DeepLinkIntent()

    /** Checks the rolling release for a newer build. */
    val updateChecker = UpdateChecker()

    /** Cached Open-Meteo weather for the live background (built on first use). */
    val weather: WeatherStore by lazy { WeatherStore(appContext, deviceSettings) }

    /** Play subscription, when this build allows billing. */
    val subscription: Subscription by lazy { Subscription(appContext, deviceSettings) }

    /** Orphaned media cleanup. */
    val mediaGc: MediaGc by lazy { MediaGc(appContext) }

    /** The last crash, for sharing. */
    val crashLog: CrashLog by lazy { CrashLog(appContext) }

    /** Device-local settings such as the app lock. */
    val deviceSettings = DeviceSettings(appContext)

    /** AES-GCM envelope for encrypted backup export/import. */
    val encryptedBackup: EncryptedBackup

    /** Portable passphrase-protected backup envelope. */
    val passphraseBackup: PassphraseBackup = PassphraseBackup()

    /** Bitmap import, optimisation and storage for QA photos. */
    val photoStore: PhotoStore

    /** Bundled phone skills matched against commands. */
    val skills: SkillEngine

    /** CRM agent with tool proposals and approvals. */
    val agent: AgentService

    /** Every callable agent tool, including autopilot candidates. */
    val tools: ToolRegistry


    val stock: StockService
    val jobs: JobService
    val deals: DealService
    val handover: HandoverService
    val bridgeSync: BridgeSyncService
    val inbox: InboxService
    val invoices: InvoiceService
    val catalog: CatalogService
    val knowledge: KnowledgeService
    val sniper: SniperService
    val dashboard: DashboardService
    val stocktake: StocktakeService
    val photos: PhotoService
    val pricing: PricingService
    val research: ResearchService
    val saleChain: SaleChainService
    val memoryGraph: MemoryGraphService
    val learning: LearningService
    val promptLibrary: PromptLibrary
    val customerService: CustomerService
    val listings: ListingService
    val backup: BackupService

    init {
        val initial = snapshotStore.load() ?: BackupBundle(exportedAt = clock.now())
        repositories = LocalRepositories(initial) { snapshotStore.persist(it) }
        if (!deviceSettings.isSeeded()) {
            STARTER_TEMPLATES.forEach { repositories.inbox.saveTemplate(it) }
            deviceSettings.markSeeded()
        }
        agentSettings = AgentSettings(appContext)
        llm = LlmClient(agentSettings)
        photoStore = PhotoStore(appContext)
        skills = SkillCatalog(appContext).load()
        encryptedBackup = EncryptedBackup(AndroidBackupKey())
        stock = StockService(repositories.stock, repositories.jobs, ids, clock)
        catalog = CatalogService(repositories.catalog, ids)
        jobs = JobService(repositories.jobs, repositories.stock, repositories.catalog, ids, clock)
        deals = DealService(repositories.sales, repositories.stock, repositories.jobs, ids, clock)
        handover = HandoverService(repositories.sales, repositories.stock, repositories.customers, stock, ids, clock)
        inbox = InboxService(
            repositories.inbox,
            repositories.customers,
            ids,
            clock,
            slaPolicy = { repositories.settings.slaPolicy() },
        )
        bridgeSync = BridgeSyncService(inbox, repositories.inbox)
        invoices = InvoiceService(repositories.billing, repositories.sales, repositories.stock, ids, clock)
        knowledge = KnowledgeService(repositories.knowledge, ids, clock)
        sniper = SniperService(repositories.sniper, stock, ids, clock)
        dashboard = DashboardService(
            repositories.stock,
            repositories.jobs,
            repositories.sales,
            repositories.inbox,
            repositories.catalog,
            repositories.agent,
            deals,
            clock,
        )
        val ruleProvider = RuleProvider()
        photos = PhotoService(repositories.media, ids, clock)
        pricing = PricingService(repositories.stock, repositories.sales, repositories.jobs, repositories.sniper)
        research = ResearchService(repositories.jobs, repositories.stock, repositories.knowledge, jobs)
        saleChain = SaleChainService(deals, invoices, clock)
        memoryGraph = MemoryGraphService(repositories.agent)
        learning = LearningService(repositories.jobs, repositories.stock, knowledge, clock)
        promptLibrary = PromptLibrary(repositories.prompts, ids, clock)
        customerService = CustomerService(repositories.customers)
        listings = ListingService(repositories.media, repositories.jobs, repositories.stock, ids, clock)
        tools = ToolRegistry.standard(
            ToolServices(
                stock, jobs, deals, invoices, knowledge, sniper, catalog, inbox, listings, dashboard,
                pricing, repositories.agent, memoryGraph, repositories.sales,
            ),
        )
        agent = AgentService(repositories.agent, ruleProvider, tools, ids, clock) { proposal ->
            undoJournal.record(proposal.summary, repositories.data.value)
        }
        stocktake = StocktakeService(repositories.stock, repositories.catalog, ids, clock)
        val gateway = object : BackupGateway {
            override fun snapshot(): BackupBundle = repositories.data.value
            override fun restore(bundle: BackupBundle) = repositories.restore(bundle)
        }
        backup = BackupService(gateway)
    }

    /** True when an AI call is configured and the operator consented to it. */
    fun aiReady(): Boolean = llm.isConfigured() && deviceSettings.aiConsentGiven.value

    /** A short line on workspace size and write cost. */
    fun workspaceStats(): String {
        val data = repositories.data.value
        val records = data.stock.size + data.jobs.size + data.deals.size +
            data.messages.size + data.invoices.size + data.knowledge.size
        return "$records records \u00b7 ${snapshotStore.lastSizeChars / 1024} KB \u00b7 last save ${snapshotStore.lastWriteMillis} ms"
    }

    /** Writes the current workspace synchronously, e.g. when the app stops. */
    fun flush() {
        snapshotStore.flush(repositories.data.value)
    }
}

/** Reply templates installed on first run. */
private val STARTER_TEMPLATES = listOf(
    ReplyTemplate("tpl-availability", "Availability", "Yes, it's still available. When would you like to pick it up?"),
    ReplyTemplate("tpl-dimensions", "Dimensions", "Happy to check the exact size for you - what cavity are you fitting it into?"),
    ReplyTemplate("tpl-delivery", "Delivery", "I can deliver locally or you can pick it up. What suburb are you in?"),
    ReplyTemplate("tpl-warranty", "Warranty", "It comes with a warranty on parts and labour. I'll send the handover record with the sale."),
    ReplyTemplate("tpl-pickup", "Pickup", "Pickup is from the workshop. I'll send the address once we lock in a time."),
)
