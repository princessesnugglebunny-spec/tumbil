package com.tumbil.core.rules

import com.tumbil.core.Fixtures
import com.tumbil.core.model.ListingDraft
import com.tumbil.core.model.Money
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Marketplace publish payload rules. */
class PublishRulesTest {

    private fun draft(
        title: String = "Westinghouse fridge | Used | Fridge | Tested (A$450)",
        price: Money? = Money.of(450),
        description: String = "Good working fridge.",
    ) = ListingDraft(
        id = "l1",
        jobId = "j1",
        stockItemId = "s1",
        title = title,
        description = description,
        price = price,
        createdAt = Fixtures.at,
    )

    @Test
    fun `builds a payload with a plain price`() {
        val payload = PublishRules.build(draft(), listOf("/photos/front.jpg"))
        assertEquals("450", payload.priceText)
        assertEquals(listOf("/photos/front.jpg"), payload.photoPaths)
        assertTrue(PublishRules.validate(payload).isEmpty())
    }

    @Test
    fun `truncates an over-long title`() {
        val payload = PublishRules.build(draft(title = "x".repeat(200)), emptyList())
        assertEquals(PublishRules.MAX_TITLE, payload.title.length)
    }

    @Test
    fun `requires a price`() {
        assertThrows(IllegalArgumentException::class.java) {
            PublishRules.build(draft(price = null), emptyList())
        }
    }

    @Test
    fun `validation names every problem`() {
        val problems = PublishRules.validate(
            PublishPayload(title = " ", priceText = "0", description = "", photoPaths = emptyList()),
        )
        assertEquals(4, problems.size)
        assertTrue(problems.any { it.contains("Title") })
        assertTrue(problems.any { it.contains("Price") })
        assertTrue(problems.any { it.contains("Description") })
        assertTrue(problems.any { it.contains("photo") })
    }

    @Test
    fun `json carries the payload fields`() {
        val json = PublishRules.toJson(PublishRules.build(draft(), listOf("/p.jpg")))
        assertTrue(json.contains("\"title\""))
        assertTrue(json.contains("\"priceText\":\"450\""))
        assertTrue(json.contains("/p.jpg"))
    }

    @Test
    fun `plain money formatting`() {
        assertEquals("450", Money.of(450).plain())
        assertEquals("1234.50", Money(123450).plain())
        assertEquals("-5.05", Money(-505).plain())
    }
}
