package com.tumbil.core.rules

import com.tumbil.core.model.ApplianceCategory
import com.tumbil.core.model.MarketplaceCard
import com.tumbil.core.model.Money
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.serialization.Serializable

/** A listing shared into Tumbil from another app. */
data class SharedListing(
    val url: String? = null,
    val title: String,
    val price: Money? = null,
)

/** A latitude/longitude pair. */
@Serializable
data class GeoPoint(val lat: Double, val lon: Double)

/** A "City, ST" label parsed from a Marketplace card. */
@Serializable
data class ParsedCity(val name: String, val state: String) {
    /** Returns the lowercase lookup key used by city tables. */
    fun key(): String = "${name.lowercase()}|${state.lowercase()}"
}

/** Lookup tables for city coordinates, optionally split per market (AU, NZ). */
@Serializable
data class CityIndex(
    val points: Map<String, GeoPoint> = emptyMap(),
    val markets: Map<String, Map<String, GeoPoint>> = emptyMap(),
)

/** Result of classifying a listing's city against the operator's area. */
enum class CityStatus(val key: String) {
    IN("in"),
    OUT("out"),
    UNKNOWN("unknown"),
}

/** How already-seen cards are treated. */
enum class SeenMode { FADE, HIDE, OFF }

/** Client-side Marketplace declutter settings. */
@Serializable
data class FilterSettings(
    val blockedWords: List<String> = emptyList(),
    val hideSponsored: Boolean = true,
    val hideShipping: Boolean = true,
    val hideAds: Boolean = true,
    val hideUnknown: Boolean = false,
    val seenMode: SeenMode = SeenMode.FADE,
    val radiusKm: Double = 64.4,
    val graceKm: Double = 24.1,
    val allowGrace: Boolean = true,
    val markets: Set<String> = emptySet(),
)

/** Why a Marketplace card should be hidden. */
enum class HideReason(val key: String) {
    SPONSORED("sponsored"),
    KEYWORD("keyword"),
    SHIPPING("shipping"),
    AD("ad"),
    OUT_OF_RANGE("out-of-range"),
    UNKNOWN_CITY("unknown-city"),
    SEEN("seen"),
}

/**
 * Pure Marketplace parsing and declutter decisions.
 *
 * The decision order and reasons match the original declutter engine, with
 * kilometres instead of miles for the AU/NZ product.
 */
object MarketplaceRules {

    private val cityPattern = Regex("""^(.+?),\s*([A-Za-z]{2,4})$""")

    private val itemPattern = Regex("""/marketplace/item/(\d+)""")

    private val pricePattern = Regex(
        """(?:A\$|\$|AUD\s*)\s*([\d][\d,]*(?:\.\d{1,2})?)""",
        RegexOption.IGNORE_CASE,
    )

    /** Parses "City, ST" into a [ParsedCity], or null when the label does not match. */
    fun parseCity(label: String): ParsedCity? {
        val match = cityPattern.matchEntire(label.trim()) ?: return null
        return ParsedCity(match.groupValues[1].trim(), match.groupValues[2].uppercase())
    }

    /** Returns the great-circle distance in kilometres between two points. */
    fun distanceKm(a: GeoPoint, b: GeoPoint): Double {
        val radius = 6371.0088
        val toRad = Math.PI / 180.0
        val dLat = (b.lat - a.lat) * toRad
        val dLon = (b.lon - a.lon) * toRad
        val lat1 = a.lat * toRad
        val lat2 = b.lat * toRad
        val h = sin(dLat / 2).pow(2) + cos(lat1) * cos(lat2) * sin(dLon / 2).pow(2)
        return 2 * radius * asin(sqrt(h))
    }

    /**
     * Classifies a listing city against the operator's centre.
     *
     * With [FilterSettings.markets] enabled, membership of an enabled market is
     * used instead of distance.
     */
    fun classifyCity(
        listingCity: ParsedCity?,
        center: ParsedCity?,
        index: CityIndex,
        settings: FilterSettings,
    ): CityStatus {
        if (settings.markets.isNotEmpty()) {
            val listingMarket = marketOf(listingCity, index)
            val centerMarket = marketOf(center, index)
            if (listingMarket == null || listingMarket !in settings.markets) return CityStatus.OUT
            return if (centerMarket == listingMarket) CityStatus.IN else CityStatus.OUT
        }
        if (listingCity == null || center == null) return CityStatus.UNKNOWN
        val listingPoint = index.points[listingCity.key()] ?: return CityStatus.UNKNOWN
        val centerPoint = index.points[center.key()] ?: return CityStatus.UNKNOWN
        val limit = settings.radiusKm + if (settings.allowGrace) settings.graceKm else 0.0
        return if (distanceKm(listingPoint, centerPoint) <= limit) CityStatus.IN else CityStatus.OUT
    }

