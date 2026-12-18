package com.tumbil.core.agent

import com.tumbil.core.Fixtures
import com.tumbil.core.backup.BackupBundle
import com.tumbil.core.model.ActionProposal
import com.tumbil.core.model.Money
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** What an approval will change. */
class ProposalPreviewTest {

    private val stock = Fixtures.stock()
    private val job = Fixtures.job()
    private val data = BackupBundle(exportedAt = Fixtures.at, stock = listOf(stock), jobs = listOf(job))

    private fun proposal(tool: String, args: Map<String, String>) =
        ActionProposal(id = "p1", runId = null, toolName = tool, summary = tool, arguments = args, createdAt = Fixtures.at)

    @Test
    fun `a price change shows both sides`() {
        val text = ProposalPreview.describe(
            proposal("stock.setPrice", mapOf("id" to stock.id, "price" to "500")),
            data,
        )
        assertTrue(text.contains("A$450.00"), text)
        assertTrue(text.contains("A$500.00"), text)
        assertTrue(text.contains("Westinghouse 350L fridge"), text)
    }

    @Test
    fun `a stage move shows the next stage`() {
        val text = ProposalPreview.describe(proposal("job.advance", mapOf("id" to job.id)), data)
        assertTrue(text.contains("Received"))
        assertTrue(text.contains("Diagnosing"))
    }

    @Test
    fun `other tools get a readable line`() {
        assertTrue(
            ProposalPreview.describe(proposal("deal.create", mapOf("buyer" to "Sam", "category" to "fridge")), data)
                .contains("Sam"),
        )
        assertTrue(
            ProposalPreview.describe(proposal("stock.add", mapOf("name" to "Fridge", "cost" to "120")), data)
                .contains("A$120.00"),
        )
        assertEquals(
            "q=fridge",
            ProposalPreview.describe(proposal("mystery.tool", mapOf("q" to "fridge")), data),
        )
        assertEquals(
            "No arguments",
            ProposalPreview.describe(proposal("mystery.tool", emptyMap()), data),
        )
    }

    @Test
    fun `a missing record degrades to the id`() {
        val text = ProposalPreview.describe(
            proposal("stock.setPrice", mapOf("id" to "missing", "price" to "10")),
            data,
        )
        assertTrue(text.startsWith("missing:"))
    }
}
