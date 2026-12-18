package com.tumbil.core.agent

import com.tumbil.core.Fixtures
import com.tumbil.core.backup.BackupBundle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Bounded undo of agent actions. */
class UndoJournalTest {

    private fun bundle(name: String) = BackupBundle(exportedAt = Fixtures.at, stock = listOf(Fixtures.stock(name = name)))

    @Test
    fun `undo returns the newest entry first`() {
        val journal = UndoJournal()
        assertTrue(!journal.canUndo())
        assertNull(journal.undo())
        journal.record("first", bundle("one"))
        journal.record("second", bundle("two"))
        assertEquals(listOf("second", "first"), journal.labels())
        assertEquals("second", journal.undo()!!.label)
        assertEquals("one", journal.undo()!!.before.stock.single().name)
        assertNull(journal.undo())
    }

    @Test
    fun `the limit drops the oldest`() {
        val journal = UndoJournal(limit = 2)
        journal.record("a", bundle("a"))
        journal.record("b", bundle("b"))
        journal.record("c", bundle("c"))
        assertEquals(listOf("c", "b"), journal.labels())
    }

    @Test
    fun `clear empties the journal`() {
        val journal = UndoJournal()
        journal.record("a", bundle("a"))
        journal.clear()
        assertTrue(!journal.canUndo())
    }

    @Test
    fun `a zero limit is rejected`() {
        assertThrows(IllegalArgumentException::class.java) { UndoJournal(0) }
    }
}
