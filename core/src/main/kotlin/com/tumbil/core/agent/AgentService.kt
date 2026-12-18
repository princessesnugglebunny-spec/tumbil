package com.tumbil.core.agent

import com.tumbil.core.model.ActionProposal
import com.tumbil.core.model.AgentRun
import com.tumbil.core.model.AutonomySettings
import com.tumbil.core.model.CatalogPart
import com.tumbil.core.model.Deal
import com.tumbil.core.model.Delivery
import com.tumbil.core.model.IdGenerator
import com.tumbil.core.model.MemoryCandidate
import com.tumbil.core.model.MemoryFact
import com.tumbil.core.model.ProposalStatus
import com.tumbil.core.model.SniperMatch
import com.tumbil.core.service.AgentRepository
import com.tumbil.core.service.DashboardKpis
import com.tumbil.core.service.InboxFollowUp
import com.tumbil.core.rules.AgentRetro
import com.tumbil.core.rules.AgentRetroRules
import com.tumbil.core.rules.ImprovementLedger
import com.tumbil.core.rules.ImprovementLedgerRules
import com.tumbil.core.rules.LedgerEntry
import com.tumbil.core.rules.LedgerKind
import com.tumbil.core.rules.LedgerStatus
import com.tumbil.core.rules.MemoryExtractionRules
import com.tumbil.core.rules.RetroInput
import com.tumbil.core.rules.SkillPromotionRules
import com.tumbil.core.rules.SkillProposal
import com.tumbil.core.support.TimeSource

/** Inputs the UI collects for the morning brief. */
data class BriefInputs(
    val kpis: DashboardKpis,
    val inboxFollowUps: List<InboxFollowUp> = emptyList(),
    val dealsNeedingAction: List<Deal> = emptyList(),
    val deliveriesDue: List<Delivery> = emptyList(),
    val lowParts: List<CatalogPart> = emptyList(),
    val sniperMatches: List<SniperMatch> = emptyList(),
)

/**
 * Agent conversation, tool proposals and approvals.
 *
 * Every mutation is a proposal that a human approves unless the operator has
 * explicitly enabled autopilot for that tool.
 */
