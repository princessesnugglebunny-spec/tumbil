package com.tumbil.core.rules

import com.tumbil.core.Fixtures
import com.tumbil.core.model.ApplianceCategory
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Test
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.plus
import kotlinx.datetime.TimeZone

/** Warranty length and expiry. */
class WarrantyRulesTest {

    @Test
    fun `whiteware gets 90 days and cooking gets 60`() {
        assertEquals(90, WarrantyRules.days(ApplianceCategory.FRIDGE))
        assertEquals(90, WarrantyRules.days(ApplianceCategory.WASHER))
        assertEquals(90, WarrantyRules.days(ApplianceCategory.DRYER))
        assertEquals(90, WarrantyRules.days(ApplianceCategory.FREEZER))
        assertEquals(60, WarrantyRules.days(ApplianceCategory.OVEN))
        assertEquals(60, WarrantyRules.days(ApplianceCategory.DISHWASHER))
        assertEquals(90, WarrantyRules.days(ApplianceCategory.GENERIC))
    }

    @Test
    fun `expiry is the sale instant plus the category term`() {
        val until = WarrantyRules.until(Fixtures.at, ApplianceCategory.OVEN)
        assertEquals(Fixtures.at.plus(60, DateTimeUnit.DAY, TimeZone.UTC), until)
    }

    @Test
    fun `terms line mentions the duration`() {
        assertEquals("90-day parts and labour", WarrantyRules.terms(ApplianceCategory.FRIDGE))
        assertNotNull(WarrantyRules.terms(ApplianceCategory.DISHWASHER))
    }
}