    /** Returns the market code ("AU", "NZ", …) a city belongs to, if any. */
    private fun marketOf(city: ParsedCity?, index: CityIndex): String? {
        if (city == null) return null
        return index.markets.entries.firstOrNull { (_, table) -> city.key() in table }?.key
    }

    /** Returns true when a card is a sponsored/boosted listing. */
    fun isSponsored(cardText: String): Boolean {
        val text = cardText.lowercase()
        return listOf("sponsored", "boosted", "paid partnership", "promoted").any { it in text }
    }

    /** Returns true when a card offers shipping. */
    fun isShipping(cardText: String): Boolean = "ships to you" in cardText.lowercase()

    /** Returns true when a card is an ad from a seller. */
    fun isAd(cardText: String): Boolean = "ad from seller" in cardText.lowercase()

    /** Returns the first blocked keyword present in [cardText], or null. */
    fun hasBlockedKeyword(cardText: String, words: List<String>): String? {
        val lower = cardText.lowercase()
        return words.firstOrNull { it.isNotBlank() && it.lowercase() in lower }
    }

    /**
     * Decides whether a card should be hidden.
     *
     * The order is a behavioural invariant: sponsored, keyword, shipping, ad,
     * out-of-range, unknown city, seen.
     */
    fun decideHide(
        cardText: String,
        settings: FilterSettings,
        cityStatus: CityStatus,
        seenIds: Set<String> = emptySet(),
        itemId: String? = null,
    ): HideReason? {
        if (settings.hideSponsored && isSponsored(cardText)) return HideReason.SPONSORED
        if (hasBlockedKeyword(cardText, settings.blockedWords) != null) return HideReason.KEYWORD
        if (settings.hideShipping && isShipping(cardText)) return HideReason.SHIPPING
        if (settings.hideAds && isAd(cardText)) return HideReason.AD
        if (cityStatus == CityStatus.OUT) return HideReason.OUT_OF_RANGE
        if (cityStatus == CityStatus.UNKNOWN && settings.hideUnknown) return HideReason.UNKNOWN_CITY
        if (itemId != null && itemId in seenIds && settings.seenMode == SeenMode.HIDE) return HideReason.SEEN
        return null
    }

    /**
     * Guesses the appliance category from a listing title.
     *
     * Dishwasher is checked before washer because the word contains it.
     */
    fun categoryFromTitle(title: String): ApplianceCategory {
        val text = title.lowercase()
        return when {
            "dishwasher" in text || "dish washer" in text -> ApplianceCategory.DISHWASHER
            "freezer" in text && "fridge" !in text && "refrigerator" !in text -> ApplianceCategory.FREEZER
            listOf("fridge", "refrigerator").any { it in text } -> ApplianceCategory.FRIDGE
            listOf("washer", "washing machine", "front loader", "top loader").any { it in text } ->
                ApplianceCategory.WASHER
            listOf("dryer", "tumble dryer").any { it in text } -> ApplianceCategory.DRYER
            listOf("oven", "stove", "cooktop").any { it in text } -> ApplianceCategory.OVEN
            else -> ApplianceCategory.GENERIC
        }
    }

    private val urlPattern = Regex("""https?://\S+""")

    /**
     * Parses text shared from another app into a stock draft.
     *
     * Takes the first URL, the first price and the remaining text as the title.
     * Returns null when there is neither a title nor a URL.
     */
    fun listingFromSharedText(text: String): SharedListing? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return null
        val url = urlPattern.find(trimmed)?.value
        val priceMatch = pricePattern.find(trimmed)
        val title = trimmed
            .replace(url ?: "", " ")
            .replace(priceMatch?.value ?: "", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(80)
        if (title.isEmpty() && url == null) return null
        return SharedListing(
            url = url,
            title = title.ifEmpty { "Marketplace find" },
            price = priceMatch?.let { Money.parse(it.groupValues[1]) },
        )
    }