class AgentService(
    private val agent: AgentRepository,
    private val ruleProvider: RuleProvider,
    private val tools: ToolRegistry,
    private val ids: IdGenerator,
    private val time: TimeSource,
    private val beforeExecute: (ActionProposal) -> Unit = {},
) {

    /**
     * Proposes skills from tool sequences the operator has repeated.
     *
     * Read-only: proposals still need acceptance before anything is saved.
     */
    fun skillProposals(): List<SkillProposal> =
        SkillPromotionRules.propose(agent.runs().map { it.toolCalls })

    /**
     * The learning ledger: kept memories, pending memory candidates and skill
     * proposals in one reviewable list.
     *
     * Read-only; accepting or pruning happens elsewhere.
     */
    fun improvementLedger(): ImprovementLedger {
        val entries = buildList {
            agent.memory().forEach { fact ->
                add(
                    LedgerEntry(
                        id = "memory:${fact.key}",
                        kind = LedgerKind.MEMORY,
                        title = "${fact.key}: ${fact.value}",
                        source = "memory",
                        status = LedgerStatus.KEPT,
                    ),
                )
            }
            agent.memoryCandidates().forEach { candidate ->
                add(
                    LedgerEntry(
                        id = "candidate:${candidate.id}",
                        kind = LedgerKind.MEMORY,
                        title = "${candidate.key}: ${candidate.value}",
                        source = candidate.source.ifBlank { "chat" },
                    ),
                )
            }
            skillProposals().forEach { proposal ->
                add(
                    LedgerEntry(
                        id = "skill:${proposal.name}",
                        kind = LedgerKind.SKILL,
                        title = proposal.name,
                        source = "agent runs",
                        confidence = proposal.confidence,
                    ),
                )
            }
        }
        return ImprovementLedgerRules.build(entries)
    }

    /**
     * A retro from the recorded agent history.
     *
     * It reports counts only; nothing is changed or pruned.
     */
    fun retro(): AgentRetro {
        val runs = agent.runs()
        val proposals = agent.proposals()
        return AgentRetroRules.retro(
            RetroInput(
                runs = runs.size,
                proposalsApproved = proposals.count { it.status == ProposalStatus.EXECUTED },
                proposalsRejected = proposals.count { it.status == ProposalStatus.REJECTED },
                memoriesKept = agent.memory().size,
                memoriesPending = agent.memoryCandidates().size,
                skillProposals = SkillPromotionRules.propose(runs.map { it.toolCalls }).size,
            ),
        )
    }

    /** Answers [message] with the rule provider and records a run. */
    fun chat(message: String, facts: AgentFacts = AgentFacts()): AgentRun {
        require(message.isNotBlank()) { "Message is required" }
        val reply = ruleProvider.respond(message, facts)
        val run = AgentRun(
            id = ids.next(),
            intent = reply.intent,
            provider = "rule",
            userMessage = message.trim(),
            reply = reply.text,
            at = time.now(),
            suggestions = reply.suggestions,
        )
        agent.saveRun(run)
        return run
    }

    /**
     * Proposes a mutating tool call.
     *
     * Runs immediately only when autopilot is enabled for the tool; otherwise
     * the proposal waits for [approve] or [reject].
     */
    fun propose(
        toolName: String,
        arguments: Map<String, String> = emptyMap(),
        runId: String? = null,
    ): ActionProposal {
        val tool = tools.get(toolName) ?: throw IllegalArgumentException("Unknown tool $toolName")
        require(tool.mutating) { "Only mutating tools need approval" }
        val base = ActionProposal(
            id = ids.next(),
            runId = runId,
            toolName = toolName,
            summary = "${tool.description} (${arguments.entries.joinToString { "${it.key}=${it.value}" }})",
            arguments = arguments,
            createdAt = time.now(),
        )
        if (agent.autonomy().isAutopilot(toolName)) {
            val executed = executeSafely(base)
            agent.saveProposal(executed)
            return executed
        }
        agent.saveProposal(base)
        return base
    }

    /** Executes a pending proposal and records the result. */
    fun approve(proposalId: String): ActionProposal {
        val proposal = requireProposal(proposalId)
        require(proposal.status == ProposalStatus.PENDING) { "Proposal is ${proposal.status.label}" }
        val executed = executeSafely(proposal)
        agent.saveProposal(executed)
        return executed
    }

    /** Runs a tool, recording a failure instead of throwing into the UI. */
    private fun executeSafely(proposal: ActionProposal): ActionProposal {
        beforeExecute(proposal)
        val result = runCatching { tools.execute(proposal.toolName, proposal.arguments) }
            .getOrElse { error ->
                return proposal.copy(
                    status = ProposalStatus.FAILED,
                    executedAt = time.now(),
                    result = error.message ?: "Tool failed",
                )
            }
        return proposal.copy(status = ProposalStatus.EXECUTED, executedAt = time.now(), result = result)
    }

    /** Rejects a pending proposal. */
    fun reject(proposalId: String): ActionProposal {
        val proposal = requireProposal(proposalId)
        require(proposal.status == ProposalStatus.PENDING) { "Proposal is ${proposal.status.label}" }
        val rejected = proposal.copy(status = ProposalStatus.REJECTED)
        agent.saveProposal(rejected)
        return rejected
    }

    /** Returns every proposal, newest first. */
    fun proposals(): List<ActionProposal> = agent.proposals()

    /** Returns every agent run, newest first. */
    fun runs(): List<AgentRun> = agent.runs()

    /** Returns the autonomy switches. */
    fun autonomy(): AutonomySettings = agent.autonomy()

    /** Enables or disables autopilot for one mutating tool. */
    fun setAutopilot(toolName: String, enabled: Boolean): AutonomySettings {
        val tool = tools.get(toolName) ?: throw IllegalArgumentException("Unknown tool $toolName")
        require(tool.mutating) { "Only mutating tools can run on autopilot" }
        val settings = agent.autonomy()
        val updated = settings.copy(
            autopilotTools = if (enabled) {
                settings.autopilotTools + toolName
            } else {
                settings.autopilotTools - toolName
            },
        )
        agent.saveAutonomy(updated)
        return updated
    }

    /** Stores or replaces a remembered fact. */
    fun remember(key: String, value: String): MemoryFact {
        require(key.isNotBlank()) { "Memory key is required" }
        val fact = MemoryFact(key.trim(), value.trim(), time.now())
        agent.saveMemory(fact)
        return fact
    }

    /** Returns remembered facts sorted by key. */
    fun memory(): List<MemoryFact> = agent.memory().sortedBy { it.key }

    /** Forgets a remembered fact. */
    fun forget(key: String) {
        agent.deleteMemory(key)
    }

    /**
     * Queues facts noticed in [text] for review.
     *
     * Skips anything already remembered or already queued.
     */
    fun suggestMemory(text: String): List<MemoryCandidate> {
        val known = agent.memory().map { it.key to it.value }.toSet()
        val queued = agent.memoryCandidates().map { it.key to it.value }.toSet()
        val fresh = MemoryExtractionRules.extract(text)
            .filter { it !in known && it !in queued }
            .map {
                MemoryCandidate(
                    id = ids.next(),
                    key = it.first,
                    value = it.second,
                    source = text.take(60),
                    at = time.now(),
                )
            }
        fresh.forEach(agent::saveMemoryCandidate)
        return fresh
    }

    /** Returns the queued memory suggestions. */
    fun memoryCandidates(): List<MemoryCandidate> = agent.memoryCandidates()

    /** Promotes a suggestion into memory and returns the fact. */
    fun acceptMemoryCandidate(id: String): MemoryFact {
        val candidate = agent.memoryCandidates().firstOrNull { it.id == id }
            ?: throw IllegalArgumentException("Unknown memory suggestion $id")
        val fact = remember(candidate.key, candidate.value)
        agent.deleteMemoryCandidate(id)
        return fact
    }

    /** Drops a suggestion. */
    fun rejectMemoryCandidate(id: String) {
        agent.deleteMemoryCandidate(id)
    }

    /** Builds the morning brief lines from current state. */
    fun brief(inputs: BriefInputs): List<String> {
        val kpis = inputs.kpis
        val lines = mutableListOf<String>()
        if (kpis.soldThisMonth > 0) {
            lines += "${kpis.profitThisMonth.aud()} profit this month across ${kpis.soldThisMonth} sales."
        }
        if (kpis.activeJobs > 0 || kpis.agingStock > 0) {
            lines += "${kpis.activeJobs} jobs in the pipeline; ${kpis.agingStock} items aged over 30 days."
        }
        if (kpis.pendingProposals > 0) lines += "${kpis.pendingProposals} agent actions wait for approval."
        if (inputs.inboxFollowUps.isNotEmpty()) lines += "${inputs.inboxFollowUps.size} inbox items need a reply."
        if (inputs.deliveriesDue.isNotEmpty()) lines += "${inputs.deliveriesDue.size} deliveries scheduled."
        if (inputs.dealsNeedingAction.isNotEmpty()) lines += "${inputs.dealsNeedingAction.size} deals need a deposit or handover."
        if (inputs.lowParts.isNotEmpty()) lines += "${inputs.lowParts.size} parts are low on stock."
        if (inputs.sniperMatches.isNotEmpty()) lines += "${inputs.sniperMatches.size} new Sniper matches."
        return lines.ifEmpty { listOf("All clear. Add stock or browse Marketplace.") }
    }

    /** Returns the proposal with [id] or throws. */
    private fun requireProposal(id: String): ActionProposal =
        agent.findProposal(id) ?: throw IllegalArgumentException("Unknown proposal $id")
}
