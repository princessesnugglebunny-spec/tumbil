package com.tumbil.core.fakes

import com.tumbil.core.model.ActionProposal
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

/** Tiny map-backed table used by every in-memory repository fake. */
class MemoryTable<T, K>(private val idOf: (T) -> K) {
    private val items = LinkedHashMap<K, T>()

    /** Returns every row in insertion order. */
    fun values(): List<T> = items.values.toList()

    /** Returns the row with [id], or null. */
    fun find(id: K): T? = items[id]

    /** Inserts or replaces [value]. */
    fun put(value: T) {
        items[idOf(value)] = value
    }

    /** Removes and returns the row with [id]. */
    fun remove(id: K): T? = items.remove(id)
}

/** In-memory [StockRepository]. */
class MemoryStockRepository : StockRepository {
    private val table = MemoryTable<StockItem, String> { it.id }
    override fun all(): List<StockItem> = table.values()
    override fun find(id: String): StockItem? = table.find(id)
    override fun save(item: StockItem) = table.put(item)
    override fun delete(id: String) {
        table.remove(id)
    }
}

/** In-memory [JobRepository]. */
class MemoryJobRepository : JobRepository {
    private val table = MemoryTable<Job, String> { it.id }
    override fun all(): List<Job> = table.values()
    override fun find(id: String): Job? = table.find(id)
    override fun findByStock(stockItemId: String): Job? = table.values().firstOrNull { it.stockItemId == stockItemId }
    override fun save(job: Job) = table.put(job)
    override fun delete(id: String) {
        table.remove(id)
    }
}

/** In-memory [SalesRepository]. */
class MemorySalesRepository : SalesRepository {
    private val deals = MemoryTable<Deal, String> { it.id }
    private val deliveries = MemoryTable<Delivery, String> { it.id }
    private val warranties = MemoryTable<Warranty, String> { it.id }
    private val claims = MemoryTable<WarrantyClaim, String> { it.id }
    private val followUps = MemoryTable<FollowUpTask, String> { it.id }
    override fun deals(): List<Deal> = deals.values()
    override fun findDeal(id: String): Deal? = deals.find(id)
    override fun saveDeal(deal: Deal) = deals.put(deal)
    override fun deleteDeal(id: String) {
        deals.remove(id)
        deliveries.values().filter { it.dealId == id }.forEach { deliveries.remove(it.id) }
    }
    override fun deliveries(dealId: String?): List<Delivery> =
        deliveries.values().filter { dealId == null || it.dealId == dealId }
    override fun findDelivery(id: String): Delivery? = deliveries.find(id)
    override fun saveDelivery(delivery: Delivery) = deliveries.put(delivery)
    override fun warranties(): List<Warranty> = warranties.values()
    override fun saveWarranty(warranty: Warranty) = warranties.put(warranty)
    override fun claims(warrantyId: String?): List<WarrantyClaim> =
        claims.values().filter { warrantyId == null || it.warrantyId == warrantyId }
    override fun saveClaim(claim: WarrantyClaim) = claims.put(claim)
    override fun followUps(): List<FollowUpTask> = followUps.values()
    override fun saveFollowUp(task: FollowUpTask) = followUps.put(task)
}

/** In-memory [InboxRepository]. */
class MemoryInboxRepository : InboxRepository {
    private val conversations = MemoryTable<Conversation, String> { it.id }
    private val messages = MemoryTable<Message, String> { it.id }
    private val templates = MemoryTable<ReplyTemplate, String> { it.id }
    private val notifications = MemoryTable<InboxNotification, String> { it.id }
    override fun conversations(): List<Conversation> = conversations.values()
    override fun findConversation(id: String): Conversation? = conversations.find(id)
    override fun saveConversation(conversation: Conversation) = conversations.put(conversation)
    override fun messages(conversationId: String): List<Message> =
        messages.values().filter { it.conversationId == conversationId }
    override fun saveMessage(message: Message) = messages.put(message)
    override fun templates(): List<ReplyTemplate> = templates.values()
    override fun saveTemplate(template: ReplyTemplate) = templates.put(template)
    override fun notifications(): List<InboxNotification> = notifications.values()
    override fun saveNotification(notification: InboxNotification) = notifications.put(notification)
    override fun deleteConversation(id: String) {
        conversations.remove(id)
        messages.values().filter { it.conversationId == id }.forEach { messages.remove(it.id) }
    }
}

