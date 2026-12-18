package com.tumbil.core.rules

import com.tumbil.core.model.ApplianceCategory
import com.tumbil.core.model.Money
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Marketplace parsing and declutter decisions. */
class MarketplaceRulesTest {

    private val sydney = ParsedCity("Sydney", "NSW")
    private val melbourne = ParsedCity("Melbourne", "VIC")
    private val index = CityIndex(
        points = mapOf(
            "sydney|nsw" to GeoPoint(-33.8688, 151.2093),
            "melbourne|vic" to GeoPoint(-37.8136, 144.9631),
        ),
        markets = mapOf(
            "AU" to mapOf("sydney|nsw" to GeoPoint(-33.8688, 151.2093)),
            "NZ" to mapOf("auckland|nz" to GeoPoint(-36.8485, 174.7633)),
        ),
    )

    @Test
    fun `parses a city label`() {
        assertEquals(sydney, MarketplaceRules.parseCity(" Sydney, NSW "))
        assertNull(MarketplaceRules.parseCity("Sydney NSW 2000"))
    }

    @Test
    fun `distance between Sydney and Melbourne is about 713 km`() {
        val distance = MarketplaceRules.distanceKm(
            index.points.getValue("sydney|nsw"),
            index.points.getValue("melbourne|vic"),
        )
        assertTrue(distance in 705.0..720.0, "was $distance")
    }

    @Test
    fun `distance classification respects radius plus grace`() {
        val settings = FilterSettings(radiusKm = 800.0, graceKm = 0.0, allowGrace = false)
        assertEquals(CityStatus.IN, MarketplaceRules.classifyCity(melbourne, sydney, index, settings))
        val tight = settings.copy(radiusKm = 100.0)
        assertEquals(CityStatus.OUT, MarketplaceRules.classifyCity(melbourne, sydney, index, tight))
    }

    @Test
    fun `unknown cities classify as unknown without markets`() {
        val unknown = ParsedCity("Nowhere", "XX")
        assertEquals(
            CityStatus.UNKNOWN,
            MarketplaceRules.classifyCity(unknown, sydney, index, FilterSettings()),
        )
    }

    @Test
    fun `market mode classifies by membership`() {
        val settings = FilterSettings(markets = setOf("AU"))
        assertEquals(CityStatus.IN, MarketplaceRules.classifyCity(sydney, sydney, index, settings))
        assertEquals(CityStatus.OUT, MarketplaceRules.classifyCity(melbourne, sydney, index, settings))
        val nzCentre = ParsedCity("Auckland", "NZ")
        assertEquals(CityStatus.OUT, MarketplaceRules.classifyCity(sydney, nzCentre, index, settings))
    }

    @Test
    fun `hide decisions follow the documented order`() {
        val settings = FilterSettings(blockedWords = listOf("ships"))
        assertEquals(
            HideReason.SPONSORED,
            MarketplaceRules.decideHide("Sponsored ships to you", settings, CityStatus.IN),
        )
        assertEquals(
            HideReason.KEYWORD,
            MarketplaceRules.decideHide("ships to you", settings.copy(hideSponsored = false), CityStatus.IN),
        )
        assertEquals(
            HideReason.SHIPPING,
            MarketplaceRules.decideHide("ships to you", settings.copy(blockedWords = emptyList()), CityStatus.IN),
        )
        assertEquals(
            HideReason.AD,
            MarketplaceRules.decideHide("Ad from seller", FilterSettings(), CityStatus.IN),
        )
        assertEquals(
            HideReason.OUT_OF_RANGE,
            MarketplaceRules.decideHide("Fridge", FilterSettings(), CityStatus.OUT),
        )
        assertEquals(
            HideReason.UNKNOWN_CITY,
            MarketplaceRules.decideHide("Fridge", FilterSettings(hideUnknown = true), CityStatus.UNKNOWN),
        )
        assertNull(MarketplaceRules.decideHide("Fridge", FilterSettings(), CityStatus.IN))
    }

    @Test
    fun `seen items hide only in hide mode`() {
        val seen = setOf("42")
        assertEquals(
            HideReason.SEEN,
            MarketplaceRules.decideHide("Fridge", FilterSettings(seenMode = SeenMode.HIDE), CityStatus.IN, seen, "42"),
        )
        assertNull(
            MarketplaceRules.decideHide("Fridge", FilterSettings(seenMode = SeenMode.FADE), CityStatus.IN, seen, "42"),
        )
    }

    @Test
    fun `extracts item id and price`() {
        assertEquals("123", MarketplaceRules.itemIdFrom("https://m.facebook.com/marketplace/item/123/"))
        assertEquals(Money.of(1200), MarketplaceRules.parsePrice("A$1,200"))
        assertEquals(Money.of(120, 50), MarketplaceRules.parsePrice("$120.50"))
        assertNull(MarketplaceRules.parsePrice("3 beds"))
    }

    @Test
    fun `parses a raw card`() {
        val text = """
            Westinghouse 350L fridge
            A$250
            Sydney, NSW
            Sponsored
        """.trimIndent()
        val card = MarketplaceRules.parseCard(text, "https://www.facebook.com/marketplace/item/9")
        assertEquals("9", card!!.itemId)
        assertEquals("Westinghouse 350L fridge", card.title)
        assertEquals(Money.of(250), card.price)
        assertEquals("Sydney, NSW", card.city)
    }

