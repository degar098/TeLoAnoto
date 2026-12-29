package dev.edgardeleonortega.teloanoto.data.backup

import java.nio.ByteBuffer
import java.security.GeneralSecurityException
import java.security.SecureRandom
import java.text.Normalizer
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Not a backup, or made by a newer version. */
class NotABackupException : Exception()

/** Wrong password or a damaged file, there's no way to tell which. */
class WrongPasswordException : Exception()

/**
 * Backups have to open on another phone, so unlike the notes their key comes only from the user's
 * password (PBKDF2). File layout:
 *
 *     magic (8) | version (1) | iterations (4) | salt (16) | IV (12) | AES-256-GCM content + tag
 *
 * The header is authenticated too.
 */
object BackupCrypto {
    const val MIN_PASSWORD = 12

    private val MAGIC = "TLABACKU".toByteArray(Charsets.US_ASCII)
    private const val VERSION: Byte = 1
    private const val ITERATIONS = 600_000

    /** A crafted file could ask for billions of iterations and hang the app. */
    private val ACCEPTED_ITERATIONS = 100_000..5_000_000
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128
    private const val HEADER_BYTES = 8 + 1 + 4 + SALT_BYTES + IV_BYTES

    /** Long enough, and not the same few characters over and over. */
    fun isStrongEnough(password: String): Boolean = password.length >= MIN_PASSWORD && password.toSet().size >= 6

    fun seal(plain: ByteArray, password: String): ByteArray {
        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)
        val header = ByteBuffer.allocate(HEADER_BYTES)
            .put(MAGIC).put(VERSION).putInt(ITERATIONS).put(salt).put(iv)
            .array()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, keyFrom(password, salt, ITERATIONS), GCMParameterSpec(TAG_BITS, iv))
        cipher.updateAAD(header)
        return header + cipher.doFinal(plain)
    }

    fun open(file: ByteArray, password: String): ByteArray {
        if (file.size < HEADER_BYTES + TAG_BITS / 8) throw NotABackupException()
        val header = ByteBuffer.wrap(file, 0, HEADER_BYTES)
        val magic = ByteArray(MAGIC.size).also(header::get)
        if (!magic.contentEquals(MAGIC) || header.get() != VERSION) throw NotABackupException()
        val iterations = header.int
        if (iterations !in ACCEPTED_ITERATIONS) throw NotABackupException()
        val salt = ByteArray(SALT_BYTES).also(header::get)
        val iv = ByteArray(IV_BYTES).also(header::get)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, keyFrom(password, salt, iterations), GCMParameterSpec(TAG_BITS, iv))
        cipher.updateAAD(file, 0, HEADER_BYTES)
        try {
            return cipher.doFinal(file, HEADER_BYTES, file.size - HEADER_BYTES)
        } catch (_: AEADBadTagException) {
            throw WrongPasswordException()
        }
    }

    @Throws(GeneralSecurityException::class)
    private fun keyFrom(password: String, salt: ByteArray, iterations: Int): SecretKeySpec {
        // "é" can be one or two code points depending on the keyboard.
        val chars = Normalizer.normalize(password, Normalizer.Form.NFKC).toCharArray()
        val spec = PBEKeySpec(chars, salt, iterations, 256)
        try {
            val raw = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            return SecretKeySpec(raw, "AES").also { raw.fill(0) }
        } finally {
            spec.clearPassword()
            chars.fill('\u0000')
        }
    }
}
