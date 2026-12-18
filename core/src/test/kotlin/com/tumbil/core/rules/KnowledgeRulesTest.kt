package com.tumbil.core.rules

import com.tumbil.core.Fixtures
import com.tumbil.core.model.KnowledgeChunk
import com.tumbil.core.model.KnowledgeDocument
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** File acceptance and similarity for knowledge imports. */
class KnowledgeRulesTest {

    private fun document(id: String, text: String): KnowledgeDocument = KnowledgeDocument(
        id = id,
        title = id,
        chunks = listOf(KnowledgeChunk("$id-c1", text)),
        addedAt = Fixtures.at,
    )

    @Test
    fun `supported types and sizes`() {
        assertTrue(KnowledgeRules.isSupported("text/plain", "notes"))
        assertTrue(KnowledgeRules.isSupported(null, "manual.md"))
        assertTrue(KnowledgeRules.isSupported("application/octet-stream", "manual.MARKDOWN"))
        assertFalse(KnowledgeRules.isSupported("application/pdf", "manual.pdf"))
        assertFalse(KnowledgeRules.isSupported("image/png", "photo.png"))
        assertTrue(KnowledgeRules.fits(0))
        assertTrue(KnowledgeRules.fits(KnowledgeRules.MAX_UPLOAD_BYTES.toLong()))
        assertFalse(KnowledgeRules.fits(KnowledgeRules.MAX_UPLOAD_BYTES + 1L))
    }

    @Test
    fun `titles come from the file name`() {
        assertEquals("fridge manual", KnowledgeRules.titleFromFileName("fridge_manual.txt"))
        assertEquals("washer notes", KnowledgeRules.titleFromFileName("washer-notes.md"))
        assertEquals("notes", KnowledgeRules.titleFromFileName("notes"))
    }

    @Test
    fun `similarity is token Jaccard`() {
        assertEquals(1.0, KnowledgeRules.similarity("door seal pump", "pump door seal"))
        assertEquals(0.0, KnowledgeRules.similarity("fridge", "washer"))
        val half = KnowledgeRules.similarity("alpha beta gamma delta", "alpha beta xray yankee")
        assertEquals(2.0 / 6.0, half, 1e-9)
        assertEquals(1.0, KnowledgeRules.similarity("", ""))
        assertEquals(0.0, KnowledgeRules.similarity("", "abc"))
    }

    @Test
    fun `best match respects the fifty percent threshold`() {
        val existing = listOf(
            document("d1", "door seal drain pump thermostat"),
            document("d2", "completely unrelated washing machine belt"),
        )
        val above = KnowledgeRules.bestMatch("door seal drain pump", existing)
        assertEquals("d1", above!!.document.id)
        assertTrue(above.score >= KnowledgeRules.REPLACE_THRESHOLD)

        val below = KnowledgeRules.bestMatch("compressor gas refrigerant", existing)
        assertNull(below)
    }

    @Test
    fun `the closest document above the threshold wins`() {
        val existing = listOf(
            document("d1", "fridge compressor relay thermostat"),
            document("d2", "fridge compressor relay thermostat fan motor"),
        )
        assertEquals("d2", KnowledgeRules.bestMatch("fridge compressor relay thermostat fan", existing)!!.document.id)
    }
}
