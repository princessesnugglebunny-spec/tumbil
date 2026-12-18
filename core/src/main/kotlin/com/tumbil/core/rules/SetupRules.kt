package com.tumbil.core.rules

import com.tumbil.core.model.ApplianceCategory

/** What a short description configures. */
data class SetupSuggestion(
    val centreCity: ParsedCity? = null,
    val categories: List<ApplianceCategory> = emptyList(),
)

/**
 * Reads a few words into settings.
 *
 * "I sell refurbished whiteware in Traralgon, fridges and washers" gives the
 * centre city and the categories to watch. Cities come from the bundled table
 * keys ("traralgon|VIC"), so no location permission is needed.
 */
object SetupRules {

    private val applianceWords = mapOf(
        "fridge" to ApplianceCategory.FRIDGE,
        "refrigerator" to ApplianceCategory.FRIDGE,
        "freezer" to ApplianceCategory.FREEZER,
        "washer" to ApplianceCategory.WASHER,
        "washing machine" to ApplianceCategory.WASHER,
        "dryer" to ApplianceCategory.DRYER,
        "dishwasher" to ApplianceCategory.DISHWASHER,
        "oven" to ApplianceCategory.OVEN,
        "stove" to ApplianceCategory.OVEN,
        "cooktop" to ApplianceCategory.OVEN,
    )

    /** Reads [text] against the known city keys ("name|ST"). */
    fun suggest(text: String, cityKeys: Set<String> = emptySet()): SetupSuggestion {
        val lower = text.lowercase()
        val city = cityKeys
            .filter { it.contains('|') }
            .map { key -> key.split('|') }
            .filter { (name, _) -> name.isNotBlank() && lower.contains(name.lowercase()) }
            .maxByOrNull { (name, _) -> name.length }
            ?.let { (name, state) ->
                ParsedCity(name.replaceFirstChar { it.uppercase() }, state.uppercase())
            }
        val categories = applianceWords.entries
            .filter { it.key in lower }
            .map { it.value }
            .distinct()
        return SetupSuggestion(centreCity = city, categories = categories)
    }
}
