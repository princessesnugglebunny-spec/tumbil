package com.tumbil.core.skills

/** A skill that matched a command, with the variables captured from it. */
data class SkillMatch(
    val skill: Skill,
    val phrase: String,
    val variables: Map<String, String>,
)

/**
 * Matches spoken commands against skill trigger phrases.
 *
 * Phrases use `*` as a wildcard: `call *` matches "call Sam" and captures
 * "Sam". When several skills match, the most specific phrase (most literal
 * characters) wins; ties resolve by skill id so results are deterministic.
 */
class SkillEngine(skills: List<Skill>) {

    private val skills: List<Skill> = skills.sortedBy { it.id }

    /** Returns every loaded skill. */
    fun all(): List<Skill> = skills

    /** Returns the most specific skill matching [command], or null. */
    fun find(command: String): SkillMatch? {
        val text = command.trim()
        if (text.isEmpty()) return null
        var best: SkillMatch? = null
        var bestScore = -1
        for (skill in skills) {
            for (phrase in skill.triggerPhrases) {
                val match = phraseToRegex(phrase).find(text) ?: continue
                val score = phrase.count { it != '*' }
                if (score > bestScore) {
                    bestScore = score
                    best = SkillMatch(skill, phrase, variablesFrom(skill, match))
                }
            }
        }
        return best
    }

    /** Builds the model-facing context for [match]. */
    fun context(match: SkillMatch): String = contextFor(match.skill, match.variables)

    /** Builds the model-facing context for [skill] with explicit [variables]. */
    fun contextFor(skill: Skill, variables: Map<String, String> = emptyMap()): String {
        val hint = fillVariables(skill.llmHint, variables)
        val actions = skill.actionTemplate.joinToString(", ") { action ->
            val value = action.value?.let { fillVariables(it, variables) }.orEmpty()
            """{"action":"${action.action}","value":"$value"}"""
        }
        return buildString {
            appendLine("## Skill: ${skill.name}")
            appendLine(hint)
            append("Actions: [$actions]")
        }
    }

    /** Maps capture groups to variables in order. */
    private fun variablesFrom(skill: Skill, match: MatchResult): Map<String, String> {
        val groups = match.groupValues.drop(1).map { it.trim() }
        return skill.variables.mapIndexedNotNull { index, variable ->
            groups.getOrNull(index)?.takeIf { it.isNotEmpty() }?.let { variable.key to it }
        }.toMap()
    }

    /** Turns a trigger phrase into an unanchored, case-insensitive regex. */
    private fun phraseToRegex(phrase: String): Regex {
        val pattern = buildString {
            phrase.trim().forEach { char ->
                if (char == '*') append("(.+)") else append(Regex.escape(char.toString()))
            }
        }
        return Regex(pattern, RegexOption.IGNORE_CASE)
    }
}
