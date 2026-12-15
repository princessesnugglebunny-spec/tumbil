package com.tumbil.core.service

import com.tumbil.core.model.ApplianceCategory
import com.tumbil.core.model.BuyLogEntry
import com.tumbil.core.model.IdGenerator
import com.tumbil.core.model.MarketplaceCard
import com.tumbil.core.model.Money
import com.tumbil.core.model.PricePoint
import com.tumbil.core.model.SniperMatch
import com.tumbil.core.model.SniperSearch
import com.tumbil.core.model.StockItem
import com.tumbil.core.model.XpEventType
import com.tumbil.core.rules.CityIndex
import com.tumbil.core.rules.MarketplaceRules
import com.tumbil.core.rules.ParsedCity
import com.tumbil.core.rules.SniperRules
import com.tumbil.core.support.ActivitySink
import com.tumbil.core.support.NoopActivitySink
import com.tumbil.core.support.TimeSource

/** Saved searches, scanned Marketplace cards, matches, price history and buys. */
class SniperService(
    private val sniper: SniperRepository,
    private val stockService: StockService,
    private val ids: IdGenerator,
    private val time: TimeSource,
    private val activity: ActivitySink = NoopActivitySink,
) {

    /** Returns every saved search. */
    fun searches(): List<SniperSearch> = sniper.searches()

    /** Saves a new Sniper search. */
    fun addSearch(
        name: String,
        query: String,
        minPrice: Money? = null,
        maxPrice: Money? = null,
        category: ApplianceCategory? = null,
        keywords: List<String> = emptyList(),
        excludeKeywords: List<String> = emptyList(),
        city: String? = null,
        radiusKm: Int? = null,
    ): SniperSearch {
        require(name.isNotBlank()) { "Search name is required" }
        require(query.isNotBlank()) { "Search query is required" }
        if (minPrice != null && maxPrice != null) {
            require(minPrice <= maxPrice) { "Minimum price cannot exceed maximum" }
        }
        val search = SniperSearch(
            id = ids.next(),
            name = name.trim(),
            query = query.trim(),
            minPrice = minPrice,
            maxPrice = maxPrice,
            category = category,
            keywords = keywords,
            excludeKeywords = excludeKeywords,
            city = city,
            radiusKm = radiusKm,
        )
        sniper.saveSearch(search)
        return search
    }

    /** Enables or disables a saved search. */
    fun toggleSearch(id: String, enabled: Boolean): SniperSearch {
        val search = sniper.findSearch(id) ?: throw IllegalArgumentException("Unknown search $id")
        val updated = search.copy(enabled = enabled)
        sniper.saveSearch(updated)
        return updated
    }

    /** Returns matches, newest highest score first. */
    fun matches(includeDismissed: Boolean = false): List<SniperMatch> =
        sniper.matches()
            .filter { includeDismissed || !it.dismissed }
            .sortedWith(compareByDescending<SniperMatch> { it.score }.thenByDescending { it.foundAt })

    /**
     * Scores [cards] against every enabled search and stores new matches.
     *
     * A card is matched at most once per search; [center] and [index] enable
     * distance filtering. Returns the new matches.
     */
    fun recordCards(
        cards: List<MarketplaceCard>,
        wantedCategories: Set<ApplianceCategory> = emptySet(),
        center: ParsedCity? = null,
        index: CityIndex = CityIndex(),
    ): List<SniperMatch> {
        val created = mutableListOf<SniperMatch>()
        val existing = sniper.matches().map { it.searchId to it.itemId }.toSet()
        for (search in sniper.searches().filter { it.enabled }) {
            for (card in cards) {
                val distance = distanceTo(card, center, index)
                val score = SniperRules.score(search, card, wantedCategories, distance) ?: continue
                if (score < SniperRules.MATCH_THRESHOLD) continue
                if ((search.id to card.itemId) in existing) continue
                val match = SniperMatch(
                    id = ids.next(),
                    searchId = search.id,
                    itemId = card.itemId,
                    title = card.title,
                    price = card.price,
                    city = card.city,
                    url = card.url,
                    score = score,
                    foundAt = time.now(),
                )
                sniper.saveMatch(match)
                card.price?.let { sniper.savePrice(PricePoint(card.itemId, it, match.foundAt)) }
                activity.record(XpEventType.SNIPER_MATCH, card.title)
                created += match
            }
        }
        return created
    }

    /** Marks a match dismissed. */
    fun dismiss(matchId: String): SniperMatch {
        val match = sniper.matches().firstOrNull { it.id == matchId }
            ?: throw IllegalArgumentException("Unknown match $matchId")
        val updated = match.copy(dismissed = true)
        sniper.saveMatch(updated)
        return updated
    }

    /** Returns observed prices for [itemId], oldest first. */
    fun priceHistory(itemId: String): List<PricePoint> =
        sniper.prices(itemId).sortedBy { it.at }

    /**
     * Records a purchase of a match and creates the stock item.
     *
     * Returns the new stock item.
     */
    fun recordBuy(
        matchId: String?,
        paid: Money,
        name: String? = null,
        category: ApplianceCategory = ApplianceCategory.GENERIC,
    ): StockItem {
        val match = matchId?.let { id -> sniper.matches().firstOrNull { it.id == id } }
        val item = stockService.add(
            name = name ?: match?.title ?: "Marketplace find",
            purchaseCost = paid,
            category = category,
            sourceListingUrl = match?.url,
        )
        sniper.saveBuy(BuyLogEntry(ids.next(), matchId, item.id, paid, time.now()))
        return item
    }

    /** Returns every recorded buy. */
    fun buyLog(): List<BuyLogEntry> = sniper.buyLog()

    /** Computes the distance from [center] to the card city when both are known. */
    private fun distanceTo(card: MarketplaceCard, center: ParsedCity?, index: CityIndex): Double? {
        if (center == null || card.city == null) return null
        val listing = MarketplaceRules.parseCity(card.city) ?: return null
        val from = index.points[listing.key()] ?: return null
        val to = index.points[center.key()] ?: return null
        return MarketplaceRules.distanceKm(from, to)
    }
}
