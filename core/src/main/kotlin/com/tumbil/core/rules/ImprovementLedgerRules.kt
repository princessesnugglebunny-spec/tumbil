package com.tumbil.core.rules

/** What kind of learned thing a ledger entry is. */
enum class LedgerKind { MEMORY, SKILL, KNOWLEDGE, SUGGESTION }

/** Where a learned entry stands. */
enum class LedgerStatus { PENDING, KEPT, REJECTED }

/** One learned thing, ready for the review screen. */
data class LedgerEntry(
    val id: String,
    val kind: LedgerKind,
    val title: String,
    val source: String,
    val confidence: Int? = null,
    val status: LedgerStatus = LedgerStatus.PENDING,
)

/** The reviewable state of everything the app has learned. */
data class ImprovementLedger(
    val entries: List<LedgerEntry>,
    val pending: Int,
    val kept: Int,
    val rejected: Int,
    val byKind: Map<LedgerKind, Int>,
    val nextReview: LedgerEntry?,
    val headline: String,
)

/**
 * Organises learned entries for review.
 *
 * Nothing is accepted or rejected here: the ledger ranks what to look at and
 * counts what exists. An entry without a confidence is ranked after one with
 * a confidence, because the app knows less about it.
 */
object ImprovementLedgerRules {

    /** Pending entries at or under this confidence are weak and worth pruning. */
    const val WEAK_CONFIDENCE: Int = 40

    /** Builds the ledger from [entries]. */
    fun build(entries: List<LedgerEntry>): ImprovementLedger {
        val ids = entries.map { it.id }
        require(ids.size == ids.toSet().size) { "Ledger entry ids must be unique" }
        entries.forEach { entry ->
            require(entry.id.isNotBlank()) { "Ledger entry id is required" }
            require(entry.title.isNotBlank()) { "Ledger entry title is required" }
            require(entry.confidence == null || entry.confidence in 0..100) {
                "Confidence must be 0..100"
            }
        }
        val pendingEntries = entries.filter { it.status == LedgerStatus.PENDING }
        val kept = entries.count { it.status == LedgerStatus.KEPT }
        val rejected = entries.count { it.status == LedgerStatus.REJECTED }
        val weak = pendingEntries.count {
            it.confidence != null && it.confidence <= WEAK_CONFIDENCE
        }
        val next = pendingEntries
            .sortedWith(
                compareByDescending<LedgerEntry> { it.confidence ?: -1 }
                    .thenBy { it.kind.ordinal }
                    .thenBy { it.title },
            )
            .firstOrNull()
        val headline = when {
            entries.isEmpty() -> "Nothing to review"
            pendingEntries.isEmpty() -> "$kept kept, $rejected rejected"
            else -> "${pendingEntries.size} pending${if (weak > 0) " ($weak weak)" else ""} \u00b7 $kept kept"
        }
        return ImprovementLedger(
            entries = entries,
            pending = pendingEntries.size,
            kept = kept,
            rejected = rejected,
            byKind = entries.groupingBy { it.kind }.eachCount(),
            nextReview = next,
            headline = headline,
        )
    }
}
