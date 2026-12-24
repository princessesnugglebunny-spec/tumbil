package com.tumbil.app.data

import com.tumbil.core.backup.BackupBundle
import com.tumbil.core.model.ActionProposal
import com.tumbil.core.model.AutomationSettings
import com.tumbil.core.model.AutomationState
import com.tumbil.core.model.AgentRun
import com.tumbil.core.model.CopilotLine
import com.tumbil.core.model.AutonomySettings
import com.tumbil.core.model.BuyLogEntry
import com.tumbil.core.model.CatalogPart
import com.tumbil.core.model.Conversation
import com.tumbil.core.model.Customer
import com.tumbil.core.model.Deal
import com.tumbil.core.model.Delivery
import com.tumbil.core.model.FollowUpTask
import com.tumbil.core.model.InboxNotification
import com.tumbil.core.model.Invoice
import com.tumbil.core.model.Job
import com.tumbil.core.model.KnowledgeDocument
import com.tumbil.core.model.ListingDraft
import com.tumbil.core.model.MemoryCandidate
import com.tumbil.core.model.MemoryEdge
import com.tumbil.core.model.MemoryFact
import com.tumbil.core.model.MemoryNode
import com.tumbil.core.model.Message
import com.tumbil.core.model.PhotoAsset
import com.tumbil.core.model.PricePoint
import com.tumbil.core.model.PromptSnippet
import com.tumbil.core.model.ReplyTemplate
import com.tumbil.core.model.SlaPolicy
import com.tumbil.core.model.SniperMatch
import com.tumbil.core.model.SniperSearch
import com.tumbil.core.model.StockItem
import com.tumbil.core.model.StocktakeEntry
import com.tumbil.core.model.Warranty
import com.tumbil.core.model.WarrantyClaim
import com.tumbil.core.rules.FilterSettings
import com.tumbil.core.rules.ParsedCity
import com.tumbil.core.service.AgentRepository
import com.tumbil.core.service.AutomationRepository
import com.tumbil.core.service.BillingRepository
import com.tumbil.core.service.CatalogRepository
import com.tumbil.core.service.CustomerRepository
import com.tumbil.core.service.InboxRepository
import com.tumbil.core.service.JobRepository
import com.tumbil.core.service.KnowledgeRepository
import com.tumbil.core.service.MediaRepository
import com.tumbil.core.service.PromptRepository
import com.tumbil.core.service.SalesRepository
import com.tumbil.core.service.SettingsRepository
import com.tumbil.core.service.SniperRepository
import com.tumbil.core.service.StockRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.updateAndGet

/** Returns [list] with [item] replacing the entry that shares its id. */
private fun <T> upsert(list: List<T>, item: T, id: (T) -> String): List<T> =
    list.filterNot { id(it) == id(item) } + item

/**
 * The observable workspace shared by every local repository.
 *
 * Holds one immutable [BackupBundle]; each write swaps in a new bundle and
 * hands it to [onPersist].
 */
class WorkspaceState(
    initial: BackupBundle,
    private val onPersist: (BackupBundle) -> Unit = {},
) {
    private val state = MutableStateFlow(initial)

    /** Observable workspace used by the UI. */
    val data: StateFlow<BackupBundle> = state.asStateFlow()

    /** Mutates the workspace and persists the result. */
    fun update(block: (BackupBundle) -> BackupBundle) {
        onPersist(state.updateAndGet(block))
    }

    /** Replaces the whole workspace (backup restore) and persists it. */
    fun replace(bundle: BackupBundle) {
        onPersist(state.updateAndGet { bundle })
    }
}

/** In-process [StockRepository]. */
class LocalStockRepository(private val workspace: WorkspaceState) : StockRepository {
    override fun all(): List<StockItem> = workspace.data.value.stock
    override fun find(id: String): StockItem? = workspace.data.value.stock.firstOrNull { it.id == id }
    override fun save(item: StockItem) =
        workspace.update { it.copy(stock = upsert(it.stock, item) { row -> row.id }) }
    override fun delete(id: String) =
        workspace.update { it.copy(stock = it.stock.filterNot { row -> row.id == id }) }
}

