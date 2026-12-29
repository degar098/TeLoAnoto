package dev.edgardeleonortega.teloanoto.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color

private val PaperColors = lightColorScheme(
    primary = Navy,
    onPrimary = Color.White,
    // FAB
    primaryContainer = Navy,
    onPrimaryContainer = Color.White,
    inversePrimary = Yellow,
    secondary = SkyDeep,
    onSecondary = Color.White,
    secondaryContainer = SkyLight,
    onSecondaryContainer = SkyInk,
    tertiary = LeafDeep,
    onTertiary = Color.White,
    tertiaryContainer = LeafLight,
    onTertiaryContainer = Color(0xFF0C2E16),
    error = BerryDeep,
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD8),
    onErrorContainer = Color(0xFF410006),
    background = PaperBackground,
    onBackground = Ink,
    surface = PaperBackground,
    onSurface = Ink,
    surfaceVariant = PaperHighest,
    onSurfaceVariant = PaperInkSoft,
    surfaceTint = Navy,
    inverseSurface = NightContainer,
    inverseOnSurface = NightText,
    outline = Ink,
    outlineVariant = PaperLine,
    scrim = Color.Black,
    surfaceBright = PaperLowest,
    surfaceDim = PaperHigh,
    surfaceContainerLowest = PaperLowest,
    surfaceContainerLow = PaperLow,
    surfaceContainer = PaperContainer,
    surfaceContainerHigh = PaperHigh,
    surfaceContainerHighest = PaperHighest,
)

private val NightColors = darkColorScheme(
    primary = Yellow,
    onPrimary = YellowInk,
    // FAB
    primaryContainer = SkyDeep,
    onPrimaryContainer = Color.White,
    inversePrimary = Navy,
    secondary = Sky,
    onSecondary = SkyInk,
    secondaryContainer = Navy,
    onSecondaryContainer = SkyLight,
    tertiary = LeafLight,
    onTertiary = Color(0xFF0C2E16),
    tertiaryContainer = LeafDeep,
    onTertiaryContainer = Color(0xFFC8F5D2),
    error = BerryLight,
    onError = Color(0xFF410006),
    errorContainer = BerryDeep,
    onErrorContainer = Color(0xFFFFDAD8),
    background = NightBackground,
    onBackground = NightText,
    surface = NightBackground,
    onSurface = NightText,
    surfaceVariant = NightHighest,
    onSurfaceVariant = NightTextSoft,
    surfaceTint = Yellow,
    inverseSurface = PaperContainer,
    inverseOnSurface = Ink,
    outline = NightLine,
    outlineVariant = NightLineSoft,
    scrim = Color.Black,
    surfaceBright = NightHighest,
    surfaceDim = NightLowest,
    surfaceContainerLowest = NightLowest,
    surfaceContainerLow = NightLow,
    surfaceContainer = NightContainer,
    surfaceContainerHigh = NightHigh,
    surfaceContainerHighest = NightHighest,
)

@Composable
fun TeLoAnotoTheme(
    font: AppFont = AppFont.Anta,
    textScale: Float = 1f,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val typography = remember(font, textScale) { typographyFor(font, textScale) }
    MaterialTheme(
        colorScheme = if (darkTheme) NightColors else PaperColors,
        typography = typography,
        content = content,
    )
}
