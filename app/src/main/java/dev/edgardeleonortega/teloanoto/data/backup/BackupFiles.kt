package dev.edgardeleonortega.teloanoto.data.backup

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException

/** Backups go wherever the user picks: phone, SD card, Drive... */
class BackupFiles(private val context: Context) {

    suspend fun write(uri: Uri, bytes: ByteArray) = withContext(Dispatchers.IO) {
        val out = context.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("No stream")
        out.use { it.write(bytes) }
    }

    suspend fun read(uri: Uri): ByteArray = withContext(Dispatchers.IO) {
        val input = context.contentResolver.openInputStream(uri) ?: throw IOException("No stream")
        input.use {
            val bytes = ByteArrayOutputStream()
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                bytes.write(buffer, 0, read)
                // The picker shows any file, someone will tap a movie.
                if (bytes.size() > MAX_BYTES) throw NotABackupException()
            }
            bytes.toByteArray()
        }
    }

    /** Empty file left by an unfinished backup. Some providers can't delete. */
    suspend fun discard(uri: Uri) = withContext(Dispatchers.IO) {
        runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) }
    }

    private companion object {
        const val MAX_BYTES = 64 * 1024 * 1024
    }
}