/** In-process [JobRepository]. */
class LocalJobRepository(private val workspace: WorkspaceState) : JobRepository {
    override fun all(): List<Job> = workspace.data.value.jobs
    override fun find(id: String): Job? = workspace.data.value.jobs.firstOrNull { it.id == id }
    override fun findByStock(stockItemId: String): Job? =
        workspace.data.value.jobs.firstOrNull { it.stockItemId == stockItemId }
    override fun save(job: Job) =
        workspace.update { it.copy(jobs = upsert(it.jobs, job) { row -> row.id }) }
    override fun delete(id: String) =
        workspace.update { it.copy(jobs = it.jobs.filterNot { row -> row.id == id }) }
}

/** In-process [SalesRepository]. */
class LocalSalesRepository(private val workspace: WorkspaceState) : SalesRepository {
    override fun deals(): List<Deal> = workspace.data.value.deals
    override fun findDeal(id: String): Deal? = workspace.data.value.deals.firstOrNull { it.id == id }
    override fun saveDeal(deal: Deal) =
        workspace.update { it.copy(deals = upsert(it.deals, deal) { row -> row.id }) }
    override fun deleteDeal(id: String) =
        workspace.update { bundle ->
            bundle.copy(
                deals = bundle.deals.filterNot { it.id == id },
                deliveries = bundle.deliveries.filterNot { it.dealId == id },
                followUps = bundle.followUps.filterNot { it.dealId == id },
            )
        }
    override fun deliveries(dealId: String?): List<Delivery> =
        workspace.data.value.deliveries.filter { dealId == null || it.dealId == dealId }
    override fun findDelivery(id: String): Delivery? =
        workspace.data.value.deliveries.firstOrNull { it.id == id }
    override fun saveDelivery(delivery: Delivery) =
        workspace.update { it.copy(deliveries = upsert(it.deliveries, delivery) { row -> row.id }) }
    override fun warranties(): List<Warranty> = workspace.data.value.warranties
    override fun saveWarranty(warranty: Warranty) =
        workspace.update { it.copy(warranties = upsert(it.warranties, warranty) { row -> row.id }) }
    override fun claims(warrantyId: String?): List<WarrantyClaim> =
        workspace.data.value.warrantyClaims.filter { warrantyId == null || it.warrantyId == warrantyId }
    override fun saveClaim(claim: WarrantyClaim) =
        workspace.update { it.copy(warrantyClaims = upsert(it.warrantyClaims, claim) { row -> row.id }) }
    override fun followUps(): List<FollowUpTask> = workspace.data.value.followUps
    override fun saveFollowUp(task: FollowUpTask) =
        workspace.update { it.copy(followUps = upsert(it.followUps, task) { row -> row.id }) }
}

/** In-process [InboxRepository]. */
class LocalInboxRepository(private val workspace: WorkspaceState) : InboxRepository {
    override fun conversations(): List<Conversation> = workspace.data.value.conversations
    override fun findConversation(id: String): Conversation? =
        workspace.data.value.conversations.firstOrNull { it.id == id }
    override fun saveConversation(conversation: Conversation) =
        workspace.update { it.copy(conversations = upsert(it.conversations, conversation) { row -> row.id }) }
    override fun messages(conversationId: String): List<Message> =
        workspace.data.value.messages.filter { it.conversationId == conversationId }
    override fun saveMessage(message: Message) =
        workspace.update { it.copy(messages = upsert(it.messages, message) { row -> row.id }) }
    override fun templates(): List<ReplyTemplate> = workspace.data.value.templates
    override fun saveTemplate(template: ReplyTemplate) =
        workspace.update { it.copy(templates = upsert(it.templates, template) { row -> row.id }) }
    override fun notifications(): List<InboxNotification> = workspace.data.value.notifications
    override fun saveNotification(notification: InboxNotification) =
        workspace.update { it.copy(notifications = upsert(it.notifications, notification) { row -> row.id }) }
    override fun deleteConversation(id: String) =
        workspace.update { bundle ->
            bundle.copy(
                conversations = bundle.conversations.filterNot { it.id == id },
                messages = bundle.messages.filterNot { it.conversationId == id },
            )
        }
}

