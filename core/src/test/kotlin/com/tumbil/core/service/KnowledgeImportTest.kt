package com.tumbil.core.service

import com.tumbil.core.TestWorld
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/** Importing files into knowledge with similarity replacement. */
class KnowledgeImportTest {

    private val world = TestWorld()

    @Test
    fun `a near-duplicate replaces the old document in place`() {
        val first = world.knowledge.addDocument(
            "Manual",
            "door seal drain pump thermostat compressor relay",
        )
        val result = world.knowledge.importDocument(
            "Manual v2",
            "door seal drain pump thermostat compressor",
        )
        assertEquals(first.id, result.document.id)
        assertEquals("Manual v2", result.document.title)
        assertEquals(first.id, result.replaced!!.id)
        assertEquals(1, world.knowledge.documents().size)
    }

    @Test
    fun `an unrelated file is added`() {
        world.knowledge.addDocument("Manual", "door seal drain pump")
        val result = world.knowledge.importDocument("Bike", "handlebar brake cable chain")
        assertNull(result.replaced)
        assertEquals(2, world.knowledge.documents().size)
    }

    @Test
    fun `forceNew keeps both copies`() {
        world.knowledge.addDocument("Manual", "door seal drain pump")
        world.knowledge.importDocument("Manual again", "door seal drain pump", forceNew = true)
        assertEquals(2, world.knowledge.documents().size)
    }
}
