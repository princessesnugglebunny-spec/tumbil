package com.tumbil.core.agent

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Deterministic chain runs, dry runs, blocking and idempotency. */
class ChainRunnerTest {

    /** A tiny sale world the chain transitions over. */
    private data class World(
        val dealWon: Boolean = false,
        val stockSold: Boolean = false,
        val warranty: String? = null,
        val invoice: String? = null,
        val log: List<String> = emptyList(),
    )

    private fun saleChain(): Chain<World> = Chain(
        id = "close.sale",
        name = "Close the sale",
        version = 2,
        steps = listOf(
            ChainStep<World>(
                id = "sold",
                label = "Mark stock sold",
                preview = { "Mark stock sold" },
                apply = { it.copy(stockSold = true, log = it.log + "sold") },
                requires = { if (!it.dealWon) "Win the deal first" else null },
            ),
            ChainStep<World>(
                id = "warranty",
                label = "Create warranty",
                preview = { "Warranty for ${it.invoice ?: "the sale"}" },
                apply = { it.copy(warranty = "90 days", log = it.log + "warranty") },
                requires = { if (!it.stockSold) "Sell the stock first" else null },
            ),
            ChainStep<World>(
                id = "invoice",
                label = "Draft invoice",
                preview = { "Draft the GST invoice" },
                apply = { it.copy(invoice = "INV-1", log = it.log + "invoice") },
            ),
        ),
    )

    @Test
    fun `dry run previews every step and applies nothing`() {
        val plan = ChainRunner<World>().dryRun(saleChain(), World(dealWon = true))
        assertFalse(plan.blocked)
        assertEquals(listOf("sold", "warranty", "invoice"), plan.steps.map { it.stepId })
        assertEquals("Warranty for the sale", plan.steps[1].change)
    }

    @Test
    fun `dry run stops at the first blocked step`() {
        val plan = ChainRunner<World>().dryRun(saleChain(), World(dealWon = false))
        assertTrue(plan.blocked)
        assertEquals(listOf("sold"), plan.steps.map { it.stepId })
        assertEquals("Blocked: Win the deal first", plan.steps.single().change)
    }

    @Test
    fun `run applies every step in order and records undo`() {
        val run = ChainRunner<World>().run(saleChain(), World(dealWon = true), key = "tap-1")
        assertTrue(run.completed)
        assertNull(run.blockedBy)
        assertTrue(run.context.stockSold)
        assertEquals("90 days", run.context.warranty)
        assertEquals("INV-1", run.context.invoice)
        assertEquals(listOf("sold", "warranty", "invoice"), run.applied)
        assertEquals(listOf("sold", "warranty", "invoice"), run.undo.map { it.stepId })
        assertEquals(
            listOf(
                World(dealWon = true),
                World(dealWon = true, stockSold = true, log = listOf("sold")),
                World(dealWon = true, stockSold = true, warranty = "90 days", log = listOf("sold", "warranty")),
            ),
            run.undoContexts().reversed(),
        )
    }

    @Test
    fun `a blocked run reports the step`() {
        val blockedChain: Chain<World> = Chain(
            id = "warranty.only",
            name = "Warranty only",
            version = 1,
            steps = listOf(
                ChainStep<World>(
                    id = "warranty",
                    label = "Create warranty",
                    preview = { "Warranty" },
                    apply = { it.copy(warranty = "90 days") },
                    requires = { if (it.warranty != null) "Warranty already exists" else null },
                ),
            ),
        )
        val blocked = ChainRunner<World>().run(blockedChain, World(warranty = "90 days"), key = "tap-3")
        assertFalse(blocked.completed)
        assertEquals("warranty", blocked.blockedBy?.stepId)
        assertEquals("Warranty already exists", blocked.blockedBy?.reason)
        assertTrue(blocked.undo.isEmpty())
    }

    @Test
    fun `the same key runs once`() {
        val runner = ChainRunner<World>()
        val first = runner.run(saleChain(), World(dealWon = true), key = "tap-4")
        val second = runner.run(saleChain(), World(dealWon = true, invoice = "OTHER"), key = "tap-4")
        assertEquals(first, second)
        assertEquals("INV-1", second.context.invoice)
        assertEquals(listOf("tap-4"), runner.keys())

        runner.clear()
        assertTrue(runner.keys().isEmpty())
    }

    @Test
    fun `a key cannot be reused by another chain`() {
        val runner = ChainRunner<World>()
        runner.run(saleChain(), World(dealWon = true), key = "tap-5")
        val other: Chain<World> = Chain(
            "other", "Other", 1,
            listOf(ChainStep<World>("x", "X", { "x" }, { it })),
        )
        assertThrows(IllegalArgumentException::class.java) {
            runner.run(other, World(), key = "tap-5")
        }
    }

    @Test
    fun `chains reject duplicate steps and empty ids`() {
        assertThrows(IllegalArgumentException::class.java) {
            Chain<World>(
                "dup", "Dup", 1,
                listOf(
                    ChainStep<World>("a", "A", { "a" }, { it }),
                    ChainStep<World>("a", "B", { "b" }, { it }),
                ),
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            Chain<World>("", "Empty", 1, listOf(ChainStep<World>("a", "A", { "a" }, { it })))
        }
    }
}
