package com.tumbil.core.backup

import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Passphrase-based AES-256-GCM backup encryption, portable across devices.
 *
 * Envelope: `TUMBIL2:<iterations>:<salt>:<iv>:<ciphertext>`, with base64 parts.
 * The key is derived with PBKDF2-HMAC-SHA256, so a backup can be restored on a
 * new phone from the passphrase alone (unlike the Keystore variant).
 */
class PassphraseBackup(private val iterations: Int = DEFAULT_ITERATIONS) {

    /** Returns true when [text] is a passphrase-protected backup. */
    fun isPassphraseProtected(text: String): Boolean = text.trim().startsWith(PREFIX)

    /** Encrypts [plaintext] with [passphrase]. */
    fun encrypt(plaintext: String, passphrase: CharArray): String {
        require(passphrase.isNotEmpty()) { "Passphrase is required" }
        require(iterations in ITERATION_RANGE) { "Unsupported iteration count" }
        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, derive(passphrase, salt, iterations), GCMParameterSpec(TAG_BITS, iv))
        val encrypted = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val encoder = Base64.getEncoder()
        return PREFIX + listOf(
            iterations.toString(),
            encoder.encodeToString(salt),
            encoder.encodeToString(iv),
            encoder.encodeToString(encrypted),
        ).joinToString(":")
    }

    /** Decrypts an envelope made by [encrypt]. */
    fun decrypt(envelope: String, passphrase: CharArray): String {
        require(isPassphraseProtected(envelope)) { "Not a passphrase-protected backup" }
        val parts = envelope.trim().removePrefix(PREFIX).split(':')
        require(parts.size == 4) { "Malformed passphrase backup" }
        val rounds = parts[0].toIntOrNull() ?: throw IllegalArgumentException("Malformed iteration count")
        // Bound the work so a hostile envelope cannot force an endless derivation.
        require(rounds in ITERATION_RANGE) { "Unsupported iteration count" }
        val decoder = Base64.getDecoder()
        val salt = decoder.decode(parts[1])
        val iv = decoder.decode(parts[2])
        val data = decoder.decode(parts[3])
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, derive(passphrase, salt, rounds), GCMParameterSpec(TAG_BITS, iv))
        return String(cipher.doFinal(data), Charsets.UTF_8)
    }

    /** PBKDF2-HMAC-SHA256 to a 256-bit AES key. */
    private fun derive(passphrase: CharArray, salt: ByteArray, rounds: Int): SecretKey {
        val spec = PBEKeySpec(passphrase, salt, rounds, KEY_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return SecretKeySpec(factory.generateSecret(spec).encoded, "AES")
    }

    companion object {
        /** Envelope marker. */
        const val PREFIX = "TUMBIL2:"

        /** Default PBKDF2 work factor. */
        const val DEFAULT_ITERATIONS = 200_000

        private val ITERATION_RANGE = 10_000..2_000_000
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val SALT_BYTES = 16
        private const val IV_BYTES = 12
        private const val TAG_BITS = 128
        private const val KEY_BITS = 256
    }
}
