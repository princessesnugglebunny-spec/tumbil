package com.tumbil.core.service

import com.tumbil.core.TestWorld
import com.tumbil.core.model.ApplianceCategory
import com.tumbil.core.model.Money
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** The listing service exposes the quality gate for a real job. */
class ListingQualityServiceTest {

    private val world = TestWorld()

    @Test
    fun `a bare job is not ready to list`() {
        world.stock.add(name = "Fridge", purchaseCost = Money.of(100), category = ApplianceCategory.FRIDGE)
        val job = world.jobRepo.all().single()
        val quality = world.listings.quality(job.id)
        assertFalse(quality.ready)
        assertTrue(quality.issues.contains("Photo QA has not passed"))
    }

    @Test
    fun `an unknown job is an error`() {
        assertThrows(IllegalArgumentException::class.java) { world.listings.quality("nope") }
    }
}
