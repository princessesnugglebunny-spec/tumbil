package com.tumbil.core.rules

import com.tumbil.core.model.ApplianceCategory

/**
 * Category-specific refurbishment checklists.
 *
 * Ported from the myCRM domain model and extended with dryer and freezer, which
 * Tumbil supports as first-class whiteware categories.
 */
object ChecklistTemplates {

    private val templates: Map<ApplianceCategory, List<String>> = mapOf(
        ApplianceCategory.FRIDGE to listOf(
            "Starts and cools",
            "Compressor runs",
            "Thermostat cycles",
            "Condenser cleaned",
            "Door seal check",
        ),
        ApplianceCategory.WASHER to listOf(
            "Drum spins",
            "Pump drains",
            "Heater element",
            "Door lock",
            "No leaks (test fill)",
        ),
        ApplianceCategory.OVEN to listOf(
            "Igniter/element heats",
            "Thermostat cycles",
            "Fan runs",
            "Door seal",
            "Controls respond",
        ),
        ApplianceCategory.DISHWASHER to listOf(
            "Pump drains",
            "Spray arm spins",
            "Heater dries",
            "No leaks",
            "Door seal",
        ),
        ApplianceCategory.DRYER to listOf(
            "Drum spins",
            "Heater warms",
            "Lint filter and duct clear",
            "Door seal",
            "No excessive vibration",
        ),
        ApplianceCategory.FREEZER to listOf(
            "Starts and freezes",
            "Compressor runs",
            "Thermostat cycles",
            "Door seal check",
            "Defrost drain clear",
        ),
        ApplianceCategory.GENERIC to listOf(
            "Powers on",
            "Runs full cycle",
            "No leaks",
            "Cosmetic check",
        ),
    )

    /** Returns the checklist labels for [category] (generic fallback). */
    fun forCategory(category: ApplianceCategory): List<String> =
        templates[category] ?: templates.getValue(ApplianceCategory.GENERIC)

    /** Returns every category that has a dedicated template. */
    fun categories(): Set<ApplianceCategory> = templates.keys
}
