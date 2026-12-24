package com.tumbil.core.backup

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
import com.tumbil.core.model.ListingDraft
import com.tumbil.core.model.Job
import com.tumbil.core.model.KnowledgeDocument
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
import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** A full portable snapshot of the local database and settings. */
@Serializable
data class BackupBundle(
    val version: Int = 1,
    val exportedAt: Instant,
    val stock: List<StockItem> = emptyList(),
    val jobs: List<Job> = emptyList(),
    val deals: List<Deal> = emptyList(),
    val deliveries: List<Delivery> = emptyList(),
    val warranties: List<Warranty> = emptyList(),
    val warrantyClaims: List<WarrantyClaim> = emptyList(),
    val followUps: List<FollowUpTask> = emptyList(),
    val conversations: List<Conversation> = emptyList(),
    val messages: List<Message> = emptyList(),
    val templates: List<ReplyTemplate> = emptyList(),
    val prompts: List<PromptSnippet> = emptyList(),
    val notifications: List<InboxNotification> = emptyList(),
    val invoices: List<Invoice> = emptyList(),
    val photos: List<PhotoAsset> = emptyList(),
    val listingDrafts: List<ListingDraft> = emptyList(),
    val catalogParts: List<CatalogPart> = emptyList(),
    val stocktakeEntries: List<StocktakeEntry> = emptyList(),
    val customers: List<Customer> = emptyList(),
    val knowledge: List<KnowledgeDocument> = emptyList(),
    val agentRuns: List<AgentRun> = emptyList(),
    val copilotChat: List<CopilotLine> = emptyList(),
    val proposals: List<ActionProposal> = emptyList(),
    val memory: List<MemoryFact> = emptyList(),
    val memoryCandidates: List<MemoryCandidate> = emptyList(),
    val memoryNodes: List<MemoryNode> = emptyList(),
    val memoryEdges: List<MemoryEdge> = emptyList(),
    val sniperSearches: List<SniperSearch> = emptyList(),
    val sniperMatches: List<SniperMatch> = emptyList(),
    val pricePoints: List<PricePoint> = emptyList(),
    val buyLog: List<BuyLogEntry> = emptyList(),
    val autonomy: AutonomySettings = AutonomySettings(),
    val automation: AutomationSettings = AutomationSettings(),
    val automationState: AutomationState = AutomationState(),
    val slaPolicy: SlaPolicy = SlaPolicy(),
    val filterSettings: FilterSettings = FilterSettings(),
    val centerCity: ParsedCity? = null,
)

/** Reads and writes the persistent stores for backup. */
interface BackupGateway {
    /** Captures the current database as a bundle. */
    fun snapshot(): BackupBundle

    /** Replaces the database with [bundle]. */
    fun restore(bundle: BackupBundle)
}

/** Encodes and restores JSON backups through a [BackupGateway]. */
class BackupService(private val gateway: BackupGateway) {

    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    /** Returns the current database as pretty-printed JSON. */
    fun exportJson(): String =
        json.encodeToString(BackupBundle.serializer(), gateway.snapshot())

    /** Restores a JSON backup and returns the decoded bundle. */
    fun importJson(text: String): BackupBundle {
        val bundle = json.decodeFromString(BackupBundle.serializer(), text)
        gateway.restore(bundle)
        return bundle
    }
}
