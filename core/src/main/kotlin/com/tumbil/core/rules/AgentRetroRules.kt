package com.tumbil.core.rules

/** Counts behind a weekly agent retro. */
data class RetroInput(
    val runs: Int = 0,
    val proposalsApproved: Int = 0,
    val proposalsRejected: Int = 0,
    val memoriesKept: Int = 0,
    val memoriesPending: Int = 0,
    val skillProposals: Int = 0,
)

/** What the retro says: the week in one line, wins, what to prune, what is next. */
data class AgentRetro(
    val headline: String,
    val wins: List<String>,
    val prune: List<String>,
    val next: List<String>,
)

/**
 * Turns the agent's own history into a short, honest retro.
 *
 * It only says what the counts support: no encouragement, no invented
 * progress. The operator reads it and decides what to accept or prune.
 */
object AgentRetroRules {

    /** Approval rate that counts as healthy, in percent. */
    const val HEALTHY_APPROVAL: Int = 70

    /** Pending memories that make the queue worth clearing. */
    const val MEMORY_QUEUE_LIMIT: Int = 5

    /** Builds a retro from [input]. */
    fun retro(input: RetroInput): AgentRetro {
        require(input.runs >= 0) { "Runs cannot be negative" }
        require(input.proposalsApproved >= 0) { "Approved cannot be negative" }
        require(input.proposalsRejected >= 0) { "Rejected cannot be negative" }
        require(input.memoriesKept >= 0) { "Memories cannot be negative" }
        require(input.memoriesPending >= 0) { "Pending memories cannot be negative" }
        require(input.skillProposals >= 0) { "Skill proposals cannot be negative" }

        val decided = input.proposalsApproved + input.proposalsRejected
        val approvalRate = if (decided == 0) 0 else input.proposalsApproved * 100 / decided
        val headline = if (input.runs == 0) {
            "A quiet week"
        } else {
            "${input.runs} run${if (input.runs == 1) "" else "s"}, " +
                "${input.proposalsApproved} approved, ${input.memoriesKept} memories"
        }

        val wins = buildList {
            if (input.proposalsApproved > 0) add("${input.proposalsApproved} proposals approved")
            if (input.skillProposals > 0) add("${input.skillProposals} skill proposals ready")
            if (input.memoriesKept > 0) add("${input.memoriesKept} memories kept")
            if (decided > 0 && approvalRate >= HEALTHY_APPROVAL) add("Approvals are landing ($approvalRate%)")
        }

        val prune = buildList {
            if (input.memoriesPending > MEMORY_QUEUE_LIMIT) {
                add("Memory queue is long: review ${input.memoriesPending} candidates")
            }
            if (input.proposalsRejected > input.proposalsApproved) {
                add("More proposals rejected than approved: tighten the prompt")
            }
        }

        val next = buildList {
            if (input.runs == 0) add("Ask the agent something to start the record")
            if (input.memoriesPending > 0) add("Clear the memory queue")
            if (input.skillProposals > 0) add("Accept one skill and use it")
            if (input.proposalsRejected > 0) add("Read the rejected proposals before adding tools")
        }
        return AgentRetro(
            headline = headline,
            wins = wins,
            prune = prune,
            next = if (next.isEmpty()) listOf("Keep going: the record grows with use") else next,
        )
    }
}
