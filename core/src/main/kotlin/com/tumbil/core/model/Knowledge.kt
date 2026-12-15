package com.tumbil.core.model

import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable

/** One retrievable chunk of a knowledge document. */
@Serializable
data class KnowledgeChunk(
    val id: String,
    val text: String,
)

/** A workshop knowledge document (manual, note or URL capture). */
@Serializable
data class KnowledgeDocument(
    val id: String,
    val title: String,
    val kind: String = "note",
    val category: ApplianceCategory = ApplianceCategory.GENERIC,
    val model: String? = null,
    val sourceUrl: String? = null,
    val chunks: List<KnowledgeChunk> = emptyList(),
    val addedAt: Instant,
)

/** One scored chunk returned by knowledge search. */
@Serializable
data class KnowledgeHit(
    val documentId: String,
    val documentTitle: String,
    val chunkId: String,
    val text: String,
    val score: Int,
)
