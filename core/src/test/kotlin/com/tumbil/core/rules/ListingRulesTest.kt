package com.tumbil.core.rules

import com.tumbil.core.Fixtures
import com.tumbil.core.model.ChecklistStatus
import com.tumbil.core.model.PartNeed
import com.tumbil.core.model.PartStatus
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Listing copy generated from stock and job state. */
class ListingRulesTest {

    @Test
    fun `untested job says so`() {
        val content = ListingRules.generate(Fixtures.stock(), Fixtures.job())
        assertTrue(content.title.contains("Untested"))
        assertTrue(content.description.contains("Checked 0 of 5 items pass."))
    }

    @Test
    fun `partial checks use the partially tested wording`() {
        val job = Fixtures.job().let { base ->
            base.copy(
                checklist = base.checklist.mapIndexed { index, entry ->
                    if (index < 2) entry.copy(status = ChecklistStatus.PASS) else entry
                },
            )
        }
        val content = ListingRules.generate(Fixtures.stock(), job)
        assertTrue(content.title.contains("Partially tested (2/5)"))
    }

    @Test
    fun `all checks passed says tested and lists repairs and parts`() {
        val job = Fixtures.job().copy(
            checklist = Fixtures.job().checklist.map { it.copy(status = ChecklistStatus.PASS) },
            parts = listOf(
                PartNeed(id = "p1", name = "Door seal", estimatedCost = com.tumbil.core.model.Money.of(30), status = PartStatus.FITTED),
            ),
        )
        val content = ListingRules.generate(Fixtures.stock(), job)
        assertTrue(content.title.contains("Tested"))
        assertTrue(content.title.contains("A$450"))
        assertTrue(content.description.contains("Parts fitted: Door seal."))
        assertTrue(content.description.contains("60 min refurbishment logged. Collection only."))
    }

    @Test
    fun `fix entries are reported as repaired`() {
        val job = Fixtures.job().let { base ->
            base.copy(
                checklist = base.checklist.mapIndexed { index, entry ->
                    if (index == 0) entry.copy(status = ChecklistStatus.FIX) else entry
                },
            )
        }
        val content = ListingRules.generate(Fixtures.stock(), job)
        assertTrue(content.description.contains("Repaired: ${job.checklist[0].label}."))
    }

    @Test
    fun `missing sale price falls back to price on request`() {
        val content = ListingRules.generate(Fixtures.stock(salePrice = null), Fixtures.job())
        assertTrue(content.title.contains("Price on request"))
        assertEquals(null, content.price)
    }
}
