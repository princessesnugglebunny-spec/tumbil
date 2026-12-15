package com.tumbil.core.backup

import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Supplies the AES key used to encrypt backups. */
fun interface BackupKeyProvider {
    /** Returns a 256-bit AES key. */
    fun key(): SecretKey
}

/**
 * AES-256-GCM encryption for backup payloads.
 *
 * Envelope: `TUMBIL1:<base64 iv>:<base64 ciphertext+tag>`. The IV is random per
 * encryption and the tag is authenticated, so a modified payload fails to
 * decrypt instead of restoring garbage.
 */
class EncryptedBackup(private val keyProvider: BackupKeyProvider) {

    /** Returns true when [text] is an encrypted Tumbil backup. */
    fun isEncrypted(text: String): Boolean = text.trim().startsWith(PREFIX)

    /** Encrypts [plaintext] into the envelope format. */
    fun encrypt(plaintext: String): String {
        val iv = ByteArray(IV_BYTES).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, keyProvider.key(), GCMParameterSpec(TAG_BITS, iv))
        val encrypted = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val encoder = Base64.getEncoder()
        return PREFIX + encoder.encodeToString(iv) + ":" + encoder.encodeToString(encrypted)
    }

    /** Decrypts an envelope produced by [encrypt]. */
    fun decrypt(envelope: String): String {
        val trimmed = envelope.trim()
        require(trimmed.startsWith(PREFIX)) { "Not a Tumbil encrypted backup" }
        val parts = trimmed.removePrefix(PREFIX).split(':')
        require(parts.size == 2) { "Malformed encrypted backup" }
        val decoder = Base64.getDecoder()
        val iv = decoder.decode(parts[0])
        val data = decoder.decode(parts[1])
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, keyProvider.key(), GCMParameterSpec(TAG_BITS, iv))
        return String(cipher.doFinal(data), Charsets.UTF_8)
    }

    companion object {
        /** Envelope marker that identifies an encrypted backup. */
        const val PREFIX = "TUMBIL1:"

        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val IV_BYTES = 12
        private const val TAG_BITS = 128
    }
}
