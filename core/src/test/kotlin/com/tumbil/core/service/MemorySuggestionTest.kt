package com.tumbil.core.service

import com.tumbil.core.TestWorld
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Memory suggestions queued from chat and reviewed by the operator. */
class MemorySuggestionTest {

    private val world = TestWorld()

    @Test
    fun `a fact in chat is queued, then accepted`() {
        val queued = world.agent.suggestMemory("my labour rate is 30")
        assertEquals(1, queued.size)
        assertEquals("labour_rate", queued.single().key)
        assertEquals(1, world.agent.memoryCandidates().size)

        val fact = world.agent.acceptMemoryCandidate(queued.single().id)
        assertEquals("labour_rate", fact.key)
        assertEquals("30", fact.value)
        assertTrue(world.agent.memoryCandidates().isEmpty())
        assertEquals(1, world.agent.memory().size)
    }

    @Test
    fun `known and queued facts are not suggested twice`() {
        world.agent.remember("labour_rate", "30")
        assertTrue(world.agent.suggestMemory("my labour rate is 30").isEmpty())
        assertEquals(1, world.agent.suggestMemory("my door seal supplier is Bunnings").size)
        assertTrue(world.agent.suggestMemory("my door seal supplier is Bunnings").isEmpty())
    }

    @Test
    fun `rejecting drops the suggestion`() {
        val queued = world.agent.suggestMemory("my rate is 25").single()
        world.agent.rejectMemoryCandidate(queued.id)
        assertTrue(world.agent.memoryCandidates().isEmpty())
        assertTrue(world.agent.memory().isEmpty())
    }

    @Test
    fun `accepting an unknown suggestion fails`() {
        assertThrows(IllegalArgumentException::class.java) {
            world.agent.acceptMemoryCandidate("missing")
        }
    }
}