    private val unsupported = Regex(
        """browser (is )?not supported|unsupported browser|update your browser""",
        RegexOption.IGNORE_CASE,
    )

    /**
     * True when the text is Facebook's unsupported-browser page.
     *
     * Such a page must never be imported as stock or trusted as loaded.
     */
    fun isUnsupportedPage(text: String): Boolean = unsupported.containsMatchIn(text)

    private val genericTitles = setOf(
        "facebook", "facebook marketplace", "marketplace", "messenger", "chat", "chats",
        "inbox", "notifications", "selling", "watch", "groups", "reels", "friends",
        "menu", "settings", "log in to facebook", "log into facebook",
        "facebook - log in or sign up",
    )

    /**
     * True when the extracted page is a real listing worth importing.
     *
     * A generic Facebook page (login, marketplace home, unsupported browser)
     * is never a listing, even if it carries a stray price.
     */
    fun looksLikeListing(url: String?, price: Money?, title: String): Boolean {
        if (isUnsupportedPage(title)) return false
        if (title.trim().lowercase() in genericTitles) return false
        if (url?.contains("/marketplace/item/") == true) return true
        return price != null && price.cents > 0
    }

    /** True for Facebook chrome titles that are never a listing name. */
    fun isGenericTitle(title: String): Boolean = title.trim().lowercase() in genericTitles

    /**
     * Resolves the title of an imported listing.
     *
     * Tries the page candidates first, then the first usable line of the page
     * text. Returns null when nothing usable is found.
     */
    fun bestListingTitle(candidates: List<String>, text: String, url: String?): String? {
        candidates
            .map { cleanTitle(it) }
            .firstOrNull { it.isNotEmpty() && !isGenericTitle(it) && !isUnsupportedPage(it) }
            ?.let { return it }
        val card = parseCard(text, url.orEmpty())?.title ?: return null
        return card.takeIf { it.isNotBlank() && !isGenericTitle(it) && !isUnsupportedPage(it) }
    }

    /**
     * Extracts a listing name from a Facebook page title such as
     * "(17) Marketplace - high end gaming pc | Facebook".
     */
    fun listingTitleFromDocumentTitle(raw: String): String? {
        val text = cleanTitle(raw)
            .replace(Regex("""^\(?\d+\)?\s*"""), "")
            .removePrefix("Marketplace - ")
            .removePrefix("Marketplace \u00b7 ")
            .trim()
        return text.takeIf { it.isNotEmpty() && !isGenericTitle(it) && !isUnsupportedPage(it) }
    }

    /** Trims Facebook's page-title suffixes from a listing title. */
    fun cleanTitle(raw: String): String = raw
        .substringBefore(" | Facebook")
        .substringBefore(" - Facebook")
        .trim()

    /** Extracts `/marketplace/item/<id>` from text, or null. */
    fun itemIdFrom(text: String): String? = itemPattern.find(text)?.groupValues?.get(1)

    /** Parses the first currency amount in [text] (e.g. "A$1,200" or "$120.50"). */
    fun parsePrice(text: String): Money? {
        val match = pricePattern.find(text) ?: return null
        return Money.parse(match.groupValues[1])
    }

    /**
     * Parses one raw Marketplace card into a [MarketplaceCard].
     *
     * Title is the first line that is neither a price nor a city; price and city
     * are the first parseable lines. Returns null without an item id.
     */
    fun parseCard(text: String, url: String): MarketplaceCard? {
        val itemId = itemIdFrom(url) ?: itemIdFrom(text) ?: return null
        val lines = text.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
        val price = lines.firstNotNullOfOrNull { parsePrice(it) }
        val city = lines.firstNotNullOfOrNull { parseCity(it) }
        val title = lines.firstOrNull { parsePrice(it) == null && parseCity(it) == null }
            ?: lines.firstOrNull()
            ?: "Marketplace item"
        return MarketplaceCard(
            itemId = itemId,
            title = title,
            price = price,
            city = city?.let { "${it.name}, ${it.state}" },
            url = url,
            text = text,
        )
    }
}