/** In-process [BillingRepository]. */
class LocalBillingRepository(private val workspace: WorkspaceState) : BillingRepository {
    override fun invoices(): List<Invoice> = workspace.data.value.invoices
    override fun findInvoice(id: String): Invoice? =
        workspace.data.value.invoices.firstOrNull { it.id == id }
    override fun saveInvoice(invoice: Invoice) =
        workspace.update { it.copy(invoices = upsert(it.invoices, invoice) { row -> row.id }) }
    override fun deleteInvoice(id: String) =
        workspace.update { it.copy(invoices = it.invoices.filterNot { row -> row.id == id }) }
}

/** In-process [CatalogRepository]. */
class LocalCatalogRepository(private val workspace: WorkspaceState) : CatalogRepository {
    override fun parts(): List<CatalogPart> = workspace.data.value.catalogParts
    override fun findPart(id: String): CatalogPart? =
        workspace.data.value.catalogParts.firstOrNull { it.id == id }
    override fun savePart(part: CatalogPart) =
        workspace.update { it.copy(catalogParts = upsert(it.catalogParts, part) { row -> row.id }) }
    override fun stocktakeEntries(): List<StocktakeEntry> = workspace.data.value.stocktakeEntries
    override fun saveStocktakeEntry(entry: StocktakeEntry) =
        workspace.update { it.copy(stocktakeEntries = upsert(it.stocktakeEntries, entry) { row -> row.id }) }
    override fun deletePart(id: String) =
        workspace.update { it.copy(catalogParts = it.catalogParts.filterNot { row -> row.id == id }) }
}

/** In-process [CustomerRepository]. */
class LocalCustomerRepository(private val workspace: WorkspaceState) : CustomerRepository {
    override fun all(): List<Customer> = workspace.data.value.customers
    override fun find(id: String): Customer? = workspace.data.value.customers.firstOrNull { it.id == id }
    override fun save(customer: Customer) =
        workspace.update { it.copy(customers = upsert(it.customers, customer) { row -> row.id }) }
    override fun delete(id: String) =
        workspace.update { it.copy(customers = it.customers.filterNot { row -> row.id == id }) }
}

/** In-process [KnowledgeRepository]. */
class LocalKnowledgeRepository(private val workspace: WorkspaceState) : KnowledgeRepository {
    override fun documents(): List<KnowledgeDocument> = workspace.data.value.knowledge
    override fun findDocument(id: String): KnowledgeDocument? =
        workspace.data.value.knowledge.firstOrNull { it.id == id }
    override fun save(document: KnowledgeDocument) =
        workspace.update { it.copy(knowledge = upsert(it.knowledge, document) { row -> row.id }) }
    override fun delete(id: String) =
        workspace.update { it.copy(knowledge = it.knowledge.filterNot { row -> row.id == id }) }
}

/** In-process [MediaRepository]. */
class LocalMediaRepository(private val workspace: WorkspaceState) : MediaRepository {
    override fun photos(): List<PhotoAsset> = workspace.data.value.photos
    override fun photosForJob(jobId: String): List<PhotoAsset> =
        workspace.data.value.photos.filter { it.jobId == jobId }
    override fun savePhoto(photo: PhotoAsset) =
        workspace.update { it.copy(photos = upsert(it.photos, photo) { row -> row.id }) }
    override fun deletePhoto(id: String) =
        workspace.update { it.copy(photos = it.photos.filterNot { row -> row.id == id }) }
    override fun listings(): List<ListingDraft> = workspace.data.value.listingDrafts
    override fun listingsForJob(jobId: String): List<ListingDraft> =
        workspace.data.value.listingDrafts.filter { it.jobId == jobId }
    override fun saveListing(draft: ListingDraft) =
        workspace.update { it.copy(listingDrafts = upsert(it.listingDrafts, draft) { row -> row.id }) }
    override fun deleteListing(id: String) =
        workspace.update { it.copy(listingDrafts = it.listingDrafts.filterNot { row -> row.id == id }) }
}

