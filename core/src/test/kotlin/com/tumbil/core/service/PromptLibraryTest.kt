package com.tumbil.core.service

import com.tumbil.core.TestWorld
import com.tumbil.core.model.PromptSnippet
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Saving and reusing Copilot prompts. */
class PromptLibraryTest {

    private val world = TestWorld()

    @Test
    fun `save stores a trimmed snippet`() {
        val snippet = world.promptLibrary.save("  Price check  ", "  What is this worth?  ")
        assertEquals("Price check", snippet.title)
        assertEquals("What is this worth?", snippet.body)
        assertEquals(1, world.promptLibrary.all().size)
    }

    @Test
    fun `saving the same title replaces it`() {
        val first = world.promptLibrary.save("Price check", "old")
        val second = world.promptLibrary.save("price CHECK", "new")
        assertEquals(first.id, second.id)
        assertEquals(1, world.promptLibrary.all().size)
        assertEquals("new", world.promptLibrary.all().single().body)
    }

    @Test
    fun `search matches title and body`() {
        world.promptLibrary.save("Price check", "What is this worth?")
        world.promptLibrary.save("Buyer reply", "Yes it is still available")
        assertEquals(1, world.promptLibrary.search("worth").size)
        assertEquals(1, world.promptLibrary.search("reply").size)
        assertEquals(2, world.promptLibrary.search("").size)
        assertTrue(world.promptLibrary.search("zzz").isEmpty())
    }

    @Test
    fun `delete removes one`() {
        val snippet = world.promptLibrary.save("One", "Body")
        world.promptLibrary.delete(snippet.id)
        assertTrue(world.promptLibrary.all().isEmpty())
    }

    @Test
    fun `blank values are rejected`() {
        assertThrows(IllegalArgumentException::class.java) { world.promptLibrary.save("", "Body") }
        assertThrows(IllegalArgumentException::class.java) { world.promptLibrary.save("Title", "  ") }
    }

    @Test
    fun `snippets round-trip through the backup bundle`() {
        val snippet = PromptSnippet("p1", "Title", "Body", com.tumbil.core.Fixtures.at)
        val bundle = com.tumbil.core.backup.BackupBundle(exportedAt = com.tumbil.core.Fixtures.at, prompts = listOf(snippet))
        assertEquals(listOf(snippet), bundle.prompts)
    }
}
