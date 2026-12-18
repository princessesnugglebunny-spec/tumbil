package com.tumbil.core.rules

import com.tumbil.core.model.ApplianceCategory
import com.tumbil.core.model.Money
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Agent-assisted import drafts. */
class StockDraftRulesTest {

    private val fallback = ImportDraft(
        title = "Westinghouse fridge",
        price = Money.of(200),
        category = ApplianceCategory.FRIDGE,
        location = "Traralgon, VIC",
        sourceUrl = "https://www.facebook.com/marketplace/item/1",
    )

    @Test
    fun `a valid reply fills the draft`() {
        val reply = """
            ```json
            {"title":"Westinghouse 350L fridge","price":450,"category":"washer",
             "location":"Morwell, VIC","model":"WBB3700","condition":"used","notes":"door seal replaced"}
            ```
        """.trimIndent()
        val draft = StockDraftRules.fromAgentReply(reply, fallback)
        assertEquals("Westinghouse 350L fridge", draft.title)
        assertEquals(Money.of(450), draft.price)
        assertEquals(ApplianceCategory.WASHER, draft.category)
        assertEquals("Morwell, VIC", draft.location)
        assertEquals("WBB3700", draft.model)
        assertEquals("used", draft.condition)
        assertEquals("door seal replaced", draft.notes)
        assertEquals(fallback.sourceUrl, draft.sourceUrl)
    }

    @Test
    fun `garbage keeps the fallback`() {
        assertEquals(fallback, StockDraftRules.fromAgentReply("I could not read it.", fallback))
        assertEquals(fallback, StockDraftRules.fromAgentReply("""{"title":""}""", fallback))
    }

    @Test
    fun `generic titles are rejected`() {
        val draft = StockDraftRules.fromAgentReply("""{"title":"Marketplace"}""", fallback)
        assertEquals(fallback.title, draft.title)
        val unsupported = StockDraftRules.fromAgentReply("""{"title":"This browser is not supported"}""", fallback)
        assertEquals(fallback.title, unsupported.title)
    }

    @Test
    fun `a missing or zero price keeps the fallback`() {
        assertEquals(Money.of(200), StockDraftRules.fromAgentReply("""{"price":null}""", fallback).price)
        assertEquals(Money.of(200), StockDraftRules.fromAgentReply("""{"price":""}""", fallback).price)
        assertEquals(Money.of(275), StockDraftRules.fromAgentReply("""{"price":"${'$'}275"}""", fallback).price)
    }

    @Test
    fun `an unknown category is inferred from the title`() {
        val draft = StockDraftRules.fromAgentReply(
            """{"title":"Bosch dishwasher","category":"spacecraft"}""",
            fallback,
        )
        assertEquals(ApplianceCategory.DISHWASHER, draft.category)
    }

    @Test
    fun `the prompt carries the text and the categories`() {
        val prompt = StockDraftRules.prompt("Westinghouse fridge A\$200")
        assertTrue(prompt.contains("Westinghouse fridge"))
        assertTrue(prompt.contains("fridge"))
        assertTrue(prompt.contains("JSON"))
    }

    @Test
    fun `the summary names the draft`() {
        assertTrue(fallback.summary().contains("Westinghouse fridge"))
        assertTrue(fallback.summary().contains("A\$200.00"))
    }
}
