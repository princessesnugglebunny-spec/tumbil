package com.tumbil.core.service

import com.tumbil.core.TestWorld
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Remembered links between things. */
class MemoryGraphServiceTest {

    private val world = TestWorld()

    @Test
    fun `remember is idempotent and builds nodes`() {
        val edge = world.memoryGraph.remember("Westinghouse fridge", "takes part", "door seal")
        world.memoryGraph.remember("westinghouse  FRIDGE", "takes part", "Door Seal")
        val graph = world.memoryGraph.graph()
        assertEquals(2, graph.nodes.size)
        assertEquals(1, graph.edges.size)
        assertEquals(edge.id, graph.edges.single().id)
    }

    @Test
    fun `context finds linked facts by query`() {
        world.memoryGraph.remember("Westinghouse fridge", "takes part", "door seal")
        world.memoryGraph.remember("Sam", "bought", "Westinghouse fridge")
        val lines = world.memoryGraph.contextFor("fridge")
        assertEquals(2, lines.size)
        assertTrue(lines.any { it.contains("takes part") })
        assertTrue(lines.any { it.contains("bought") })
    }

    @Test
    fun `unrelated or tiny queries are empty`() {
        world.memoryGraph.remember("Westinghouse fridge", "takes part", "door seal")
        assertTrue(world.memoryGraph.contextFor("dishwasher").isEmpty())
        assertTrue(world.memoryGraph.contextFor("a").isEmpty())
    }

    @Test
    fun `forget removes one link but keeps nodes`() {
        val edge = world.memoryGraph.remember("A", "rel", "B")
        world.memoryGraph.forget(edge.id)
        assertTrue(world.memoryGraph.graph().edges.isEmpty())
        assertEquals(2, world.memoryGraph.graph().nodes.size)
    }

    @Test
    fun `blank parts are rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            world.memoryGraph.remember("", "rel", "B")
        }
        assertThrows(IllegalArgumentException::class.java) {
            world.memoryGraph.remember("A", " ", "B")
        }
    }
}
