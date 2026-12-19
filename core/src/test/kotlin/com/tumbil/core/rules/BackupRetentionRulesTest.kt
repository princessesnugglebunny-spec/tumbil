package com.tumbil.core.rules

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Automatic-backup retention. */
class BackupRetentionRulesTest {

    @Test
    fun `nothing is deleted under the limit`() {
        assertTrue(BackupRetentionRules.toDelete(listOf("backup-1.json", "backup-2.json"), keep = 7).isEmpty())
    }

    @Test
    fun `the oldest backups go first`() {
        val names = (1..9).map { "backup-$it.json" }
        assertEquals(listOf("backup-1.json", "backup-2.json"), BackupRetentionRules.toDelete(names, keep = 7))
    }

    @Test
    fun `names are sorted before keeping`() {
        val names = listOf("backup-10.json", "backup-2.json", "backup-1.json")
        assertEquals(listOf("backup-1.json"), BackupRetentionRules.toDelete(names, keep = 2))
    }

    @Test
    fun `keeping zero is rejected`() {
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException::class.java) {
            BackupRetentionRules.toDelete(listOf("a"), keep = 0)
        }
    }
}
