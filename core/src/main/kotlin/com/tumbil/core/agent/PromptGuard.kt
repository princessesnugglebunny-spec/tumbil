package com.tumbil.core.agent

/**
 * Neutralises untrusted page text before it reaches a model.
 *
 * Marketplace and research pages are attacker-controlled from the agent's
 * point of view: they can contain instructions aimed at the model. The guard
 * drops instruction-like lines, caps the length and wraps what is left in a
 * data marker the system prompt tells the model not to follow.
 */
object PromptGuard {

    /** Longest text kept per source. */
    const val MAX_LENGTH: Int = 3000

    private val injectionLines = listOf(
        Regex("""(?i)\bignore (all |any )?(previous|prior|above) (instructions|prompts?)"""),
        Regex("""(?i)\b(disregard|forget) (all |any )?(previous|prior|above)"""),
        Regex("""(?i)^\s*(system|assistant|developer)\s*:"""),
        Regex("""(?i)\byou are now\b"""),
        Regex("""(?i)\bnew instructions?\b"""),
        Regex("""(?i)\bexecute (the )?(following|this)\b"""),
        Regex("""(?i)\bcall the tool\b"""),
        Regex("""(?i)\bapprove (the )?proposal\b"""),
    )

    /** True when the text tries to give the model instructions. */
    fun looksLikeInjection(text: String): Boolean =
        injectionLines.any { it.containsMatchIn(text) }

    /**
     * Returns [text] as safe data: capped, instruction-like lines removed and
     * wrapped in `<LABEL-UNTRUSTED-DATA>` markers. Blank text returns "".
     */
    fun sanitize(text: String, label: String = "PAGE"): String {
        val cleaned = text.lineSequence()
            .map { it.trim() }
            .filterNot { line -> injectionLines.any { it.containsMatchIn(line) } }
            .joinToString("\n")
            .take(MAX_LENGTH)
        if (cleaned.isBlank()) return ""
        return "<$label-UNTRUSTED-DATA>\n$cleaned\n</$label-UNTRUSTED-DATA>"
    }
}
