package com.tumbil.core.rules

/** Spots durable facts in what the operator says, for review. */
object MemoryExtractionRules {

    private val patterns = listOf(
        Regex("""(?i)\bmy ([a-z][a-z0-9 ]{1,24}) is ([^.!?\n]{1,40})"""),
        Regex("""(?i)\bremember (?:that )?([a-z][a-z0-9 ]{1,24}) is ([^.!?\n]{1,40})"""),
    )

    /**
     * Extracts candidate facts as key/value pairs.
     *
     * Conservative on purpose: only "my X is Y" and "remember that X is Y",
     * at most two per message, deduplicated by key.
     */
    fun extract(text: String): List<Pair<String, String>> {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return emptyList()
        val found = mutableListOf<Pair<String, String>>()
        patterns.forEach { pattern ->
            pattern.findAll(cleaned).forEach { match ->
                val key = key(match.groupValues[1])
                val value = match.groupValues[2].trim().trimEnd('.', ',')
                if (key.isNotEmpty() && value.isNotEmpty()) found += key to value
            }
        }
        return found.distinctBy { it.first }.take(2)
    }

    /** "Labour rate" becomes "labour_rate". */
    fun key(label: String): String =
        label.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
}
