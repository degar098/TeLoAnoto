package dev.edgardeleonortega.teloanoto.ui.theme

import android.graphics.Typeface
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import dev.edgardeleonortega.teloanoto.R
import java.io.File

/**
 * [name] null = the phone's font. [scale] evens out visual size: VT323 and Jacquard run small and
 * Silkscreen runs wide. [file] is only set for imported fonts.
 */
class AppFont(
    val id: String,
    val name: String?,
    val scale: Float = 1f,
    val file: File? = null,
    familyProvider: () -> FontFamily,
) {
    val family: FontFamily by lazy(familyProvider)

    companion object {
        val Anta = AppFont("anta", "Anta") { FontFamily(Font(R.font.anta_regular, FontWeight.Normal)) }

        /** All under the SIL OFL (assets/licenses). */
        val BuiltIn: List<AppFont> = listOf(
            AppFont("system", null) { FontFamily.Default },
            Anta,
            AppFont("pixelify", "Pixelify Sans", 1.05f) {
                FontFamily(
                    Font(R.font.pixelify_sans_regular, FontWeight.Normal),
                    Font(R.font.pixelify_sans_medium, FontWeight.Medium),
                    Font(R.font.pixelify_sans_semibold, FontWeight.SemiBold),
                    Font(R.font.pixelify_sans_bold, FontWeight.Bold),
                )
            },
            AppFont("silkscreen", "Silkscreen", 0.85f) {
                FontFamily(
                    Font(R.font.silkscreen_regular, FontWeight.Normal),
                    Font(R.font.silkscreen_bold, FontWeight.Bold),
                )
            },
            AppFont("vt323", "VT323", 1.3f) { FontFamily(Font(R.font.vt323_regular, FontWeight.Normal)) },
            AppFont("jacquard", "Jacquard 12", 1.3f) { FontFamily(Font(R.font.jacquard12_regular, FontWeight.Normal)) },
        )

        /** Falls back to the phone's font if the file can't be used. */
        fun custom(file: File) = AppFont("custom:${file.name}", file.nameWithoutExtension, file = file) {
            loadTypeface(file)?.let { FontFamily(it) } ?: FontFamily.Default
        }

        /** Null if Android can't read it. */
        fun loadTypeface(file: File): Typeface? = runCatching { Typeface.Builder(file).build() }.getOrNull()
    }
}
