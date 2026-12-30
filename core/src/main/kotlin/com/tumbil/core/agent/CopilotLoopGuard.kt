package com.tumbil.core.agent

import com.tumbil.core.agent.PromptGuard


/** One tool call the copilot wants to make. */
data class CopilotCall(
    val name: String,
    val arguments: Map<String, String>,
    val mutating: Boolean = false,
)

/** Why the copilot loop stopped, shown to the operator. */
enum class CopilotStopReason {
    TIME_BUDGET,
    CIRCUIT_OPEN,
    REPEATED_CALL,
    INVOCATION_BACKSTOP,
    USER_STOP,
}

/** Time and circuit-breaker budgets for one copilot run. */
data class CopilotLoopPolicy(
    val maxElapsedMs: Long = 90_000,
    val perCompletionTimeoutMs: Long = 45_000,
    val perToolTimeoutMs: Long = 15_000,
    val maxConsecutiveToolFailures: Int = 3,
    val maxConsecutiveProviderFailures: Int = 2,
    val maxRepeatedSignature: Int = 2,
    val maxInvocations: Int = 32,
    val maxScratchChars: Int = 24_000,
    val maxResultChars: Int = 2_000,
)

/**
 * Governs a copilot tool loop without a fixed step count.
 *
 * Pure JVM and deterministic: the caller supplies a monotonic millisecond
 * clock. A run ends only when the model answers, the operator stops it, or a
 * budget / circuit breaker opens - never because "3 steps" were used.
 */
class CopilotLoopGuard(
    val policy: CopilotLoopPolicy = CopilotLoopPolicy(),
    private val clock: () -> Long = { System.nanoTime() / 1_000_000L },
) {
    private val startedAt = clock()
    private var invocations = 0
    private var consecutiveToolFailures = 0
    private var consecutiveProviderFailures = 0
    private val signatures = mutableMapOf<String, Int>()
    private val callHistory = mutableListOf<String>()
    private val nameHistory = mutableListOf<String>()

    /** True while the run is inside its wall-clock and invocation budgets. */
    fun withinBudget(): Boolean =
        (clock() - startedAt) < policy.maxElapsedMs && invocations < policy.maxInvocations

    /** Returns the reason a provider call may not proceed, or null. */
    fun beforeProvider(): CopilotStopReason? = when {
        !withinBudget() -> CopilotStopReason.TIME_BUDGET
        consecutiveProviderFailures >= policy.maxConsecutiveProviderFailures ->
            CopilotStopReason.CIRCUIT_OPEN
        else -> null
    }

    /** Records the outcome of a provider call, opening the breaker if it keeps failing. */
    fun onProviderOutcome(failed: Boolean): CopilotStopReason? {
        consecutiveProviderFailures = if (failed) consecutiveProviderFailures + 1 else 0
        return beforeProvider()
    }

    /** Returns the reason a tool call may not proceed, or null. */
    fun beforeTool(call: CopilotCall): CopilotStopReason? = when {
        !withinBudget() -> CopilotStopReason.TIME_BUDGET
        repeated(call) -> CopilotStopReason.REPEATED_CALL
        else -> null
    }

    /**
     * Records a tool outcome, sanitising its untrusted text and updating the
     * loop detectors. Returns a stop reason when a breaker opens.
     */
    fun onToolOutcome(call: CopilotCall, result: String, failed: Boolean): ToolOutcome {
        invocations += 1
        consecutiveToolFailures = if (failed) consecutiveToolFailures + 1 else 0
        callHistory += callSignature(call)
        nameHistory += call.name
        val safe = PromptGuard.sanitize(result).take(policy.maxResultChars)
        val signature = callSignature(call) + "|" + safe.take(80).hashCode()
        val seen = (signatures[signature] ?: 0) + 1
        signatures[signature] = seen
        val stop = when {
            invocations >= policy.maxInvocations -> CopilotStopReason.INVOCATION_BACKSTOP
            (clock() - startedAt) >= policy.maxElapsedMs -> CopilotStopReason.TIME_BUDGET
            consecutiveToolFailures >= policy.maxConsecutiveToolFailures -> CopilotStopReason.CIRCUIT_OPEN
            seen >= policy.maxRepeatedSignature -> CopilotStopReason.REPEATED_CALL
            else -> null
        }
        return ToolOutcome(safe, stop)
    }

    /** Result text and an optional stop reason after recording a tool call. */
    data class ToolOutcome(val result: String, val stop: CopilotStopReason?)

    /** Appends a tool result to scratch, keeping the tail within the cap. */
    fun appendScratch(scratch: String, call: CopilotCall, result: String): String {
        val chunk = "\n\nTOOL ${call.name} RETURNED:\n${PromptGuard.sanitize(result).take(policy.maxResultChars)}\n\nUse it to answer, or call another tool."
        return (scratch + chunk).takeLast(policy.maxScratchChars)
    }

    private fun callSignature(call: CopilotCall): String =
        call.name + "|" + call.arguments.toSortedMap().values.joinToString(",")

    /** Detects an exact repeat or a short A-B-A-B cycle of tool calls. */
    private fun repeated(call: CopilotCall): Boolean {
        val current = callSignature(call)
        val size = callHistory.size
        if (size >= 2 && callHistory[size - 1] == callHistory[size - 2] && current == callHistory[size - 1]) return true
        if (size >= 4 && callHistory[size - 1] == callHistory[size - 3] &&
            callHistory[size - 2] == callHistory[size - 4] && current == callHistory[size - 3]
        ) return true
        return false
    }
}
