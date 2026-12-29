package dev.edgardeleonortega.teloanoto.data.security

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.security.UnrecoverableKeyException
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** The key is gone or doesn't match, so the content is too. */
class KeyLostException(cause: Throwable? = null) : Exception(cause)

/**
 * Encryption for protected notes (passwords and diaries), with two AES-256-GCM keys per note:
 *
 * - A master key in the Android Keystore. It can't be extracted, and Android won't use it unless
 *   the PIN was confirmed in the last [AUTH_WINDOW_SECONDS] seconds.
 * - A data key for the content, stored wrapped by the master key. It stays in memory while the note
 *   is open so autosave doesn't ask for the PIN every time.
 *
 * So the PIN isn't just a screen in front of the data, a copy of the database is useless without
 * it. The note's id goes in as AAD so contents can't be swapped between notes.
 */
class PasswordVault {

    private val keyStore: KeyStore by lazy { KeyStore.getInstance(KEYSTORE).apply { load(null) } }

    /** New data key and its wrapped form to store. Call right after the PIN is confirmed. */
    fun createDataKey(noteId: String): Pair<SecretKey, ByteArray> {
        val dataKey = KeyGenerator.getInstance("AES").apply { init(KEY_BITS) }.generateKey()
        val raw = dataKey.encoded
        val wrapped = encrypt(createMasterKey(noteId), noteId, raw)
        raw.fill(0)
        return dataKey to wrapped
    }

    /** Call right after the PIN is confirmed. */
    fun openDataKey(noteId: String, wrapped: ByteArray): SecretKey {
        try {
            val master = keyStore.getKey(alias(noteId), null) as SecretKey? ?: throw KeyLostException()
            val raw = decrypt(master, noteId, wrapped)
            // SecretKeySpec keeps its own copy, wipe this one.
            return SecretKeySpec(raw, "AES").also { raw.fill(0) }
        } catch (e: KeyPermanentlyInvalidatedException) {
            throw KeyLostException(e)
        } catch (e: UnrecoverableKeyException) {
            // An invalidated key also ends up here, with no cause. Anything else may be temporary,
            // don't report it as lost.
            throw if (e.cause == null) KeyLostException(e) else e
        } catch (e: AEADBadTagException) {
            throw KeyLostException(e)
        }
    }

    /** IV (12 bytes) + ciphertext + tag. */
    fun encrypt(key: SecretKey, noteId: String, plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        cipher.updateAAD(noteId.toByteArray())
        val iv = cipher.iv
        check(iv.size == IV_BYTES)
        return iv + cipher.doFinal(plain)
    }

    fun decrypt(key: SecretKey, noteId: String, data: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, data, 0, IV_BYTES))
        cipher.updateAAD(noteId.toByteArray())
        return cipher.doFinal(data, IV_BYTES, data.size - IV_BYTES)
    }

    /** Without the master key any leftover copy is unreadable. */
    fun destroy(noteId: String) {
        keyStore.deleteEntry(alias(noteId))
    }

    private fun createMasterKey(noteId: String): SecretKey {
        val spec = KeyGenParameterSpec.Builder(
            alias(noteId),
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setKeySize(KEY_BITS)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setUserAuthenticationRequired(true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            spec.setUserAuthenticationParameters(AUTH_WINDOW_SECONDS, KeyProperties.AUTH_DEVICE_CREDENTIAL)
        } else {
            @Suppress("DEPRECATION")
            spec.setUserAuthenticationValidityDurationSeconds(AUTH_WINDOW_SECONDS)
        }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
            .apply { init(spec.build()) }
            .generateKey()
    }

    private fun alias(noteId: String) = "note_$noteId"

    private companion object {
        const val KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val KEY_BITS = 256
        const val IV_BYTES = 12
        const val TAG_BITS = 128
        const val AUTH_WINDOW_SECONDS = 10
    }
}
