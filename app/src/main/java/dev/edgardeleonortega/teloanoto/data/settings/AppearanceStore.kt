package dev.edgardeleonortega.teloanoto.data.settings

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.edgardeleonortega.teloanoto.domain.NoteText
import dev.edgardeleonortega.teloanoto.ui.theme.AppFont
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

sealed interface FontImport {
    class Added(val font: AppFont) : FontImport
    data object NotAFont : FontImport
    data object TooBig : FontImport
    data object Failed : FontImport
}

/** Text size and font. Changing them redraws the whole app. */
class AppearanceStore(private val context: Context) {
    private val prefs = context.getSharedPreferences("appearance", Context.MODE_PRIVATE)
    private val folder = File(context.filesDir, "fonts")

    var customFonts: List<AppFont> by mutableStateOf(findCustomFonts())
        private set

    var font: AppFont by mutableStateOf(
        prefs.getString(KEY_FONT, null).let { id -> (AppFont.BuiltIn + customFonts).firstOrNull { it.id == id } } ?: AppFont.Anta,
    )
        private set

    var textSize: Int by mutableStateOf(prefs.getInt(KEY_SIZE, DEFAULT_SIZE).coerceIn(SIZES.first(), SIZES.last()))
        private set

    fun chooseFont(value: AppFont) {
        font = value
        prefs.edit().putString(KEY_FONT, value.id).apply()
    }

    fun chooseTextSize(percent: Int) {
        textSize = percent
        prefs.edit().putInt(KEY_SIZE, percent).apply()
    }

    /** Copies the file, the original may get moved or deleted. */
    suspend fun importFont(uri: Uri): FontImport {
        // Leaving Settings shouldn't cancel it halfway.
        val result = withContext(NonCancellable + Dispatchers.IO) {
            val temp = File(folder, "import.tmp")
            try {
                folder.mkdirs()
                copyTo(temp, uri)
                val extension = extensionOf(temp)
                when {
                    temp.length() > MAX_BYTES -> FontImport.TooBig
                    extension == null || AppFont.loadTypeface(temp) == null -> FontImport.NotAFont
                    else -> {
                        val target = freeFile(NoteText.fileName(nameOf(uri), fallback = "Fuente"), extension)
                        if (!temp.renameTo(target)) throw IOException("Can't keep the font")
                        FontImport.Added(AppFont.custom(target))
                    }
                }
            } catch (_: Exception) {
                // Depends on whichever app provides the file, anything can go wrong.
                FontImport.Failed
            } finally {
                temp.delete()
            }
        }
        if (result is FontImport.Added) {
            customFonts = (customFonts + result.font).sortedBy { it.name?.lowercase() }
            chooseFont(result.font)
        }
        return result
    }

    fun removeFont(value: AppFont) {
        val file = value.file ?: return
        if (font.id == value.id) chooseFont(AppFont.Anta)
        customFonts = customFonts.filter { it.id != value.id }
        file.delete()
    }

    private fun findCustomFonts(): List<AppFont> = folder.listFiles().orEmpty()
        .filter { it.extension == "ttf" || it.extension == "otf" }
        .map(AppFont::custom)
        .sortedBy { it.name?.lowercase() }

    /** Stops right past the limit so a huge file can't fill the phone. */
    private fun copyTo(target: File, uri: Uri) {
        val input = context.contentResolver.openInputStream(uri) ?: throw IOException("No stream")
        input.use {
            target.outputStream().use { output ->
                val buffer = ByteArray(64 * 1024)
                var total = 0L
                while (total <= MAX_BYTES) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    output.write(buffer, 0, read)
                    total += read
                }
            }
        }
    }

    /** Checks the content, not the name. Null if it's neither. */
    private fun extensionOf(file: File): String? {
        val header = ByteArray(4)
        val read = file.inputStream().use { it.read(header) }
        if (read < 4) return null
        return when (String(header, Charsets.ISO_8859_1)) {
            "\u0000\u0001\u0000\u0000", "true" -> "ttf"
            "OTTO" -> "otf"
            else -> null
        }
    }

    private fun nameOf(uri: Uri): String =
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }
            .orEmpty()
            .substringBeforeLast('.')

    private fun freeFile(name: String, extension: String): File {
        var file = File(folder, "$name.$extension")
        var copy = 1
        while (file.exists()) file = File(folder, "$name (${copy++}).$extension")
        return file
    }

    companion object {
        /** In percent. */
        val SIZES = listOf(80, 90, 100, 115, 130, 145)
        private const val DEFAULT_SIZE = 100
        private const val KEY_FONT = "font"
        private const val KEY_SIZE = "text_size"

        /** Chinese and Japanese fonts can be this big. */
        private const val MAX_BYTES = 25L * 1024 * 1024
    }
}
