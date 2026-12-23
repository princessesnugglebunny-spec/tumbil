package com.tumbil.core.agent

import com.tumbil.core.model.ApplianceCategory
import com.tumbil.core.model.ConversationStatus
import com.tumbil.core.model.DealStage
import com.tumbil.core.model.MemoryFact
import com.tumbil.core.model.InvoiceStatus
import com.tumbil.core.model.JobStage
import com.tumbil.core.model.MessageDirection
import com.tumbil.core.model.Money
import com.tumbil.core.model.StockStatus
import com.tumbil.core.rules.BuyerReliabilityRules
import com.tumbil.core.rules.ChatDistillRules
import com.tumbil.core.rules.ListingRules
import com.tumbil.core.rules.MoneyRules
import com.tumbil.core.rules.OfferLadderRules
import com.tumbil.core.rules.StageRules
import com.tumbil.core.service.AgentRepository
import com.tumbil.core.service.CatalogService
import com.tumbil.core.service.DashboardService
import com.tumbil.core.service.DealService
import com.tumbil.core.service.InboxService
import com.tumbil.core.service.InvoiceService
import com.tumbil.core.service.JobService
import com.tumbil.core.service.KnowledgeService
import com.tumbil.core.service.ListingService
import com.tumbil.core.service.MemoryGraphService
import com.tumbil.core.service.PricingService
import com.tumbil.core.service.SalesRepository
import com.tumbil.core.service.SniperService
import com.tumbil.core.service.StockService
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant

/** One callable agent tool. */
data class Tool(
    val name: String,
    val description: String,
    val mutating: Boolean,
    val run: (Map<String, String>) -> String,
)

/** Named registry of agent tools backed by real services. */
class ToolRegistry(private val tools: Map<String, Tool> = emptyMap()) {

    /** Returns every registered tool. */
    fun all(): List<Tool> = tools.values.toList()

    /** Returns the tool named [name], or null. */
    fun get(name: String): Tool? = tools[name]

    /** Runs the tool named [name] with [arguments]. */
    fun execute(name: String, arguments: Map<String, String>): String {
        val tool = tools[name] ?: throw IllegalArgumentException("Unknown tool $name")
        return tool.run(arguments)
    }