/** In-process [AgentRepository]. */class LocalAgentRepository(private val workspace: WorkspaceState) : AgentRepository {
    override fun copilotChat(): List<CopilotLine> = workspace.data.value.copilotChat
    override fun saveCopilotChat(lines: List<CopilotLine>) =
        workspace.update { it.copy(copilotChat = lines.takeLast(200)) }
    override fun runs(): List<AgentRun> = workspace.data.value.agentRuns.reversed()
    override fun saveRun(run: AgentRun) =
        workspace.update { it.copy(agentRuns = it.agentRuns + run) }
    override fun proposals(): List<ActionProposal> = workspace.data.value.proposals.reversed()
    override fun findProposal(id: String): ActionProposal? =
        workspace.data.value.proposals.firstOrNull { it.id == id }
    override fun saveProposal(proposal: ActionProposal) =
        workspace.update { it.copy(proposals = upsert(it.proposals, proposal) { row -> row.id }) }
    override fun memory(): List<MemoryFact> = workspace.data.value.memory
    override fun saveMemory(fact: MemoryFact) =
        workspace.update { it.copy(memory = it.memory.filterNot { row -> row.key == fact.key } + fact) }
    override fun deleteMemory(key: String) =
        workspace.update { it.copy(memory = it.memory.filterNot { row -> row.key == key }) }
    override fun memoryCandidates(): List<MemoryCandidate> = workspace.data.value.memoryCandidates
    override fun saveMemoryCandidate(candidate: MemoryCandidate) =
        workspace.update { bundle ->
            bundle.copy(memoryCandidates = bundle.memoryCandidates.filterNot { it.id == candidate.id } + candidate)
        }
    override fun deleteMemoryCandidate(id: String) =
        workspace.update { bundle ->
            bundle.copy(memoryCandidates = bundle.memoryCandidates.filterNot { it.id == id })
        }
    override fun memoryNodes(): List<MemoryNode> = workspace.data.value.memoryNodes
    override fun saveMemoryNode(node: MemoryNode) =
        workspace.update { bundle ->
            bundle.copy(memoryNodes = bundle.memoryNodes.filterNot { it.id == node.id } + node)
        }
    override fun memoryEdges(): List<MemoryEdge> = workspace.data.value.memoryEdges
    override fun saveMemoryEdge(edge: MemoryEdge) =
        workspace.update { bundle ->
            bundle.copy(memoryEdges = bundle.memoryEdges.filterNot { it.id == edge.id } + edge)
        }
    override fun deleteMemoryEdge(id: String) =
        workspace.update { bundle ->
            bundle.copy(memoryEdges = bundle.memoryEdges.filterNot { it.id == id })
        }
    override fun autonomy(): AutonomySettings = workspace.data.value.autonomy
    override fun saveAutonomy(settings: AutonomySettings) =
        workspace.update { it.copy(autonomy = settings) }
}

/** In-process [SniperRepository]. */
class LocalSniperRepository(private val workspace: WorkspaceState) : SniperRepository {
    override fun searches(): List<SniperSearch> = workspace.data.value.sniperSearches
    override fun findSearch(id: String): SniperSearch? =
        workspace.data.value.sniperSearches.firstOrNull { it.id == id }
    override fun saveSearch(search: SniperSearch) =
        workspace.update { it.copy(sniperSearches = upsert(it.sniperSearches, search) { row -> row.id }) }
    override fun deleteSearch(id: String) =
        workspace.update { bundle ->
            bundle.copy(
                sniperSearches = bundle.sniperSearches.filterNot { it.id == id },
                sniperMatches = bundle.sniperMatches.filterNot { it.searchId == id },
            )
        }
    override fun matches(): List<SniperMatch> = workspace.data.value.sniperMatches
    override fun saveMatch(match: SniperMatch) =
        workspace.update { it.copy(sniperMatches = upsert(it.sniperMatches, match) { row -> row.id }) }
    override fun prices(itemId: String?): List<PricePoint> =
        workspace.data.value.pricePoints.filter { itemId == null || it.itemId == itemId }
    override fun savePrice(point: PricePoint) =
        workspace.update { it.copy(pricePoints = it.pricePoints + point) }
    override fun buyLog(): List<BuyLogEntry> = workspace.data.value.buyLog
    override fun saveBuy(entry: BuyLogEntry) =
        workspace.update { it.copy(buyLog = it.buyLog + entry) }
}

