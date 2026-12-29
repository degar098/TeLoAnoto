package dev.edgardeleonortega.teloanoto.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily

/** Always monospaced, so 0/O and 1/l/I can be told apart. */
val SecretFontFamily: FontFamily = FontFamily.Monospace

/** App-wide text styles in the font and size chosen in Settings. */
fun typographyFor(font: AppFont, textScale: Float): Typography {
    // Line height grows slower than the font so lists and buttons don't stretch.
    val lineScale = if (font.scale > 1f) 1f + (font.scale - 1f) * 0.6f else font.scale
    fun TextStyle.styled() = copy(
        fontFamily = font.family,
        fontSize = fontSize * (font.scale * textScale),
        lineHeight = lineHeight * (lineScale * textScale),
    )
    return Typography().run {
        copy(
            displayLarge = displayLarge.styled(),
            displayMedium = displayMedium.styled(),
            displaySmall = displaySmall.styled(),
            headlineLarge = headlineLarge.styled(),
            headlineMedium = headlineMedium.styled(),
            headlineSmall = headlineSmall.styled(),
            titleLarge = titleLarge.styled(),
            titleMedium = titleMedium.styled(),
            titleSmall = titleSmall.styled(),
            bodyLarge = bodyLarge.styled(),
            bodyMedium = bodyMedium.styled(),
            bodySmall = bodySmall.styled(),
            labelLarge = labelLarge.styled(),
            labelMedium = labelMedium.styled(),
            labelSmall = labelSmall.styled(),
        )
    }
}
