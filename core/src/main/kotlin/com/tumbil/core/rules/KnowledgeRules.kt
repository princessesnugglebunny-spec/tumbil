package com.tumbil.core.rules

import com.tumbil.core.model.KnowledgeDocument

/** A stored document that overlaps an import. */
data class KnowledgeMatch(
    val document: KnowledgeDocument,
    val score: Double,
)

/** Rules for importing knowledge files. */
object KnowledgeRules {

    /** Largest accepted upload. */
    const val MAX_UPLOAD_BYTES: Int = 2 * 1024 * 1024

    /** Similarity at or above which a document is replaced. */
    const val REPLACE_THRESHOLD: Double = 0.5

    private val supportedMime = setOf("text/plain", "text/markdown")
    private val supportedExtensions = setOf("txt", "md", "markdown")

    /** True when the type or file name is a text document we can read. */
    fun isSupported(mime: String?, fileName: String): Boolean {
        val extension = fileName.substringAfterLast('.', "").lowercase()
        return mime?.lowercase() in supportedMime || extension in supportedExtensions
    }

    /** True when [sizeBytes] fits the cap (0 or unknown is accepted). */
    fun fits(sizeBytes: Long): Boolean = sizeBytes in 0..MAX_UPLOAD_BYTES.toLong()

    /** Title from a file name: extension removed, separators become spaces. */
    fun titleFromFileName(fileName: String): String = fileName
        .substringBeforeLast('.')
        .replace('_', ' ')
        .replace('-', ' ')
        .replace(Regex("\\s+"), " ")
        .trim()

    /** Token Jaccard similarity in 0..1 (1 = the same words). */
    fun similarity(a: String, b: String): Double {
        val left = tokens(a)
        val right = tokens(b)
        if (left.isEmpty() && right.isEmpty()) return 1.0
        if (left.isEmpty() || right.isEmpty()) return 0.0
        val shared = left.count { it in right }
        val union = left.size + right.size - shared
        return shared.toDouble() / union
    }

    /** Returns the most similar document at or above the threshold, or null. */
    fun bestMatch(text: String, documents: List<KnowledgeDocument>): KnowledgeMatch? =
        documents
            .map { document ->
                KnowledgeMatch(document, similarity(text, document.text()))
            }
            .filter { it.score >= REPLACE_THRESHOLD }
            .maxByOrNull { it.score }

    /** All chunk text of a document. */
    private fun KnowledgeDocument.text(): String = chunks.joinToString(" ") { it.text }

    /** Lowercase word set used for similarity. */
    private fun tokens(text: String): Set<String> =
        text.lowercase().split(Regex("[^a-z0-9]+")).filter { it.length >= 2 }.toSet()
}