/** In-memory [BillingRepository]. */
class MemoryBillingRepository : BillingRepository {
    private val table = MemoryTable<Invoice, String> { it.id }
    override fun invoices(): List<Invoice> = table.values()
    override fun findInvoice(id: String): Invoice? = table.find(id)
    override fun saveInvoice(invoice: Invoice) = table.put(invoice)
    override fun deleteInvoice(id: String) {
        table.remove(id)
    }
}

/** In-memory [CatalogRepository]. */
class MemoryCatalogRepository : CatalogRepository {
    private val parts = MemoryTable<CatalogPart, String> { it.id }
    private val stocktake = MemoryTable<StocktakeEntry, String> { it.id }
    override fun parts(): List<CatalogPart> = parts.values()
    override fun findPart(id: String): CatalogPart? = parts.find(id)
    override fun savePart(part: CatalogPart) = parts.put(part)
    override fun stocktakeEntries(): List<StocktakeEntry> = stocktake.values()
    override fun saveStocktakeEntry(entry: StocktakeEntry) = stocktake.put(entry)
    override fun deletePart(id: String) {
        parts.remove(id)
    }
}

/** In-memory [CustomerRepository]. */
class MemoryCustomerRepository : CustomerRepository {
    private val table = MemoryTable<Customer, String> { it.id }
    override fun all(): List<Customer> = table.values()
    override fun find(id: String): Customer? = table.find(id)
    override fun save(customer: Customer) = table.put(customer)
    override fun delete(id: String) {
        table.remove(id)
    }
}

/** In-memory [MediaRepository]. */
class MemoryMediaRepository : MediaRepository {
    private val photos = MemoryTable<PhotoAsset, String> { it.id }
    private val listings = MemoryTable<ListingDraft, String> { it.id }
    override fun photos(): List<PhotoAsset> = photos.values()
    override fun photosForJob(jobId: String): List<PhotoAsset> = photos.values().filter { it.jobId == jobId }
    override fun savePhoto(photo: PhotoAsset) = photos.put(photo)
    override fun deletePhoto(id: String) {
        photos.remove(id)
    }
    override fun listings(): List<ListingDraft> = listings.values()
    override fun listingsForJob(jobId: String): List<ListingDraft> = listings.values().filter { it.jobId == jobId }
    override fun saveListing(draft: ListingDraft) = listings.put(draft)
    override fun deleteListing(id: String) {
        listings.remove(id)
    }
}

/** In-memory [KnowledgeRepository]. */
class MemoryKnowledgeRepository : KnowledgeRepository {
    private val table = MemoryTable<KnowledgeDocument, String> { it.id }
    override fun documents(): List<KnowledgeDocument> = table.values()
    override fun findDocument(id: String): KnowledgeDocument? = table.find(id)
    override fun save(document: KnowledgeDocument) = table.put(document)
    override fun delete(id: String) {
        table.remove(id)
    }
}

