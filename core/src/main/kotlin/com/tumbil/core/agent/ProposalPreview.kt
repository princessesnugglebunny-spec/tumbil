package com.tumbil.core.agent

import com.tumbil.core.backup.BackupBundle
import com.tumbil.core.model.ActionProposal
import com.tumbil.core.model.Money
import com.tumbil.core.rules.StageRules

/**
 * One-line before/after preview of a proposed action.
 *
 * Approval should not be a blind yes: the preview says what will change.
 */
object ProposalPreview {

    /** Describes [proposal] against the current workspace [data]. */
    fun describe(proposal: ActionProposal, data: BackupBundle): String {
        val args = proposal.arguments
        return when (proposal.toolName) {
            "stock.setPrice" -> {
                val item = data.stock.firstOrNull { it.id == args["id"] }
                val old = item?.salePrice
                val new = Money.parse(args["price"].orEmpty())
                "${item?.name ?: args["id"]}: ${old?.aud() ?: "no price"} \u2192 ${new?.aud() ?: "no price"}"
            }
            "job.advance" -> {
                val job = data.jobs.firstOrNull { it.id == args["id"] }
                val item = job?.let { current -> data.stock.firstOrNull { it.id == current.stockItemId } }
                val from = job?.stage?.label ?: "?"
                val to = job?.let { StageRules.next(it.stage)?.label } ?: "end"
                "${item?.name ?: args["id"]}: $from \u2192 $to"
            }
            "stock.add" ->
                "Take in \"${args["name"]}\" for ${Money.parse(args["cost"].orEmpty())?.aud() ?: "A$0.00"}"
            "deal.create" ->
                "Open a deal for ${args["buyer"]} (${args["category"].orEmpty().ifBlank { "generic" }})"
            "followup.create" ->
                "Add follow-up \"${args["title"]}\"" +
                    (args["dealId"]?.let { " on deal ${it.take(8)}" } ?: "")
            "listing.generate" -> "Create a listing draft for job ${args["jobId"].orEmpty().take(8)}"
            "inbox.template" -> "Add reply template \"${args["name"]}\""
            else -> args.entries.joinToString(", ") { "${it.key}=${it.value}" }.ifBlank { "No arguments" }
        }
    }
}
