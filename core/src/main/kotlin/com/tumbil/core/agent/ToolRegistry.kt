package com.tumbil.core.agent

import com.tumbil.core.model.ApplianceCategory
import com.tumbil.core.rules.ListingRules
import com.tumbil.core.service.DealService
import com.tumbil.core.service.InvoiceService
import com.tumbil.core.service.JobService
import com.tumbil.core.service.KnowledgeService
import com.tumbil.core.service.SniperService
import com.tumbil.core.service.StockService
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
        /** Builds the standard CRM tool set over real services. */
        fun standard(
            stock: StockService,
            jobs: JobService,
            invoices: InvoiceService,
            knowledge: KnowledgeService,
            sniper: SniperService,
            deals: DealService,
        ): ToolRegistry {
            val tools = listOf(
                Tool("stock.search", "Find stock by name", mutating = false) { args ->
                    val query = args["q"].orEmpty()
                    stock.all()
                        .filter { it.name.contains(query, ignoreCase = true) }
                        .joinToString("\n") { "${it.name} ${it.salePrice?.aud() ?: "no price"}" }
                        .ifEmpty { "No stock found." }
                },
                Tool("stock.price", "Show the price of a stock item", mutating = false) { args ->
                    val item = stock.find(args["id"].orEmpty())
                        ?: return@Tool "Unknown stock item."
                    item.salePrice?.aud() ?: "No price set."
                },
                Tool("job.margin", "Show the margin of a job", mutating = false) { args ->
                    jobs.margin(args["id"].orEmpty()).aud()
                },
                Tool("invoice.bas", "Show the GST total for BAS", mutating = false) {
                    invoices.basSummary().totalIncGst.aud()
                },
                Tool("knowledge.search", "Search workshop notes", mutating = false) { args ->
                    knowledge.search(args["q"].orEmpty())
                        .joinToString("\n") { "${it.documentTitle}: ${it.text.take(120)}" }
                        .ifEmpty { "Nothing in the knowledge base." }
                },
                Tool("sniper.matches", "List current Sniper matches", mutating = false) {
                    sniper.matches().take(5)
                        .joinToString("\n") { "${it.title} ${it.price?.aud() ?: ""} (${it.score})" }
                        .ifEmpty { "No matches yet." }
                },
                Tool("listing.copy", "Generate Marketplace listing copy", mutating = false) { args ->
                    val job = jobs.find(args["jobId"].orEmpty())
                        ?: return@Tool "Unknown job."
                    val item = stock.find(job.stockItemId)
                        ?: return@Tool "Unknown stock item."
                    val content = ListingRules.generate(item, job)
                    "${content.title}\n\n${content.description}"
                },
                Tool("followup.create", "Create a follow-up task", mutating = true) { args ->
                    val task = deals.addFollowUp(
                        title = args["title"].orEmpty(),
                        dueAt = Instant.parse(args["dueAt"] ?: error("dueAt is required")),
                        dealId = args["dealId"],
                    )
                    "Created follow-up ${task.id}."
                },
                Tool("deal.create", "Open a deal for a buyer", mutating = true) { args ->
                    val deal = deals.create(
                        buyerName = args["buyer"].orEmpty(),
                        category = ApplianceCategory.fromLabel(args["category"].orEmpty()),
                        model = args["model"],
                    )
                    "Opened deal ${deal.id} for ${deal.buyerName}."
                },
            )
            return ToolRegistry(tools.associateBy { it.name })
        }
    }
}
