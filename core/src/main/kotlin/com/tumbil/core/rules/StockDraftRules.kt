package com.tumbil.core.rules

import com.tumbil.core.model.ApplianceCategory
import com.tumbil.core.model.Money
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull

/** A reviewed stock draft from an imported listing. */
data class ImportDraft(
    val title: String,
    val price: Money? = null,
    val category: ApplianceCategory = ApplianceCategory.GENERIC,
    val location: String = "",
    val model: String = "",
    val condition: String = "",
    val notes: String = "",
    val sourceUrl: String? = null,
) {
    /** One-line summary for the confirmation sheet. */
    fun summary(): String = listOfNotNull(
        title,
        price?.aud(),
        category.label,
        location.ifBlank { null },
    ).joinToString(" \u00b7 ")
}

/**
 * Turns a listing page into a reviewed draft, with the agent filling gaps.
 *
 * The model is asked for strict JSON; anything missing, invalid or generic
 * falls back to what the deterministic extraction already found.
 */
object StockDraftRules {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val fence = Regex("```(?:json)?\\s*(.*?)\\s*```", RegexOption.DOT_MATCHES_ALL)

    /** Prompt asking the model for a strict draft from the page text. */
    fun prompt(pageText: String): String = """
        Read this Facebook Marketplace listing and reply with ONLY a JSON object:
        {"title": string, "price": number or null, "category": one of ${ApplianceCategory.entries.joinToString { it.label }},
         "location": string, "model": string, "condition": string, "notes": string}
        Use an empty string when a field is unknown. Never invent a price.
        LISTING TEXT:
        ${pageText.take(4000)}
    """.trimIndent()

    /** Reads the model reply, keeping [fallback] for anything missing or invalid. */
    fun fromAgentReply(reply: String, fallback: ImportDraft): ImportDraft {
        val candidate = fence.find(reply)?.groupValues?.get(1) ?: reply
        val start = candidate.indexOf('{')
        val end = candidate.lastIndexOf('}')
        if (start < 0 || end <= start) return fallback
        val element = runCatching {
            json.parseToJsonElement(candidate.substring(start, end + 1)) as? JsonObject
        }.getOrNull() ?: return fallback

        val rawTitle = text(element, "title")
        val title = rawTitle
            ?.takeIf {
                it.isNotBlank() &&
                    !MarketplaceRules.isGenericTitle(it) &&
                    !MarketplaceRules.isUnsupportedPage(it)
            }
            ?: fallback.title

        val categoryLabel = text(element, "category")
        val known = ApplianceCategory.entries.firstOrNull { it.label.equals(categoryLabel, true) }
        val category = when {
            known != null -> known
            categoryLabel.isNullOrBlank() -> fallback.category
            else -> MarketplaceRules.categoryFromTitle(title)
        }

        return ImportDraft(
            title = MarketplaceRules.cleanTitle(title).ifBlank { fallback.title },
            price = price(element) ?: fallback.price,
            category = category,
            location = text(element, "location").orEmpty().ifBlank { fallback.location },
            model = text(element, "model").orEmpty().ifBlank { fallback.model },
            condition = text(element, "condition").orEmpty().ifBlank { fallback.condition },
            notes = text(element, "notes").orEmpty().ifBlank { fallback.notes },
            sourceUrl = fallback.sourceUrl,
        )
    }

    /** String field of a JSON object, or null. */
    private fun text(element: JsonObject, key: String): String? =
        (element[key] as? JsonPrimitive)?.contentOrNull?.trim()

    /** Price field, accepting numbers and money strings. */
    private fun price(element: JsonObject): Money? {
        val primitive = element["price"] as? JsonPrimitive ?: return null
        val content = primitive.contentOrNull ?: return null
        if (content.isBlank() || content.equals("null", ignoreCase = true)) return null
        primitive.doubleOrNull?.let { return Money.parse(it.toString()) }
        return Money.parse(content)
    }
}