    @Test
    fun `category is inferred from the title`() {
        assertEquals(ApplianceCategory.DISHWASHER, MarketplaceRules.categoryFromTitle("Bosch dishwasher, quiet"))
        assertEquals(ApplianceCategory.WASHER, MarketplaceRules.categoryFromTitle("Fisher and Paykel 8kg washing machine"))
        assertEquals(ApplianceCategory.FREEZER, MarketplaceRules.categoryFromTitle("Chest freezer 200L"))
        assertEquals(ApplianceCategory.FRIDGE, MarketplaceRules.categoryFromTitle("Westinghouse fridge freezer"))
        assertEquals(ApplianceCategory.DRYER, MarketplaceRules.categoryFromTitle("Heat pump dryer"))
        assertEquals(ApplianceCategory.OVEN, MarketplaceRules.categoryFromTitle("Electric wall oven"))
        assertEquals(ApplianceCategory.GENERIC, MarketplaceRules.categoryFromTitle("Assorted bits"))
    }

    @Test
    fun `shared text becomes a stock draft`() {
        val shared = MarketplaceRules.listingFromSharedText(
            "Westinghouse 350L fridge A\$250\nhttps://www.facebook.com/marketplace/item/9",
        )!!
        assertEquals("Westinghouse 350L fridge", shared.title)
        assertEquals(Money.of(250), shared.price)
        assertEquals("https://www.facebook.com/marketplace/item/9", shared.url)
    }

    @Test
    fun `a shared url alone still works and empty text does not`() {
        val shared = MarketplaceRules.listingFromSharedText("https://www.facebook.com/marketplace/item/9")!!
        assertEquals("Marketplace find", shared.title)
        assertEquals(null, shared.price)
        org.junit.jupiter.api.Assertions.assertNull(MarketplaceRules.listingFromSharedText("   "))
    }

    @Test
    fun `unsupported browser pages are recognised`() {
        assertTrue(MarketplaceRules.isUnsupportedPage("This browser is not supported"))
        assertTrue(MarketplaceRules.isUnsupportedPage("Unsupported Browser - please use the app"))
        assertTrue(MarketplaceRules.isUnsupportedPage("Please update your browser to continue"))
        assertEquals(false, MarketplaceRules.isUnsupportedPage("Westinghouse fridge A\$250 Sydney, NSW"))
    }

    @Test
    fun `listing detection needs a title and an item url or price`() {
        assertTrue(MarketplaceRules.looksLikeListing("https://www.facebook.com/marketplace/item/1", null, "Westinghouse fridge"))
        assertTrue(MarketplaceRules.looksLikeListing(null, Money.of(250), "Fridge"))
        assertEquals(false, MarketplaceRules.looksLikeListing(null, null, "Fridge"))
        assertEquals(false, MarketplaceRules.looksLikeListing("https://www.facebook.com/marketplace/", null, "Facebook Marketplace"))
        assertEquals(false, MarketplaceRules.looksLikeListing("https://www.facebook.com/login/", null, "Log in to Facebook"))
        assertEquals(false, MarketplaceRules.looksLikeListing("https://www.facebook.com/marketplace/item/1", Money.of(10), "This browser is not supported"))
        assertEquals(false, MarketplaceRules.looksLikeListing("https://www.facebook.com/messages/", Money.ZERO, "Chats"))
        assertEquals(false, MarketplaceRules.looksLikeListing(null, Money.ZERO, "Fridge"))
    }

    @Test
    fun `titles lose the facebook suffix`() {
        assertEquals("Westinghouse fridge", MarketplaceRules.cleanTitle("Westinghouse fridge | Facebook"))
        assertEquals("Fridge", MarketplaceRules.cleanTitle("  Fridge - Facebook "))
    }

    @Test
    fun `the best title skips chrome and falls back to the card text`() {
        assertEquals(
            "Westinghouse fridge",
            MarketplaceRules.bestListingTitle(
                listOf("Marketplace", "Westinghouse fridge | Facebook"),
                text = "Westinghouse fridge\nA\$250\nTraralgon, VIC",
                url = "https://www.facebook.com/marketplace/item/1",
            ),
        )
        assertEquals(
            "Bosch washer",
            MarketplaceRules.bestListingTitle(
                listOf("Marketplace"),
                text = "Bosch washer\nA\$180",
                url = "https://www.facebook.com/marketplace/item/2",
            ),
        )
        assertEquals(
            null,
            MarketplaceRules.bestListingTitle(listOf("Chats"), text = "Chats\nA\$0.00", url = null),
        )
    }

    @Test
    fun `a listing name comes out of the document title`() {
        assertEquals(
            "high end gaming pc",
            MarketplaceRules.listingTitleFromDocumentTitle("(17) Marketplace - high end gaming pc | Facebook"),
        )
        assertEquals(
            "Westinghouse fridge",
            MarketplaceRules.listingTitleFromDocumentTitle("Marketplace - Westinghouse fridge | Facebook"),
        )
        assertEquals(null, MarketplaceRules.listingTitleFromDocumentTitle("Facebook Marketplace | Facebook"))
        assertEquals(null, MarketplaceRules.listingTitleFromDocumentTitle("(13) Marketplace | Facebook"))
    }

    @Test
    fun `price parsing handles common marketplace text`() {
        assertEquals(Money.of(1200), MarketplaceRules.parsePrice("A\$1,200"))
        assertEquals(Money.ZERO, MarketplaceRules.parsePrice("\$0.00"))
        assertEquals(Money.of(250), MarketplaceRules.parsePrice("A\$ 250"))
        assertEquals(null, MarketplaceRules.parsePrice("Free"))
        assertEquals(null, MarketplaceRules.parsePrice("Price on request"))
        assertEquals(null, MarketplaceRules.parsePrice("250"))
    }
}
