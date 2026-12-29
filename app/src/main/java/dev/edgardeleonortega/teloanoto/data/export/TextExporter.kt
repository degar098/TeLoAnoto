package dev.edgardeleonortega.teloanoto.data.export

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/** Exports to Documents. Never overwrites. */
class TextExporter(private val context: Context) {

    /** Returns the final name, "name (1).txt" if "name.txt" was taken. */
    suspend fun save(name: String, text: String): String = withContext(Dispatchers.IO) {
        val bytes = text.toByteArray(Charsets.UTF_8)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) saveToMediaStore(name, bytes) else saveToFile(name, bytes)
    }

    /** Android 10+, no permission needed. */
    @RequiresApi(Build.VERSION_CODES.Q)
    private fun saveToMediaStore(name: String, bytes: ByteArray): String {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "$name.txt")
            put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOCUMENTS)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = resolver.insert(collection, values) ?: throw IOException("No file created")
        try {
            val out = resolver.openOutputStream(uri) ?: throw IOException("No stream")
            out.use { it.write(bytes) }
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        } catch (e: Exception) {
            // Don't leave a half-written file behind.
            runCatching { resolver.delete(uri, null, null) }
            throw e
        }
        return nameOf(uri) ?: "$name.txt"
    }

    private fun nameOf(uri: Uri): String? =
        context.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }

    /** Android 8 and 9, needs the storage permission. */
    @Suppress("DEPRECATION")
    private fun saveToFile(name: String, bytes: ByteArray): String {
        val folder = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
        if (!folder.isDirectory && !folder.mkdirs()) throw IOException("No Documents folder")
        var file = File(folder, "$name.txt")
        var copy = 1
        while (!file.createNewFile()) file = File(folder, "$name (${copy++}).txt")
        file.writeBytes(bytes)
        return file.name
    }
}
