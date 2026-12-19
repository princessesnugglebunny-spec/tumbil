package com.tumbil.core.rules

import com.tumbil.core.model.ApplianceCategory
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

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

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val fence = Regex("```(?:json)?\\s*(.*?)\\s*```", RegexOption.DOT_MATCHES_ALL)

    /** Prompt asking the model to read a business sentence. */
    fun prompt(sentence: String): String = """
        Read this reseller's description and reply with ONLY JSON:
        {"city": string, "state": string, "categories": [string]}
        Categories are appliance words: ${ApplianceCategory.entries.joinToString { it.label }}.
        Use empty values when unknown. Never invent a city.
        DESCRIPTION: ${sentence.take(600)}
    """.trimIndent()

    /** Reads the model reply, keeping [fallback] for anything missing. */
    fun fromAgentReply(reply: String, fallback: SetupSuggestion = SetupSuggestion()): SetupSuggestion {
        val candidate = fence.find(reply)?.groupValues?.get(1) ?: reply
        val start = candidate.indexOf('{')
        val end = candidate.lastIndexOf('}')
        if (start < 0 || end <= start) return fallback
        val element = runCatching {
            json.parseToJsonElement(candidate.substring(start, end + 1)) as? JsonObject
        }.getOrNull() ?: return fallback
        val city = (element["city"] as? JsonPrimitive)?.contentOrNull?.trim()
        val state = (element["state"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
        val parsedCity = if (!city.isNullOrBlank()) {
            ParsedCity(city, state.uppercase().take(4))
        } else {
            fallback.centreCity
        }
        val categories = (element["categories"] as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
            ?.mapNotNull { label -> ApplianceCategory.entries.firstOrNull { it.label.equals(label, true) } }
            ?.distinct()
            .orEmpty()
            .ifEmpty { fallback.categories }
        return SetupSuggestion(centreCity = parsedCity, categories = categories)
    }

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
