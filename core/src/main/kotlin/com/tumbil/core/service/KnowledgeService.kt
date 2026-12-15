package com.tumbil.core.service

import com.tumbil.core.model.ApplianceCategory
import com.tumbil.core.model.IdGenerator
import com.tumbil.core.model.KnowledgeChunk
import com.tumbil.core.model.KnowledgeDocument
import com.tumbil.core.model.KnowledgeHit
import com.tumbil.core.support.TimeSource
import kotlin.math.sqrt

/**
 * Stores workshop knowledge and retrieves it with token-overlap scoring.
 *
 * This is the on-device RAG retrieval half: no embeddings, no network.
 */
class KnowledgeService(
    private val knowledge: KnowledgeRepository,
    private val ids: IdGenerator,
    private val time: TimeSource,
) {

    /**
     * Adds [text] as a document split into chunks of [chunkSize] characters.
     *
     * Blank chunks are dropped. Returns the stored document.
     */
    fun addDocument(
        title: String,
        text: String,
        kind: String = "note",
        category: ApplianceCategory = ApplianceCategory.GENERIC,
        model: String? = null,
        sourceUrl: String? = null,
        chunkSize: Int = 500,
    ): KnowledgeDocument {
        require(title.isNotBlank()) { "Document title is required" }
        require(text.isNotBlank()) { "Document text is required" }
        require(chunkSize > 0) { "Chunk size must be positive" }
        val chunks = text.chunked(chunkSize)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapIndexed { index, part -> KnowledgeChunk("${ids.next()}-c$index", part) }
        val document = KnowledgeDocument(
            id = ids.next(),
            title = title.trim(),
            kind = kind,
            category = category,
            model = model,
            sourceUrl = sourceUrl,
            chunks = chunks,
            addedAt = time.now(),
        )
        knowledge.save(document)
        return document
    }

    /** Returns every stored document. */
    fun documents(): List<KnowledgeDocument> = knowledge.documents()

    /** Removes the document with [id]. */
    fun delete(id: String) {
        knowledge.delete(id)
    }

    /**
     * Returns the [limit] best chunks for [query], highest score first.
     *
     * Score is overlap normalised by the geometric mean of term counts, scaled
     * to 0..100. Chunks sharing no term with the query are dropped.
     */
    fun search(query: String, limit: Int = 5): List<KnowledgeHit> {
        require(limit > 0) { "Limit must be positive" }
        val terms = tokenize(query)
        if (terms.isEmpty()) return emptyList()
        return knowledge.documents()
            .flatMap { document ->
                document.chunks.mapNotNull { chunk ->
                    val chunkTerms = tokenize(chunk.text)
                    val overlap = terms.count { it in chunkTerms }
                    if (overlap == 0) {
                        null
                    } else {
                        val score = (overlap * 100.0 / sqrt(terms.size.toDouble() * chunkTerms.size.coerceAtLeast(1)))
                            .toInt()
                        KnowledgeHit(document.id, document.title, chunk.id, chunk.text, score)
                    }
                }
            }
            .sortedByDescending { it.score }
            .take(limit)
    }

    /** Splits text into lowercase alphanumeric terms of at least two characters. */
    private fun tokenize(text: String): Set<String> =
        text.lowercase()
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 2 }
            .toSet()
}