/** In-process [AutomationRepository]. */
class LocalAutomationRepository(private val workspace: WorkspaceState) : AutomationRepository {
    override fun settings(): AutomationSettings = workspace.data.value.automation
    override fun saveSettings(settings: AutomationSettings) =
        workspace.update { it.copy(automation = settings) }
    override fun state(): AutomationState = workspace.data.value.automationState
    override fun saveState(state: AutomationState) =
        workspace.update { it.copy(automationState = state) }
}

/** In-process [PromptRepository]. */
class LocalPromptRepository(private val workspace: WorkspaceState) : PromptRepository {
    override fun all(): List<PromptSnippet> = workspace.data.value.prompts
    override fun save(snippet: PromptSnippet) =
        workspace.update { bundle ->
            bundle.copy(prompts = bundle.prompts.filterNot { it.id == snippet.id } + snippet)
        }
    override fun delete(id: String) =
        workspace.update { bundle -> bundle.copy(prompts = bundle.prompts.filterNot { it.id == id }) }
}

/** In-process [SettingsRepository]. */
class LocalSettingsRepository(private val workspace: WorkspaceState) : SettingsRepository {
    override fun slaPolicy(): SlaPolicy = workspace.data.value.slaPolicy
    override fun saveSlaPolicy(policy: SlaPolicy) = workspace.update { it.copy(slaPolicy = policy) }
    override fun filterSettings(): FilterSettings = workspace.data.value.filterSettings
    override fun saveFilterSettings(settings: FilterSettings) =
        workspace.update { it.copy(filterSettings = settings) }
    override fun centerCity(): ParsedCity? = workspace.data.value.centerCity
    override fun saveCenterCity(city: ParsedCity?) = workspace.update { it.copy(centerCity = city) }
}

/** Bundle of every repository interface backed by one workspace. */
class LocalRepositories(
    initial: BackupBundle,
    onPersist: (BackupBundle) -> Unit = {},
) {
    private val workspace = WorkspaceState(initial, onPersist)

    /** Observable workspace used by the UI. */
    val data: StateFlow<BackupBundle> = workspace.data

    val stock: StockRepository = LocalStockRepository(workspace)
    val jobs: JobRepository = LocalJobRepository(workspace)
    val sales: SalesRepository = LocalSalesRepository(workspace)
    val inbox: InboxRepository = LocalInboxRepository(workspace)
    val billing: BillingRepository = LocalBillingRepository(workspace)
    val catalog: CatalogRepository = LocalCatalogRepository(workspace)
    val customers: CustomerRepository = LocalCustomerRepository(workspace)
    val knowledge: KnowledgeRepository = LocalKnowledgeRepository(workspace)
    val media: MediaRepository = LocalMediaRepository(workspace)
    val agent: AgentRepository = LocalAgentRepository(workspace)
    val sniper: SniperRepository = LocalSniperRepository(workspace)
    val settings: SettingsRepository = LocalSettingsRepository(workspace)
    val automation: AutomationRepository = LocalAutomationRepository(workspace)
    val prompts: PromptRepository = LocalPromptRepository(workspace)

    /** Replaces the workspace from a restored backup. */
    fun restore(bundle: BackupBundle) = workspace.replace(bundle)
}
