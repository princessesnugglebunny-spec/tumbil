package com.tumbil.core.rules

import com.tumbil.core.model.ApplianceCategory
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus

/** Warranty length and expiry rules by appliance category. */
object WarrantyRules {

    /** Returns the warranty length in days for [category]. */
    fun days(category: ApplianceCategory): Int = when (category) {
        ApplianceCategory.OVEN, ApplianceCategory.DISHWASHER -> 60
        else -> 90
    }

    /** Returns the warranty expiry instant for a sale at [soldAt]. */
    fun until(soldAt: Instant, category: ApplianceCategory): Instant =
        soldAt.plus(days(category), DateTimeUnit.DAY, TimeZone.UTC)

    /** Returns the human-readable terms line for [category]. */
    fun terms(category: ApplianceCategory): String = "${days(category)}-day parts and labour"
}
