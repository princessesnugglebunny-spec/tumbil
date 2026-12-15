package com.tumbil.core.model

import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable

/** One Marketplace card scraped from the logged-in WebView. */
@Serializable
data class MarketplaceCard(
    val itemId: String,
    val title: String,
    val price: Money? = null,
    val city: String? = null,
    val url: String,
    val text: String = "",
)

/** A saved Sniper search. */
@Serializable
data class SniperSearch(
    val id: String,
    val name: String,
    val query: String,
    val minPrice: Money? = null,
    val maxPrice: Money? = null,
    val category: ApplianceCategory? = null,
    val keywords: List<String> = emptyList(),
    val excludeKeywords: List<String> = emptyList(),
    val city: String? = null,
    val radiusKm: Int? = null,
    val enabled: Boolean = true,
)

/** One scored card found for a saved search. */
@Serializable
data class SniperMatch(
    val id: String,
    val searchId: String,
    val itemId: String,
    val title: String,
    val price: Money? = null,
    val city: String? = null,
    val url: String,
    val score: Int,
    val foundAt: Instant,
    val dismissed: Boolean = false,
)

/** One observed price for a Marketplace item. */
@Serializable
data class PricePoint(
    val itemId: String,
    val price: Money,
    val at: Instant,
)

/** A purchase recorded against a Sniper match, linked to the stock it created. */
@Serializable
data class BuyLogEntry(
    val id: String,
    val matchId: String?,
    val stockItemId: String,
    val paid: Money,
    val at: Instant,
)
