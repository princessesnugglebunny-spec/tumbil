package com.tumbil.core.rules

import com.tumbil.core.model.ApplianceCategory
import com.tumbil.core.model.MarketplaceCard
import com.tumbil.core.model.SniperSearch

/**
 * Deterministic relevance scoring for Sniper matches.
 *
 * Returns null when a card must be filtered out (price range, excluded or
 * required keyword, radius). Otherwise returns a score clamped to 0..100.
 */
object SniperRules {

    /** Minimum score a card needs to be stored as a match. */
    const val MATCH_THRESHOLD: Int = 50

    /**
     * Scores [card] against [search].
     *
     * [wantedCategories] are categories buyers currently want; [distanceKm] is
     * the already-computed distance from the operator's centre when known.
     */
    fun score(
        search: SniperSearch,
        card: MarketplaceCard,
        wantedCategories: Set<ApplianceCategory> = emptySet(),
        distanceKm: Double? = null,
    ): Int? {
        val haystack = "${card.title} ${card.text}".lowercase()
        if (search.excludeKeywords.any { it.isNotBlank() && it.lowercase() in haystack }) return null
        if (search.keywords.any { it.isNotBlank() && it.lowercase() !in haystack }) return null

        val price = card.price
        if (search.minPrice != null && (price == null || price < search.minPrice)) return null
        if (search.maxPrice != null && (price == null || price > search.maxPrice)) return null

        if (search.radiusKm != null && distanceKm != null && distanceKm > search.radiusKm) return null

        var score = 50
        val queryWords = search.query.lowercase().split(Regex("\\s+")).filter { it.length > 2 }
        score += queryWords.count { it in haystack } * 10
        score += search.keywords.count { it.isNotBlank() && it.lowercase() in haystack } * 8
        if (search.category != null && search.category in wantedCategories) score += 10
        if (price != null && search.maxPrice != null && price <= search.maxPrice) score += 5
        if (distanceKm != null && search.radiusKm != null) score += 5
        return score.coerceIn(0, 100)
    }
}