    companion object {
        /** Minutes an inbound buyer message may wait before it is flagged. */
        private const val WAITING_MINUTES = 15

        /** Builds the standard CRM tool set over real services. */
        fun standard(services: ToolServices): ToolRegistry {
            val s = services
            val tools = listOf(
                Tool("stock.search", "Find stock by name", mutating = false) { args ->
                    val query = args["q"].orEmpty()
                    s.stock.all()
                        .filter { it.name.contains(query, ignoreCase = true) }
                        .joinToString("\n") { "${it.name} ${it.salePrice?.aud() ?: "no price"}" }
                        .ifEmpty { "No stock found." }
                },
                Tool("stock.price", "Show the price of a stock item", mutating = false) { args ->
                    val item = s.stock.find(args["id"].orEmpty())
                        ?: return@Tool "Unknown stock item."
                    item.salePrice?.aud() ?: "No price set."
                },
                Tool("stock.list", "List all stock with status and price", mutating = false) {
                    s.stock.all()
                        .joinToString("\n") { "${it.name} | ${it.status.label} | ${it.salePrice?.aud() ?: "no price"}" }
                        .ifEmpty { "No stock." }
                },
                Tool("job.margin", "Show the margin of a job", mutating = false) { args ->
                    s.jobs.margin(args["id"].orEmpty()).aud()
                },
                Tool("job.list", "List active jobs with stock and stage", mutating = false) {
                    s.jobs.all()
                        .mapNotNull { job ->
                            s.stock.find(job.stockItemId)?.let { item ->
                                "${item.name} | ${job.stage.label} | ${job.id}"
                            }
                        }
                        .joinToString("\n")
                        .ifEmpty { "No jobs." }
                },
                Tool("deal.list", "List deals with stage and amount", mutating = false) {
                    s.deals.deals()
                        .joinToString("\n") { "${it.buyerName} | ${it.stage.label} | ${it.saleAmount?.aud() ?: "-"}" }
                        .ifEmpty { "No deals." }
                },
                Tool("invoice.bas", "Show the GST total for BAS", mutating = false) {
                    s.invoices.basSummary().totalIncGst.aud()
                },
                Tool("invoice.list", "List invoices", mutating = false) {
                    s.invoices.all()
                        .joinToString("\n") { "${it.number} | ${it.buyerName} | ${it.totalIncGst().aud()} | ${it.status.label}" }
                        .ifEmpty { "No invoices." }
                },
                Tool("inbox.list", "List conversations", mutating = false) {
                    s.inbox.conversations()
                        .joinToString("\n") { "${it.customerName} | ${it.status.label} | ${it.unread} unread" }
                        .ifEmpty { "No conversations." }
                },
                Tool("catalog.list", "List catalogue parts", mutating = false) {
                    s.catalog.parts()
                        .joinToString("\n") { "${it.name} | ${it.stockQty} in stock | ${it.cost.aud()}" }
                        .ifEmpty { "No parts." }
                },
                Tool("knowledge.search", "Search workshop notes", mutating = false) { args ->
                    s.knowledge.search(args["q"].orEmpty())
                        .joinToString("\n") { "${it.documentTitle}: ${it.text.take(120)}" }
                        .ifEmpty { "Nothing in the knowledge base." }
                },
                Tool("sniper.matches", "List current Sniper matches", mutating = false) {
                    s.sniper.matches().take(5)
                        .joinToString("\n") { "${it.title} ${it.price?.aud() ?: ""} (${it.score})" }
                        .ifEmpty { "No matches yet." }
                },
                Tool("dashboard.kpis", "Show the business summary", mutating = false) {
                    val k = s.dashboard.kpis()
                    "Stock ${k.stockValue.aud()} | ${k.activeJobs} active jobs | " +
                        "sold ${k.soldThisMonth} (${k.profitThisMonth.aud()}) | " +
                        "${k.pendingProposals} proposals pending | ${k.unreadInbox} unread"
                },
                Tool("today.brief", "What needs attention now", mutating = false) { args ->
                    // Optional `now` keeps the waiting time deterministic in tests.
                    val now = args["now"]?.let { runCatching { Instant.parse(it) }.getOrNull() }
                        ?: Clock.System.now()
                    val lines = mutableListOf<String>()
                    val k = s.dashboard.kpis()
                    lines += "Stock ${k.stockValue.aud()} | ${k.activeJobs} active jobs | " +
                        "sold ${k.soldThisMonth} (${k.profitThisMonth.aud()})"
                    s.inbox.conversations()
                        .filter { it.status != ConversationStatus.CLOSED && !it.paused }
                        .mapNotNull { conversation ->
                            val last = s.inbox.messages(conversation.id).maxByOrNull { it.at }
                                ?: return@mapNotNull null
                            if (last.direction != MessageDirection.INBOUND) return@mapNotNull null
                            val minutes = (now - last.at).inWholeMinutes
                            if (minutes < WAITING_MINUTES) return@mapNotNull null
                            "Buyer waiting ${minutes}m: ${conversation.customerName}"
                        }
                        .take(5)
                        .forEach { lines += it }
                    val low = s.catalog.lowStock()
                    if (low.isNotEmpty()) {
                        lines += "Low parts: " + low.joinToString(", ") { "${it.name} (${it.stockQty})" }
                    }
                    s.invoices.all()
                        .filter { it.status == InvoiceStatus.ISSUED }
                        .take(5)
                        .forEach { lines += "Unpaid invoice ${it.number}: ${it.buyerName} ${it.totalIncGst().aud()}" }
                    val stages = s.jobs.all()
                        .filter { it.stage != JobStage.SOLD }
                        .groupingBy { it.stage }
                        .eachCount()
                    if (stages.isNotEmpty()) {
                        lines += "Jobs: " + stages.entries.joinToString(" | ") {
                            "${it.value} ${it.key.label.lowercase()}"
                        }
                    }
                    val matches = s.sniper.matches()
                    if (matches.isNotEmpty()) {
                        lines += "${matches.size} Sniper matches, best: ${matches.first().title}"
                    }
                    if (lines.size == 1) lines += "Nothing waiting."
                    lines.joinToString("\n")
                },
                Tool("price.suggest", "Suggest an asking price from comparables", mutating = false) { args ->
                    val suggestion = runCatching { s.pricing.suggestFor(args["id"].orEmpty()) }
                        .getOrElse { return@Tool "Could not price that item: ${it.message}" }
                    "${suggestion.suggested.aud()} (range ${suggestion.low.aud()} to ${suggestion.high.aud()}, " +
                        "${suggestion.confidence.name.lowercase()}) \u2014 ${suggestion.reason}"
                },
                Tool("offer.evaluate", "Suggest a negotiation ladder for a listing", mutating = false) { args ->
                    val item = s.stock.find(args["id"].orEmpty())
                        ?: return@Tool "Unknown stock item."
                    val asking = item.salePrice ?: return@Tool "No asking price set."
                    val ladder = OfferLadderRules.ladder(
                        askingPrice = asking,
                        daysListed = args["days"]?.toIntOrNull() ?: 0,
                        demand = args["demand"]?.toIntOrNull() ?: 0,
                        maxOffer = Money.parse(args["max"].orEmpty()),
                    )
                    "Open ${ladder.opening.aud()} \u00b7 target ${ladder.target.aud()} \u00b7 " +
                        "walk away ${ladder.walkAway.aud()} (${ladder.discountPercent}% off ${asking.aud()})"
                },
                Tool("listing.ready", "Check a listing before it goes live", mutating = false) { args ->
                    runCatching { s.listings.quality(args["jobId"].orEmpty()) }
                        .fold(
                            { quality ->
                                (if (quality.ready) "Ready" else "Not ready") + " (${quality.score})" +
                                    if (quality.issues.isEmpty()) "" else
                                        " - " + quality.issues.joinToString("; ")
                            },
                            { "Could not check: ${it.message}" },
                        )
                },
                Tool("inbox.summarize", "Summarise what a buyer wants", mutating = false) { args ->
                    val conversation = s.inbox.conversations()
                        .firstOrNull { it.id == args["id"].orEmpty() }
                        ?: return@Tool "Unknown conversation."
                    val facts = ChatDistillRules.distill(s.inbox.messages(conversation.id).map { it.body })
                    buildString {
                        append("${conversation.customerName} | ${facts.intent.name.lowercase()}")
                        append(" | confidence ${facts.confidence}%")
                        facts.item?.let { append(" | item $it") }
                        facts.offer?.let { append(" | offer ${it.aud()}") }
                        facts.budget?.let { append(" | budget ${it.aud()}") }
                        facts.suburb?.let { append(" | suburb $it") }
                        facts.pickup?.let { append(" | pickup $it") }
                        if (facts.scamSignals.isNotEmpty()) {
                            append(" | care: " + facts.scamSignals.joinToString(", "))
                        }
                    }
                },
                Tool("listing.copy", "Generate Marketplace listing copy", mutating = false) { args ->
                    val job = s.jobs.find(args["jobId"].orEmpty())
                        ?: return@Tool "Unknown job."
                    val item = s.stock.find(job.stockItemId)
                        ?: return@Tool "Unknown stock item."
                    val content = ListingRules.generate(item, job)
                    "${content.title}\n\n${content.description}"
                },
                Tool("followup.create", "Create a follow-up task", mutating = true) { args ->
                    val task = s.deals.addFollowUp(
                        title = args["title"].orEmpty(),
                        dueAt = Instant.parse(args["dueAt"] ?: error("dueAt is required")),
                        dealId = args["dealId"],
                    )
                    "Created follow-up ${task.id}."
                },
                Tool("deal.create", "Open a deal for a buyer", mutating = true) { args ->
                    val deal = s.deals.create(
                        buyerName = args["buyer"].orEmpty(),
                        category = ApplianceCategory.fromLabel(args["category"].orEmpty()),
                        model = args["model"],
                    )
                    "Opened deal ${deal.id} for ${deal.buyerName}."
                },
                Tool("stock.add", "Take in a new stock item", mutating = true) { args ->
                    val name = args["name"].orEmpty()
                    if (name.isBlank()) return@Tool "A name is required."
                    val item = s.stock.add(
                        name = name,
                        purchaseCost = Money.parse(args["cost"].orEmpty()) ?: Money.ZERO,
                        category = ApplianceCategory.fromLabel(args["category"].orEmpty()),
                        salePrice = Money.parse(args["price"].orEmpty()),
                        serial = args["serial"].orEmpty(),
                    )
                    "Added ${item.name} (${item.id})."
                },
                Tool("stock.setPrice", "Set the asking price of a stock item", mutating = true) { args ->
                    val id = args["id"].orEmpty()
                    val price = Money.parse(args["price"].orEmpty()) ?: return@Tool "Invalid price."
                    if (s.stock.find(id) == null) return@Tool "Unknown stock item."
                    s.stock.setSalePrice(id, price)
                    "Price set to ${price.aud()}."
                },
                Tool("job.advance", "Move a job to its next stage", mutating = true) { args ->
                    val id = args["id"].orEmpty()
                    val job = s.jobs.find(id) ?: return@Tool "Unknown job."
                    val next = StageRules.next(job.stage) ?: return@Tool "Job is already sold."
                    s.jobs.advance(id, next)
                    "Moved to ${next.label}."
                },
                Tool("listing.generate", "Generate a listing draft", mutating = true) { args ->
                    runCatching { s.listings.generate(args["jobId"].orEmpty()) }
                        .fold(
                            { "Draft ${it.id}: ${it.title}" },
                            { "Could not generate: ${it.message}" },
                        )
                },
                Tool("inbox.template", "Add a reply template", mutating = true) { args ->
                    val template = s.inbox.addTemplate(args["name"].orEmpty(), args["body"].orEmpty())
                    "Template ${template.name} saved."
                },
                Tool("job.parts", "List a job's parts, labour and margin", mutating = false) { args ->
                    val job = s.jobs.find(args["id"].orEmpty()) ?: return@Tool "Unknown job."
                    buildString {
                        append("Labour ${job.laborMinutes}m | margin ${s.jobs.margin(job.id).aud()}")
                        if (job.parts.isEmpty()) {
                            append("\nNo parts.")
                        } else {
                            job.parts.forEach { part ->
                                val cost = part.actualCost ?: part.estimatedCost
                                append("\n${part.name} | ${part.status.name.lowercase()} | ${cost.aud()}")
                            }
                        }
                    }
                },
                Tool("invoice.create", "Create a draft invoice for a deal", mutating = true) { args ->
                    runCatching { s.invoices.createForDeal(args["dealId"].orEmpty()) }
                        .fold(
                            { "Draft ${it.number} for ${it.buyerName}: ${it.totalIncGst().aud()}" },
                            { "Could not invoice: ${it.message}" },
                        )
                },
                Tool("invoice.markPaid", "Mark an invoice paid", mutating = true) { args ->
                    runCatching { s.invoices.markPaid(args["id"].orEmpty()) }
                        .fold(
                            { "Invoice ${it.number} marked paid." },
                            { "Could not mark paid: ${it.message}" },
                        )
                },
                Tool("stock.status", "Set a stock item's status", mutating = true) { args ->
                    val wanted = args["status"].orEmpty()
                    val status = StockStatus.entries.firstOrNull {
                        it.label.equals(wanted, ignoreCase = true) || it.name.equals(wanted, ignoreCase = true)
                    } ?: return@Tool "Unknown status. Use: " +
                        StockStatus.entries.joinToString(", ") { it.label }
                    runCatching { s.stock.setStatus(args["id"].orEmpty(), status) }
                        .fold(
                            { "${it.name} is now ${it.status.label}." },
                            { "Could not update: ${it.message}" },
                        )
                },
                Tool("deal.deposit", "Record a deposit on a deal", mutating = true) { args ->
                    val amount = Money.parse(args["amount"].orEmpty()) ?: return@Tool "Invalid amount."
                    runCatching { s.deals.recordDeposit(args["dealId"].orEmpty(), amount) }
                        .fold(
                            { "Deposit ${amount.aud()} recorded for ${it.buyerName}." },
                            { "Could not record deposit: ${it.message}" },
                        )
                },
                Tool("memory.facts", "List what the agent remembers", mutating = false) {
                    val facts = s.memory.memory()
                    val candidates = s.memory.memoryCandidates().size
                    buildString {
                        if (facts.isEmpty()) {
                            append("Nothing remembered.")
                        } else {
                            facts.forEach { append("${it.key}: ${it.value}\n") }
                        }
                        if (candidates > 0) append("$candidates suggested fact(s) waiting for review.")
                    }.trim()
                },
                Tool("memory.add", "Remember a fact", mutating = true) { args ->
                    val key = args["key"].orEmpty().trim()
                    val value = args["value"].orEmpty().trim()
                    if (key.isEmpty() || value.isEmpty()) return@Tool "A key and a value are required."
                    s.memory.saveMemory(MemoryFact(key, value, Clock.System.now()))
                    "Remembered $key."
                },
                Tool("memory.link", "Link two things in memory", mutating = true) { args ->
                    runCatching {
                        s.memoryGraph.remember(
                            args["from"].orEmpty(),
                            args["relation"].orEmpty(),
                            args["to"].orEmpty(),
                        )
                    }.fold(
                        { "${it.fromId} --${it.relation}--> ${it.toId}" },
                        { "Could not link: ${it.message}" },
                    )
                },
                Tool("money.net", "Net profit for a stock item", mutating = false) { args ->
                    val item = s.stock.find(args["id"].orEmpty()) ?: return@Tool "Unknown stock item."
                    val sale = item.salePrice ?: return@Tool "No asking price set."
                    val job = s.jobs.all().firstOrNull { it.stockItemId == item.id }
                    val parts = job?.parts.orEmpty()
                    val labour = job?.laborMinutes ?: 0
                    val net = MoneyRules.margin(sale, item.purchaseCost, parts, labour)
                    "Net ${net.aud()} at ${sale.aud()} " +
                        "(purchase ${item.purchaseCost.aud()}, parts ${MoneyRules.partsCost(parts).aud()}, ${labour}m labour)"
                },
                Tool("buyer.check", "Reliability of a buyer from your history", mutating = false) { args ->
                    val name = args["name"].orEmpty().trim()
                    if (name.isEmpty()) return@Tool "A buyer name is required."
                    val history = s.deals.deals().filter { it.buyerName.equals(name, ignoreCase = true) }
                    val messages = s.inbox.conversations()
                        .filter { it.customerName.equals(name, ignoreCase = true) }
                        .flatMap { s.inbox.messages(it.id) }
                    val reliability = BuyerReliabilityRules.assess(
                        completedDeals = history.count { it.stage == DealStage.SOLD },
                        noShows = history.count {
                            it.stage == DealStage.LOST &&
                                it.lostReason?.contains("no", ignoreCase = true) == true
                        },
                        cancelledDeals = history.count { it.stage == DealStage.LOST },
                        messages = messages.count { it.direction == MessageDirection.INBOUND },
                        replies = messages.count { it.direction == MessageDirection.OUTBOUND },
                    )
                    "$name: ${reliability.score}/100 (${reliability.risk.name.lowercase()})" +
                        if (reliability.reasons.isEmpty()) "" else
                            " \u2014 " + reliability.reasons.joinToString("; ")
                },
                Tool("warranty.list", "List warranties", mutating = false) {
                    s.sales.warranties()
                        .joinToString("\n") {
                            "${it.id.take(8)} | ${it.status.label} | until ${it.warrantyUntil.toString().take(10)}"
                        }
                        .ifEmpty { "No warranties." }
                },
                Tool("catalog.restock", "Add quantity to a catalogue part", mutating = true) { args ->
                    val quantity = args["qty"]?.toIntOrNull() ?: return@Tool "A quantity is required."
                    runCatching { s.catalog.restock(args["id"].orEmpty(), quantity) }
                        .fold(
                            { "${it.name} now ${it.stockQty} in stock." },
                            { "Could not restock: ${it.message}" },
                        )
                },
            )
            // The harness describes itself so the agent can discover what it can do.
            val selfAware = tools + Tool("agent.tools", "List the tools you can call", mutating = false) {
                tools.joinToString("\n") { tool ->
                    "${tool.name} - ${tool.description}" + if (tool.mutating) " (needs approval)" else ""
                }
            }
            return ToolRegistry(selfAware.associateBy { it.name })
        }
    }
}

/** Services the standard tool set can use. */
data class ToolServices(
    val stock: StockService,
    val jobs: JobService,
    val deals: DealService,
    val invoices: InvoiceService,
    val knowledge: KnowledgeService,
    val sniper: SniperService,
    val catalog: CatalogService,
    val inbox: InboxService,
    val listings: ListingService,
    val dashboard: DashboardService,
    val pricing: PricingService,
    val memory: AgentRepository,
    val memoryGraph: MemoryGraphService,
    val sales: SalesRepository,
)
