package com.tumbil.core.agent

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Side-effecting chains: order, blocking, idempotency and undo. */
class ActionChainRunnerTest {

    /** A mutable sale world the steps act on. */
    private class World {
        var sold = false
        var warranty: String? = null
        var runs = 0
    }

    private fun saleChain(world: World) = ActionChain(
        id = "close.sale",
        name = "Close the sale",
        version = 1,
        steps = listOf(
            ActionStep(
                id = "sold",
                label = "Mark sold",
                requires = { if (world.sold) "Already sold" else null },
                run = {
                    world.sold = true
                    world.runs++
                    Effect("Marked the stock sold") { world.sold = false }
                },
            ),
            ActionStep(
                id = "warranty",
                label = "Create warranty",
                requires = { if (!world.sold) "Sell the stock first" else null },
                run = {
                    world.warranty = "90 days"
                    world.runs++
                    Effect("Warranty for 90 days") { world.warranty = null }
                },
            ),
        ),
    )

    @Test
    fun `dry run changes nothing`() {
        val world = World()
        val plan = ActionChainRunner().dryRun(saleChain(world))
        assertFalse(plan.blocked)
        assertEquals(listOf("sold", "warranty"), plan.steps.map { it.stepId })
        assertEquals("Blocked now: Sell the stock first", plan.steps[1].change)
        assertFalse(world.sold)
        assertEquals(0, world.runs)
    }

    @Test
    fun `run applies the steps in order`() {
        val world = World()
        val run = ActionChainRunner().run(saleChain(world), "tap-1")
        assertTrue(run.completed)
        assertNull(run.blockedBy)
        assertTrue(world.sold)
        assertEquals("90 days", world.warranty)
        assertEquals(listOf("sold", "warranty"), run.applied.map { it.stepId })
        assertEquals(listOf("Marked the stock sold", "Warranty for 90 days"), run.applied.map { it.description })
    }

    @Test
    fun `a blocked step stops the chain`() {
        val world = World().apply { warranty = "existing" }
        val chain = ActionChain(
            id = "warranty.only",
            name = "Warranty only",
            version = 1,
            steps = listOf(
                ActionStep(
                    id = "warranty",
                    label = "Create warranty",
                    requires = { if (world.warranty != null) "Warranty already exists" else null },
                    run = { Effect("Warranty") {} },
                ),
            ),
        )
        val run = ActionChainRunner().run(chain, "tap-2")
        assertFalse(run.completed)
        assertEquals("warranty", run.blockedBy?.stepId)
        assertEquals("Warranty already exists", run.blockedBy?.reason)
    }

    @Test
    fun `the same key runs once`() {
        val world = World()
        val runner = ActionChainRunner()
        val first = runner.run(saleChain(world), "tap-3")
        val second = runner.run(saleChain(world), "tap-3")
        assertEquals(first, second)
        assertEquals(2, world.runs)
    }

    @Test
    fun `undo reverses newest first and allows a rerun`() {
        val world = World()
        val runner = ActionChainRunner()
        val run = runner.run(saleChain(world), "tap-4")
        runner.undo(run)
        assertFalse(world.sold)
        assertNull(world.warranty)
        assertTrue(runner.keys().isEmpty())

        runner.run(saleChain(world), "tap-4")
        assertEquals(4, world.runs)
    }

    @Test
    fun `a key cannot be reused by another chain`() {
        val world = World()
        val runner = ActionChainRunner()
        runner.run(saleChain(world), "tap-5")
        val other = ActionChain(
            "other", "Other", 1,
            listOf(ActionStep("x", "X", run = { Effect("x") {} })),
        )
        assertThrows(IllegalArgumentException::class.java) { runner.run(other, "tap-5") }
    }

    @Test
    fun `duplicate steps are rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            ActionChain(
                "dup", "Dup", 1,
                listOf(
                    ActionStep("a", "A", run = { Effect("a") {} }),
                    ActionStep("a", "B", run = { Effect("b") {} }),
                ),
            )
        }
    }
}
