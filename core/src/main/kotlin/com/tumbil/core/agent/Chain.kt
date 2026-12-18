package com.tumbil.core.agent

/**
 * One reversible step in a [Chain].
 *
 * A step is a pure transition over [C]: [apply] returns the next context and
 * never touches the outside world, [preview] describes the change without
 * making it, and [requires] returns a reason when the step cannot run or null
 * when it can.
 *
 * Keeping steps pure is what makes a chain deterministic and testable: the
 * same start context always produces the same run.
 */
data class ChainStep<C>(
    val id: String,
    val label: String,
    val preview: (C) -> String,
    val apply: (C) -> C,
    val requires: (C) -> String? = { null },
)

/**
 * A named, versioned sequence of deterministic steps.
 *
 * Chains are the agent's one-tap operations: a model may write text inside a
 * step, but it never chooses the steps. [version] is bumped whenever the step
 * list changes, so a learned skill can pin the chain it was learned from.
 */
class Chain<C>(
    val id: String,
    val name: String,
    val version: Int,
    val steps: List<ChainStep<C>>,
) {
    init {
        require(id.isNotBlank()) { "Chain id is required" }
        require(name.isNotBlank()) { "Chain name is required" }
        require(version > 0) { "Chain version must be positive" }
        require(steps.isNotEmpty()) { "Chain needs at least one step" }
        require(steps.map { it.id }.toSet().size == steps.size) { "Chain step ids must be unique" }
    }
}

/** One reversible step of a run: the context before it was applied. */
data class ChainUndo<C>(val stepId: String, val label: String, val before: C)

/** Why a chain stopped early. */
data class ChainBlock(val stepId: String, val stepLabel: String, val reason: String)

/** The outcome of one chain run. */
data class ChainRun<C>(
    val chainId: String,
    val chainName: String,
    val chainVersion: Int,
    val key: String,
    val context: C,
    val applied: List<String>,
    val undo: List<ChainUndo<C>>,
    val blockedBy: ChainBlock? = null,
) {
    /** True when every step ran. */
    val completed: Boolean get() = blockedBy == null

    /** Contexts to restore, newest step first. */
    fun undoContexts(): List<C> = undo.asReversed().map { it.before }
}

/** One line of a dry run: what a step would do. */
data class ChainStepPreview(val stepId: String, val label: String, val change: String)

/** A dry run: every step in order, with nothing applied. */
data class ChainPlan(
    val chainId: String,
    val chainName: String,
    val steps: List<ChainStepPreview>,
    val blocked: Boolean,
)

/**
 * Runs [Chain]s deterministically, with a dry run and idempotency.
 *
 * The runner remembers completed keys. Running the same key again returns the
 * first result unchanged, so a retried tap cannot apply a chain twice. A
 * blocked run is not remembered: fix the world and retry with the same key.
 * The runner holds no other state.
 */
class ChainRunner<C> {

    private val completed = mutableMapOf<String, ChainRun<C>>()

    /**
     * Plans [chain] from [start] without keeping anything.
     *
     * Previews are computed by applying each step to a throwaway context, so
     * later previews see the effect of earlier ones. [ChainStep.apply] must
     * therefore be pure for a dry run to be honest.
     */
    fun dryRun(chain: Chain<C>, start: C): ChainPlan {
        val previews = mutableListOf<ChainStepPreview>()
        var context = start
        for (step in chain.steps) {
            val reason = step.requires(context)
            if (reason != null) {
                previews += ChainStepPreview(step.id, step.label, "Blocked: $reason")
                return ChainPlan(chain.id, chain.name, previews, blocked = true)
            }
            previews += ChainStepPreview(step.id, step.label, step.preview(context))
            context = step.apply(context)
        }
        return ChainPlan(chain.id, chain.name, previews, blocked = false)
    }

    /**
     * Runs [chain] from [start] once per [key].
     *
     * A completed key returns its first run. A key already used by another
     * chain is an error. A blocked run returns the partial result and is not
     * remembered.
     */
    fun run(chain: Chain<C>, start: C, key: String): ChainRun<C> {
        require(key.isNotBlank()) { "A run key is required" }
        completed[key]?.let { prior ->
            require(prior.chainId == chain.id) { "Key $key was already used by ${prior.chainId}" }
            return prior
        }
        var context = start
        val applied = mutableListOf<String>()
        val undo = mutableListOf<ChainUndo<C>>()
        for (step in chain.steps) {
            val reason = step.requires(context)
            if (reason != null) {
                return ChainRun(
                    chainId = chain.id,
                    chainName = chain.name,
                    chainVersion = chain.version,
                    key = key,
                    context = context,
                    applied = applied.toList(),
                    undo = undo.toList(),
                    blockedBy = ChainBlock(step.id, step.label, reason),
                )
            }
            undo += ChainUndo(step.id, step.label, context)
            context = step.apply(context)
            applied += step.id
        }
        val result = ChainRun(
            chainId = chain.id,
            chainName = chain.name,
            chainVersion = chain.version,
            key = key,
            context = context,
            applied = applied.toList(),
            undo = undo.toList(),
        )
        completed[key] = result
        return result
    }

    /** Forgets every completed key, as on a new session. */
    fun clear() = completed.clear()

    /** Completed keys, oldest first. */
    fun keys(): List<String> = completed.keys.toList()
}
