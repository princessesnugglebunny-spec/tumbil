package com.tumbil.core.service

import com.tumbil.core.model.IdGenerator
import com.tumbil.core.model.PromptSnippet
import com.tumbil.core.support.TimeSource

/**
 * Saves and reuses Copilot prompts.
 *
 * Saving with an existing title replaces that snippet, so the library stays a
 * set of named prompts rather than a pile of near-duplicates.
 */
class PromptLibrary(
    private val prompts: PromptRepository,
    private val ids: IdGenerator,
    private val time: TimeSource,
) {

    /** Returns snippets sorted by title. */
    fun all(): List<PromptSnippet> = prompts.all().sortedBy { it.title }

    /** Saves a snippet, replacing one with the same title. */
    fun save(title: String, body: String): PromptSnippet {
        require(title.isNotBlank()) { "Prompt title is required" }
        require(body.isNotBlank()) { "Prompt body is required" }
        val existing = prompts.all().firstOrNull { it.title.equals(title.trim(), ignoreCase = true) }
        val snippet = PromptSnippet(
            id = existing?.id ?: ids.next(),
            title = title.trim(),
            body = body.trim(),
            createdAt = time.now(),
        )
        prompts.save(snippet)
        return snippet
    }

    /** Removes a snippet. */
    fun delete(id: String) {
        prompts.delete(id)
    }

    /** Returns snippets whose title or body contains [query]. */
    fun search(query: String): List<PromptSnippet> =
        all().filter {
            query.isBlank() ||
                it.title.contains(query, ignoreCase = true) ||
                it.body.contains(query, ignoreCase = true)
        }
}
