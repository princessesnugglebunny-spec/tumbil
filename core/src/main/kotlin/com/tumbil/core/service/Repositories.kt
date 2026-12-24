package com.tumbil.core.service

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

/** Persistence boundary for stock items. */
interface StockRepository {
    /** Returns every stock item. */
    fun all(): List<StockItem>

    /** Returns the item with [id], or null. */
    fun find(id: String): StockItem?

    /** Inserts or replaces [item]. */
    fun save(item: StockItem)

    /** Removes the item with [id]. */
    fun delete(id: String)
}

/** Persistence boundary for refurbishment jobs. */
interface JobRepository {
    /** Returns every job. */
    fun all(): List<Job>

    /** Returns the job with [id], or null. */
    fun find(id: String): Job?

    /** Returns the job tracking [stockItemId], or null. */
    fun findByStock(stockItemId: String): Job?

    /** Inserts or replaces [job]. */
    fun save(job: Job)

    /** Removes the job with [id]. */
    fun delete(id: String)
}

/** Persistence boundary for deals, deliveries, warranties and follow-ups. */
interface SalesRepository {
    /** Returns every deal. */
    fun deals(): List<Deal>

    /** Returns the deal with [id], or null. */
    fun findDeal(id: String): Deal?

    /** Inserts or replaces [deal]. */
    fun saveDeal(deal: Deal)

    /** Removes a deal and its deliveries. */
    fun deleteDeal(id: String)

    /** Returns deliveries, optionally only those of [dealId]. */
    fun deliveries(dealId: String? = null): List<Delivery>

    /** Returns the delivery with [id], or null. */
    fun findDelivery(id: String): Delivery?

    /** Inserts or replaces [delivery]. */
    fun saveDelivery(delivery: Delivery)

    /** Returns every warranty. */
    fun warranties(): List<Warranty>

    /** Inserts or replaces [warranty]. */
    fun saveWarranty(warranty: Warranty)

    /** Returns claims, optionally only those of [warrantyId]. */
    fun claims(warrantyId: String? = null): List<WarrantyClaim>

    /** Inserts or replaces [claim]. */
    fun saveClaim(claim: WarrantyClaim)

    /** Returns every follow-up task. */
    fun followUps(): List<FollowUpTask>

    /** Inserts or replaces [task]. */
    fun saveFollowUp(task: FollowUpTask)
}

/** Persistence boundary for local inbox data. */
interface InboxRepository {
    /** Returns every conversation. */
    fun conversations(): List<Conversation>

    /** Returns the conversation with [id], or null. */
    fun findConversation(id: String): Conversation?

    /** Inserts or replaces [conversation]. */
    fun saveConversation(conversation: Conversation)

    /** Returns the messages of [conversationId] oldest first. */
    fun messages(conversationId: String): List<Message>

    /** Appends or replaces [message]. */
    fun saveMessage(message: Message)

    /** Returns every reply template. */
    fun templates(): List<ReplyTemplate>

    /** Inserts or replaces [template]. */
    fun saveTemplate(template: ReplyTemplate)

    /** Returns every notification. */
    fun notifications(): List<InboxNotification>

    /** Inserts or replaces [notification]. */
    fun saveNotification(notification: InboxNotification)

    /** Removes a conversation and its messages. */
    fun deleteConversation(id: String)
}

/** Persistence boundary for invoices. */
interface BillingRepository {
    /** Returns every invoice. */
    fun invoices(): List<Invoice>

    /** Returns the invoice with [id], or null. */
    fun findInvoice(id: String): Invoice?

    /** Inserts or replaces [invoice]. */
    fun saveInvoice(invoice: Invoice)

    /** Removes the invoice with [id]. */
    fun deleteInvoice(id: String)
}

/** Persistence boundary for the parts catalogue and stocktake entries. */
interface CatalogRepository {
    /** Returns every catalogue part. */
    fun parts(): List<CatalogPart>

    /** Returns the part with [id], or null. */
    fun findPart(id: String): CatalogPart?

    /** Inserts or replaces [part]. */
    fun savePart(part: CatalogPart)

    /** Returns every stocktake entry. */
    fun stocktakeEntries(): List<StocktakeEntry>

    /** Appends or replaces [entry]. */
    fun saveStocktakeEntry(entry: StocktakeEntry)

    /** Removes the part with [id]. */
    fun deletePart(id: String)
}

/** Persistence boundary for customers. */
interface CustomerRepository {
    /** Returns every customer. */
    fun all(): List<Customer>

    /** Returns the customer with [id], or null. */
    fun find(id: String): Customer?

    /** Inserts or replaces [customer]. */
    fun save(customer: Customer)

    /** Removes the customer with [id]. */
    fun delete(id: String)
}

/** Persistence boundary for knowledge documents. */
interface KnowledgeRepository {
    /** Returns every document. */
    fun documents(): List<KnowledgeDocument>

    /** Returns the document with [id], or null. */
    fun findDocument(id: String): KnowledgeDocument?

    /** Inserts or replaces [document]. */
    fun save(document: KnowledgeDocument)

    /** Removes the document with [id]. */
    fun delete(id: String)
}

