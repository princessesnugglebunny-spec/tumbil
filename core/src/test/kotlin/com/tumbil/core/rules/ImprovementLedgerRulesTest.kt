package com.tumbil.core.rules

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

/** The learning ledger counts, ranks and never decides. */
class ImprovementLedgerRulesTest {

    private fun entry(
        id: String,
        kind: LedgerKind = LedgerKind.MEMORY,
        confidence: Int? = null,
        status: LedgerStatus = LedgerStatus.PENDING,
    ) = LedgerEntry(id, kind, "Title $id", "source", confidence, status)

    @Test
    fun `an empty ledger says nothing to review`() {
        val ledger = ImprovementLedgerRules.build(emptyList())
        assertEquals("Nothing to review", ledger.headline)
        assertNull(ledger.nextReview)
    }

    @Test
    fun `statuses are counted`() {
        val ledger = ImprovementLedgerRules.build(
            listOf(
                entry("a"),
                entry("b"),
                entry("c", status = LedgerStatus.KEPT),
                entry("d", status = LedgerStatus.REJECTED),
            ),
        )
        assertEquals(2, ledger.pending)
        assertEquals(1, ledger.kept)
        assertEquals(1, ledger.rejected)
        assertEquals("2 pending \u00b7 1 kept", ledger.headline)
    }

    @Test
    fun `the next review is the most confident pending entry`() {
        val ledger = ImprovementLedgerRules.build(
            listOf(
                entry("low", confidence = 20),
                entry("high", confidence = 90),
                entry("done", confidence = 99, status = LedgerStatus.KEPT),
            ),
        )
        assertEquals("high", ledger.nextReview?.id)
    }

    @Test
    fun `an entry without confidence is ranked last`() {
        val ledger = ImprovementLedgerRules.build(
            listOf(entry("unknown"), entry("known", confidence = 10)),
        )
        assertEquals("known", ledger.nextReview?.id)
    }

    @Test
    fun `weak pending entries are named in the headline`() {
        val ledger = ImprovementLedgerRules.build(
            listOf(entry("weak", confidence = 10), entry("strong", confidence = 80)),
        )
        assertEquals("2 pending (1 weak) \u00b7 0 kept", ledger.headline)
    }

    @Test
    fun `kinds are counted`() {
        val ledger = ImprovementLedgerRules.build(
            listOf(entry("a"), entry("b", kind = LedgerKind.SKILL), entry("c", kind = LedgerKind.SKILL)),
        )
        assertEquals(mapOf(LedgerKind.MEMORY to 1, LedgerKind.SKILL to 2), ledger.byKind)
    }

    @Test
    fun `bad entries are rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            ImprovementLedgerRules.build(listOf(entry("a"), entry("a")))
        }
        assertThrows(IllegalArgumentException::class.java) {
            ImprovementLedgerRules.build(listOf(entry("a", confidence = 101)))
        }
    }
}
