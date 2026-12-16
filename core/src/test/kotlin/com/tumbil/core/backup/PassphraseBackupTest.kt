package com.tumbil.core.backup

import javax.crypto.AEADBadTagException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Portable passphrase backups. */
class PassphraseBackupTest {

    private val backup = PassphraseBackup(iterations = 10_000)
    private val passphrase = "correct horse battery".toCharArray()

    @Test
    fun `round trip returns the text`() {
        val text = """{"stock":[{"id":"s1"}]}"""
        val envelope = backup.encrypt(text, passphrase)
        assertTrue(envelope.startsWith(PassphraseBackup.PREFIX))
        assertEquals(text, backup.decrypt(envelope, passphrase))
    }

    @Test
    fun `salt and iv make each envelope unique`() {
        val first = backup.encrypt("same", passphrase)
        val second = backup.encrypt("same", passphrase)
        assertNotEquals(first, second)
        assertEquals("same", backup.decrypt(second, passphrase))
    }

    @Test
    fun `a wrong passphrase is rejected`() {
        val envelope = backup.encrypt("secret", passphrase)
        assertThrows(AEADBadTagException::class.java) {
            backup.decrypt(envelope, "wrong passphrase".toCharArray())
        }
    }

    @Test
    fun `a tampered envelope is rejected`() {
        val envelope = backup.encrypt("secret", passphrase)
        val parts = envelope.removePrefix(PassphraseBackup.PREFIX).split(':').toMutableList()
        val data = java.util.Base64.getDecoder().decode(parts[3])
        data[0] = (data[0].toInt() xor 1).toByte()
        parts[3] = java.util.Base64.getEncoder().encodeToString(data)
        assertThrows(AEADBadTagException::class.java) {
            backup.decrypt(PassphraseBackup.PREFIX + parts.joinToString(":"), passphrase)
        }
    }

    @Test
    fun `malformed and hostile envelopes are rejected`() {
        assertThrows(IllegalArgumentException::class.java) { backup.decrypt("{\"a\":1}", passphrase) }
        assertThrows(IllegalArgumentException::class.java) {
            backup.decrypt("TUMBIL2:abc:AAAA:AAAA:AAAA", passphrase)
        }
        assertThrows(IllegalArgumentException::class.java) {
            backup.decrypt("TUMBIL2:999999999:AAAA:AAAA:AAAA", passphrase)
        }
        assertThrows(IllegalArgumentException::class.java) {
            backup.encrypt("x", CharArray(0))
        }
    }

    @Test
    fun `detects the envelope`() {
        assertTrue(backup.isPassphraseProtected(backup.encrypt("x", passphrase)))
        assertFalse(backup.isPassphraseProtected("{\"a\":1}"))
        assertFalse(backup.isPassphraseProtected("TUMBIL1:aa:bb"))
    }
}