/** In-memory [AgentRepository]. */
class MemoryAgentRepository : AgentRepository {
    private val runs = MemoryTable<AgentRun, String> { it.id }
    private val proposals = MemoryTable<ActionProposal, String> { it.id }
    private val memory = MemoryTable<MemoryFact, String> { it.key }
    private val candidates = MemoryTable<MemoryCandidate, String> { it.id }
    private val nodes = MemoryTable<MemoryNode, String> { it.id }
    private val edges = MemoryTable<MemoryEdge, String> { it.id }
    private var autonomy = AutonomySettings()
    private var chat: List<CopilotLine> = emptyList()
    override fun copilotChat(): List<CopilotLine> = chat
    override fun saveCopilotChat(lines: List<CopilotLine>) { chat = lines }
    override fun runs(): List<AgentRun> = runs.values()
    override fun saveRun(run: AgentRun) = runs.put(run)
    override fun proposals(): List<ActionProposal> = proposals.values()
    override fun findProposal(id: String): ActionProposal? = proposals.find(id)
    override fun saveProposal(proposal: ActionProposal) = proposals.put(proposal)
    override fun memory(): List<MemoryFact> = memory.values()
    override fun saveMemory(fact: MemoryFact) = memory.put(fact)
    override fun deleteMemory(key: String) {
        memory.remove(key)
    }
    override fun memoryCandidates(): List<MemoryCandidate> = candidates.values()
    override fun saveMemoryCandidate(candidate: MemoryCandidate) = candidates.put(candidate)
    override fun deleteMemoryCandidate(id: String) {
        candidates.remove(id)
    }
    override fun memoryNodes(): List<MemoryNode> = nodes.values()
    override fun saveMemoryNode(node: MemoryNode) = nodes.put(node)
    override fun memoryEdges(): List<MemoryEdge> = edges.values()
    override fun saveMemoryEdge(edge: MemoryEdge) = edges.put(edge)
    override fun deleteMemoryEdge(id: String) {
        edges.remove(id)
    }
    override fun autonomy(): AutonomySettings = autonomy
    override fun saveAutonomy(settings: AutonomySettings) {
        autonomy = settings
    }
}

/** In-memory [SniperRepository]. */
class MemorySniperRepository : SniperRepository {
    private val searches = MemoryTable<SniperSearch, String> { it.id }
    private val matches = MemoryTable<SniperMatch, String> { it.id }
    private val prices = mutableListOf<PricePoint>()
    private val buys = mutableListOf<BuyLogEntry>()
    override fun searches(): List<SniperSearch> = searches.values()
    override fun findSearch(id: String): SniperSearch? = searches.find(id)
    override fun saveSearch(search: SniperSearch) = searches.put(search)
    override fun deleteSearch(id: String) {
        searches.remove(id)
        matches.values().filter { it.searchId == id }.forEach { matches.remove(it.id) }
    }
    override fun matches(): List<SniperMatch> = matches.values()
    override fun saveMatch(match: SniperMatch) = matches.put(match)
    override fun prices(itemId: String?): List<PricePoint> =
        prices.filter { itemId == null || it.itemId == itemId }
    override fun savePrice(point: PricePoint) {
        prices += point
    }
    override fun buyLog(): List<BuyLogEntry> = buys.toList()
    override fun saveBuy(entry: BuyLogEntry) {
        buys += entry
    }
}

/** In-memory [PromptRepository]. */
class MemoryPromptRepository : PromptRepository {
    private val table = MemoryTable<PromptSnippet, String> { it.id }
    override fun all(): List<PromptSnippet> = table.values()
    override fun save(snippet: PromptSnippet) = table.put(snippet)
    override fun delete(id: String) {
        table.remove(id)
    }
}

/** In-memory [SettingsRepository] with mutable fields for tests. */
class MemorySettingsRepository : SettingsRepository {
    private var sla = SlaPolicy()
    private var filters = FilterSettings()
    private var center: ParsedCity? = null
    override fun slaPolicy(): SlaPolicy = sla
    override fun saveSlaPolicy(policy: SlaPolicy) {
        sla = policy
    }
    override fun filterSettings(): FilterSettings = filters
    override fun saveFilterSettings(settings: FilterSettings) {
        filters = settings
    }
    override fun centerCity(): ParsedCity? = center
    override fun saveCenterCity(city: ParsedCity?) {
        center = city
    }
}