/** Persistence boundary for agent runs, proposals, memory and autonomy. */
interface AgentRepository {
    /** Returns the persistent Copilot conversation, oldest first. */
    fun copilotChat(): List<CopilotLine>

    /** Replaces the persistent Copilot conversation. */
    fun saveCopilotChat(lines: List<CopilotLine>)

    /** Returns every run, newest first. */
    fun runs(): List<AgentRun>

    /** Appends or replaces [run]. */
    fun saveRun(run: AgentRun)

    /** Returns every proposal, newest first. */
    fun proposals(): List<ActionProposal>

    /** Returns the proposal with [id], or null. */
    fun findProposal(id: String): ActionProposal?

    /** Inserts or replaces [proposal]. */
    fun saveProposal(proposal: ActionProposal)

    /** Returns every remembered fact. */
    fun memory(): List<MemoryFact>

    /** Inserts or replaces [fact]. */
    fun saveMemory(fact: MemoryFact)

    /** Removes the fact with [key]. */
    fun deleteMemory(key: String)

    /** Returns facts waiting for review. */
    fun memoryCandidates(): List<MemoryCandidate>

    /** Inserts or replaces [candidate]. */
    fun saveMemoryCandidate(candidate: MemoryCandidate)

    /** Removes the candidate with [id]. */
    fun deleteMemoryCandidate(id: String)

    /** Returns every memory-graph node. */
    fun memoryNodes(): List<MemoryNode>

    /** Inserts or replaces [node]. */
    fun saveMemoryNode(node: MemoryNode)

    /** Returns every memory-graph edge. */
    fun memoryEdges(): List<MemoryEdge>

    /** Inserts or replaces [edge]. */
    fun saveMemoryEdge(edge: MemoryEdge)

    /** Removes the edge with [id]. */
    fun deleteMemoryEdge(id: String)

    /** Returns the autonomy switches. */
    fun autonomy(): AutonomySettings

    /** Persists the autonomy switches. */
    fun saveAutonomy(settings: AutonomySettings)
}

/** Persistence boundary for Sniper searches, matches, prices and buys. */
interface SniperRepository {
    /** Returns every saved search. */
    fun searches(): List<SniperSearch>

    /** Returns the search with [id], or null. */
    fun findSearch(id: String): SniperSearch?

    /** Inserts or replaces [search]. */
    fun saveSearch(search: SniperSearch)

    /** Removes a saved search and its matches. */
    fun deleteSearch(id: String)

    /** Returns every match, newest first. */
    fun matches(): List<SniperMatch>

    /** Inserts or replaces [match]. */
    fun saveMatch(match: SniperMatch)

    /** Returns price points, optionally only those of [itemId]. */
    fun prices(itemId: String? = null): List<PricePoint>

    /** Appends [point]. */
    fun savePrice(point: PricePoint)

    /** Returns every buy-log entry. */
    fun buyLog(): List<BuyLogEntry>

    /** Appends [entry]. */
    fun saveBuy(entry: BuyLogEntry)
}


/** Persistence boundary for QA photos and listing drafts. */
interface MediaRepository {
    /** Returns every photo. */
    fun photos(): List<PhotoAsset>

    /** Returns the photos of [jobId]. */
    fun photosForJob(jobId: String): List<PhotoAsset>

    /** Inserts or replaces [photo]. */
    fun savePhoto(photo: PhotoAsset)

    /** Removes the photo with [id]. */
    fun deletePhoto(id: String)

    /** Returns every listing draft. */
    fun listings(): List<ListingDraft>

    /** Returns the drafts of [jobId]. */
    fun listingsForJob(jobId: String): List<ListingDraft>

    /** Inserts or replaces [draft]. */
    fun saveListing(draft: ListingDraft)

    /** Removes the listing draft with [id]. */
    fun deleteListing(id: String)
}

/** Persistence boundary for the Copilot prompt library. */
interface PromptRepository {
    /** Returns every snippet. */
    fun all(): List<PromptSnippet>

    /** Inserts or replaces [snippet]. */
    fun save(snippet: PromptSnippet)

    /** Removes the snippet with [id]. */
    fun delete(id: String)
}

/** Persistence boundary for automation settings and dedupe state. */
interface AutomationRepository {
    /** Returns which rules are enabled. */
    fun settings(): AutomationSettings

    /** Persists the enabled rules. */
    fun saveSettings(settings: AutomationSettings)

    /** Returns when each rule last fired per subject. */
    fun state(): AutomationState

    /** Persists the dedupe state. */
    fun saveState(state: AutomationState)
}

/** Persistence boundary for operator settings used by the core. */
interface SettingsRepository {
    /** Returns the inbox SLA policy. */
    fun slaPolicy(): SlaPolicy

    /** Persists [policy]. */
    fun saveSlaPolicy(policy: SlaPolicy)

    /** Returns the Marketplace filter settings. */
    fun filterSettings(): FilterSettings

    /** Persists [settings]. */
    fun saveFilterSettings(settings: FilterSettings)

    /** Returns the operator's centre city for distance filtering. */
    fun centerCity(): ParsedCity?

    /** Persists [city] as the operator's centre. */
    fun saveCenterCity(city: ParsedCity?)
}
