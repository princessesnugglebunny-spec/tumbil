package com.tumbil.core.rules

import com.tumbil.core.model.ApplianceCategory
import com.tumbil.core.model.JobStage
import com.tumbil.core.model.PartNeed
import com.tumbil.core.model.PartStatus
import com.tumbil.core.model.Money
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

/** Pipeline ordering for jobs and parts. */
class StageRulesTest {

    @Test
    fun `job stages run in the documented order`() {
        assertEquals(
            listOf(
                JobStage.RECEIVED, JobStage.DIAGNOSING, JobStage.PARTS_ORDERED, JobStage.REPAIR,
                JobStage.POLISH, JobStage.PHOTO_QA, JobStage.LISTED, JobStage.SOLD,
            ),
            StageRules.order,
        )
    }

    @Test
    fun `next stage follows the order and ends at sold`() {
        assertEquals(JobStage.DIAGNOSING, StageRules.next(JobStage.RECEIVED))
        assertNull(StageRules.next(JobStage.SOLD))
    }

    @Test
    fun `advancing only to the immediate next stage is allowed`() {
        StageRules.validateAdvance(JobStage.RECEIVED, JobStage.DIAGNOSING)
    }

    @Test
    fun `jumping ahead is rejected`() {
        val error = assertThrows(IllegalArgumentException::class.java) {
            StageRules.validateAdvance(JobStage.RECEIVED, JobStage.REPAIR)
        }
        assertEquals(true, error.message!!.contains("Cannot jump"))
    }

    @Test
    fun `advancing past the final stage is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            StageRules.validateAdvance(JobStage.SOLD, JobStage.SOLD)
        }
    }

    @Test
    fun `part status follows procurement order`() {
        assertEquals(PartStatus.ORDERED, PartRules.next(PartStatus.NEEDED))
        PartRules.validateAdvance(PartStatus.ORDERED, PartStatus.RECEIVED)
        assertThrows(IllegalArgumentException::class.java) {
            PartRules.validateAdvance(PartStatus.NEEDED, PartStatus.FITTED)
        }
    }

    @Test
    fun `part cost prefers actual over estimated`() {
        val parts = listOf(
            PartNeed(id = "p1", name = "Seal", estimatedCost = Money.of(20), actualCost = Money.of(25)),
            PartNeed(id = "p2", name = "Thermostat", estimatedCost = Money.of(40)),
        )
        assertEquals(Money.of(65), PartRules.cost(parts))
    }

    @Test
    fun `checklists exist for every appliance category`() {
        ApplianceCategory.entries.forEach { category ->
            assertEquals(true, ChecklistTemplates.forCategory(category).isNotEmpty())
        }
    }
}
