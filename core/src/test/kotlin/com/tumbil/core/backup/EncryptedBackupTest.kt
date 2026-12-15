package com.tumbil.core.backup

import java.util.Base64
import javax.crypto.AEADBadTagException
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** AES-GCM backup envelope. */
class EncryptedBackupTest {

    private val key = SecretKeySpec(ByteArray(32) { it.toByte() }, "AES")

    private fun backup(secretKey: SecretKey = key) = EncryptedBackup { secretKey }

    @Test
    fun `round trip returns the same text`() {
        val text = """{"stock":[{"id":"s1","name":"Fridge"}]}"""
        val envelope = backup().encrypt(text)
        assertTrue(envelope.startsWith(EncryptedBackup.PREFIX))
        assertEquals(text, backup().decrypt(envelope))
    }

    @Test
    fun `every encryption uses a fresh iv`() {
        val first = backup().encrypt("same")
        val second = backup().encrypt("same")
        assertTrue(first != second)
        assertEquals("same", backup().decrypt(first))
        assertEquals("same", backup().decrypt(second))
    }

    @Test
    fun `wrong key is rejected`() {
        val envelope = backup().encrypt("secret")
        val other = SecretKeySpec(ByteArray(32) { 7 }, "AES")
        assertThrows(AEADBadTagException::class.java) { backup(other).decrypt(envelope) }
    }

    @Test
    fun `tampered payload is rejected`() {
        val envelope = backup().encrypt("secret")
        val parts = envelope.removePrefix(EncryptedBackup.PREFIX).split(':')
        val bytes = Base64.getDecoder().decode(parts[1])
        bytes[0] = (bytes[0].toInt() xor 1).toByte()
        val flipped = Base64.getEncoder().encodeToString(bytes)
        assertThrows(AEADBadTagException::class.java) {
            backup().decrypt(EncryptedBackup.PREFIX + parts[0] + ":" + flipped)
        }
    }

    @Test
    fun `plain json is rejected`() {
        assertThrows(IllegalArgumentException::class.java) { backup().decrypt("{\"a\":1}") }
    }

    @Test
    fun `isEncrypted recognises envelopes only`() {
        assertTrue(backup().isEncrypted(backup().encrypt("x")))
        assertFalse(backup().isEncrypted("{\"a\":1}"))
    }
}
