package com.tumbil.core.agent

/**
 * One side-effecting step in an [ActionChain].
 *
 * [requires] returns a reason when the step cannot run, or null when it can.
 * [run] performs the step and returns an [Effect]: a description plus the
 * exact inverse. Steps are deterministic in order; the model never chooses
 * them.
 */
class ActionStep(
    val id: String,
    val label: String,
    val requires: () -> String? = { null },
    val run: () -> Effect,
)

/** What a step did and how to take it back. */
data class Effect(val description: String, val undo: () -> Unit)

/**
 * A named, versioned sequence of side-effecting steps.
 *
 * [version] changes whenever the step list changes, so a learned skill can
 * pin the chain it came from.
 */
class ActionChain(
    val id: String,
    val name: String,
    val version: Int,
    val steps: List<ActionStep>,
) {
    init {
        require(id.isNotBlank()) { "Chain id is required" }
        require(name.isNotBlank()) { "Chain name is required" }
        require(version > 0) { "Chain version must be positive" }
        require(steps.isNotEmpty()) { "Chain needs at least one step" }
        require(steps.map { it.id }.toSet().size == steps.size) { "Chain step ids must be unique" }
    }
}

/** One executed step, with its undo. */
data class AppliedStep(
    val stepId: String,
    val label: String,
    val description: String,
    val undo: () -> Unit,
)

/** The outcome of one action-chain run. */
data class ActionRun(
    val chainId: String,
    val chainName: String,
    val chainVersion: Int,
    val key: String,
    val applied: List<AppliedStep>,
    val blockedBy: ChainBlock? = null,
) {
    /** True when every step ran. */
    val completed: Boolean get() = blockedBy == null
}

/**
 * Runs [ActionChain]s once per key, with a dry run and an undo.
 *
 * The runner remembers completed keys; a retried tap returns the first run
 * instead of applying it twice. A blocked run is not remembered. [undo]
 * reverses the applied steps newest-first and forgets the key so the chain
 * can run again.
 */
class ActionChainRunner {

    private val completed = mutableMapOf<String, ActionRun>()

    /**
     * Describes [chain]'s steps in order without running anything.
     *
     * Preconditions are checked against the world as it is now, so a later
     * step can read "Blocked now" even though an earlier step would unblock
     * it. [ChainPlan.blocked] is true only when the first step is blocked:
     * that is the one we can be sure about without running the chain.
     */
    fun dryRun(chain: ActionChain): ChainPlan {
        val previews = chain.steps.map { step ->
            val reason = step.requires()
            ChainStepPreview(
                stepId = step.id,
                label = step.label,
                change = if (reason != null) "Blocked now: $reason" else step.label,
            )
        }
        val firstBlocked = chain.steps.first().requires() != null
        return ChainPlan(chain.id, chain.name, previews, blocked = firstBlocked)
    }

    /** Runs [chain] once per [key]. */
    fun run(chain: ActionChain, key: String): ActionRun {
        require(key.isNotBlank()) { "A run key is required" }
        completed[key]?.let { prior ->
            require(prior.chainId == chain.id) { "Key $key was already used by ${prior.chainId}" }
            return prior
        }
        val applied = mutableListOf<AppliedStep>()
        for (step in chain.steps) {
            val reason = step.requires()
            if (reason != null) {
                return ActionRun(
                    chainId = chain.id,
                    chainName = chain.name,
                    chainVersion = chain.version,
                    key = key,
                    applied = applied.toList(),
                    blockedBy = ChainBlock(step.id, step.label, reason),
                )
            }
            val effect = step.run()
            applied += AppliedStep(step.id, step.label, effect.description, effect.undo)
        }
        val run = ActionRun(chain.id, chain.name, chain.version, key, applied.toList())
        completed[key] = run
        return run
    }

    /** Undoes [run] newest first and forgets its key. */
    fun undo(run: ActionRun) {
        run.applied.asReversed().forEach { it.undo() }
        completed.remove(run.key)
    }

    /** Forgets every completed key, as on a new session. */
    fun clear() = completed.clear()

    /** Completed keys, oldest first. */
    fun keys(): List<String> = completed.keys.toList()
}
