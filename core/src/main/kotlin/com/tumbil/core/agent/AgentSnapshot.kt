package com.tumbil.core.agent

import com.tumbil.core.backup.BackupBundle
import com.tumbil.core.model.DealStage
import com.tumbil.core.model.JobStage
import com.tumbil.core.model.KnowledgeHit
import com.tumbil.core.model.MemoryFact
import com.tumbil.core.model.Money
import com.tumbil.core.rules.MoneyRules
import com.tumbil.core.service.DashboardKpis

/**
 * Builds a compact, token-bounded description of the workspace for an LLM.
 *
 * Pure and read-only: it takes a snapshot of the data plus the current screen
 * context and returns plain text. Nothing is written and no tool is called.
 */
object AgentSnapshot {

    /** Hard cap so a phone model never gets a wall of text. */
    const val MAX_LENGTH: Int = 3000

    /**
     * Describes the workspace.
     *
     * [knowledge] are search hits for the question, [marketplaceUrl] and
     * [marketplaceText] the page if the operator is browsing Facebook, and
     * [limit] bounds each list.
     */
    fun build(
        data: BackupBundle,
        kpis: DashboardKpis,
        knowledge: List<KnowledgeHit> = emptyList(),
        memory: List<MemoryFact> = emptyList(),
        links: List<String> = emptyList(),
        marketplaceUrl: String? = null,
        marketplaceText: String? = null,
        limit: Int = 8,
    ): String {
        require(limit > 0) { "Limit must be positive" }
        val sections = mutableListOf<String>()
        sections += "KPIs: stock ${kpis.activeStock} (${kpis.stockValue.aud()}), " +
            "jobs ${kpis.activeJobs} active, listed ${kpis.listedItems}, " +
            "sold this month ${kpis.soldThisMonth} (${kpis.profitThisMonth.aud()} profit), " +
            "low parts ${kpis.lowParts}, open deals ${kpis.openDeals}, " +
            "deliveries ${kpis.pendingDeliveries}, unread ${kpis.unreadInbox}, " +
            "proposals ${kpis.pendingProposals}."

        val stockById = data.stock.associateBy { it.id }
        if (data.stock.isNotEmpty()) {
            sections += "STOCK:\n" + data.stock
                .sortedByDescending { it.createdAt }
                .take(limit)
                .joinToString("\n") {
                    "- ${it.name} | ${it.category.label} | ${it.status.label} | " +
                        "${it.salePrice?.aud() ?: "no price"} | ${it.location.ifBlank { "no bay" }}"
                }
        }

        val activeJobs = data.jobs.filter { it.stage != JobStage.SOLD }.sortedByDescending { it.updatedAt }
        if (activeJobs.isNotEmpty()) {
            sections += "JOBS:\n" + activeJobs.take(limit).joinToString("\n") { job ->
                val item = stockById[job.stockItemId]
                val margin = item?.let {
                    MoneyRules.margin(it.salePrice ?: Money.ZERO, it.purchaseCost, job.parts, job.laborMinutes)
                }
                "- ${item?.name ?: job.stockItemId} | ${job.stage.label} | " +
                    "${margin?.aud() ?: "no margin"} | ${job.passedChecks()}/${job.checklist.size} checks"
            }
        }

        val openDeals = data.deals.filter { it.stage != DealStage.SOLD && it.stage != DealStage.LOST }.take(limit)
        if (openDeals.isNotEmpty()) {
            sections += "DEALS:\n" + openDeals.joinToString("\n") {
                "- ${it.buyerName} | ${it.stage.label} | deposit ${it.deposit?.aud() ?: "none"} | " +
                    "${it.wantedCategory.label}${it.wantedModel?.let { model -> " $model" }.orEmpty()}"
            }
        }

        val conversations = data.conversations.sortedByDescending { it.lastMessageAt }.take(limit)
        if (conversations.isNotEmpty()) {
            sections += "INBOX:\n" + conversations.joinToString("\n") { conversation ->
                val last = data.messages
                    .filter { it.conversationId == conversation.id }
                    .maxByOrNull { it.at }
                "- ${conversation.customerName} | ${conversation.status.label} | " +
                    "${conversation.unread} unread | ${last?.body?.take(80) ?: "no messages"}"
            }
        }

        if (data.invoices.isNotEmpty()) {
            sections += "INVOICES:\n" + data.invoices
                .sortedByDescending { it.issuedAt?.toEpochMilliseconds() ?: Long.MIN_VALUE }
                .take(5)
                .joinToString("\n") {
                    "- ${it.number} | ${it.buyerName} | ${it.totalIncGst().aud()} | ${it.status.label}"
                }
        }

        val lowParts = data.catalogParts.filter { it.isLowStock() }
        if (lowParts.isNotEmpty()) {
            sections += "LOW PARTS: " + lowParts.joinToString(", ") { "${it.name} (${it.stockQty})" }
        }

        val matches = data.sniperMatches.filter { !it.dismissed }.take(5)
        if (matches.isNotEmpty()) {
            sections += "SNIPER:\n" + matches.joinToString("\n") {
                "- ${it.title} | ${it.price?.aud() ?: "no price"} | score ${it.score}"
            }
        }

        if (knowledge.isNotEmpty()) {
            sections += "KNOWLEDGE:\n" + knowledge.joinToString("\n") {
                "- ${it.documentTitle}: ${it.text.take(160)}"
            }
        }

        if (links.isNotEmpty()) {
            sections += "LINKS:\n" + links.take(8).joinToString("\n") { "- $it" }
        }

        if (memory.isNotEmpty()) {
            sections += "MEMORY:\n" + memory.take(10).joinToString("\n") { "- ${it.key}: ${it.value}" }
        }

        if (!marketplaceUrl.isNullOrBlank()) {
            sections += buildString {
                append("MARKETPLACE PAGE: ")
                append(marketplaceUrl)
                val safe = marketplaceText?.let { PromptGuard.sanitize(it.take(1500), "MARKETPLACE") }
                if (!safe.isNullOrBlank()) {
                    append("\n")
                    append(safe)
                }
            }
        }

        return clip(sections.joinToString("\n\n"), MAX_LENGTH)
    }

    /** Truncates to [max] characters with an ellipsis. */
    private fun clip(text: String, max: Int): String =
        if (text.length <= max) text else text.take(max - 1).trimEnd() + "\u2026"
}
