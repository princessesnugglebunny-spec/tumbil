package com.tumbil.core.rules

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Orphaned media selection. */
class MediaGcRulesTest {

    @Test
    fun `referenced files are kept`() {
        val files = listOf("/photos/a.jpg", "/photos/b.jpg", "/photos/c.jpg")
        val referenced = setOf("/photos/a.jpg", "/photos/c.jpg")
        assertEquals(listOf("/photos/b.jpg"), MediaGcRules.orphans(files, referenced))
    }

    @Test
    fun `nothing to keep means everything goes`() {
        assertEquals(listOf("/photos/a.jpg"), MediaGcRules.orphans(listOf("/photos/a.jpg"), emptySet()))
    }

    @Test
    fun `references to missing files are harmless`() {
        assertTrue(MediaGcRules.orphans(emptyList(), setOf("/photos/gone.jpg")).isEmpty())
        assertTrue(MediaGcRules.orphans(listOf("/photos/a.jpg"), setOf("/photos/a.jpg")).isEmpty())
    }
}
