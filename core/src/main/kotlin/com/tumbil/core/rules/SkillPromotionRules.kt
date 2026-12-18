package com.tumbil.core.rules

/** A repeated tool sequence that could become a skill. */
data class SkillProposal(
    val toolIds: List<String>,
    val occurrences: Int,
    val confidence: Int,
    val name: String,
)

/**
 * Promotes repetition into skills.
 *
 * A sequence of two or more tool calls that the operator has run at least
 * [MIN_OCCURRENCES] times is a candidate. Short or one-off sequences are
 * ignored: a skill should save work, not record noise. The proposal is only a
 * suggestion; the operator accepts, renames or discards it.
 */
object SkillPromotionRules {

    /** Repeats needed before a sequence is proposed. */
    const val MIN_OCCURRENCES: Int = 3

    /** Confidence for one proposal, capped. */
    private const val BASE_CONFIDENCE = 50
    private const val CONFIDENCE_STEP = 10
    private const val MAX_CONFIDENCE = 95

    /** Proposes skills from observed tool [sequences], strongest first. */
    fun propose(sequences: List<List<String>>): List<SkillProposal> =
        sequences
            .map { sequence -> sequence.filter { it.isNotBlank() } }
            .filter { it.size >= 2 }
            .groupingBy { it }
            .eachCount()
            .filterValues { it >= MIN_OCCURRENCES }
            .map { (tools, count) ->
                SkillProposal(
                    toolIds = tools,
                    occurrences = count,
                    confidence = (BASE_CONFIDENCE + count * CONFIDENCE_STEP).coerceAtMost(MAX_CONFIDENCE),
                    name = tools.joinToString(" then "),
                )
            }
            .sortedWith(compareByDescending<SkillProposal> { it.occurrences }.thenBy { it.name })
}
