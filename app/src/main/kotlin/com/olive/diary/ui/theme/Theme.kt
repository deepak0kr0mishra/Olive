package com.olive.diary.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.olive.diary.data.preferences.ThemeMode

/** Semantic paper-notebook palette tokens exposed across Olive screens. */
@Immutable
data class OlivePalette(
    val background: Color,
    val surfaceCard: Color,
    val primary: Color,
    val primaryMuted: Color,
    val onPrimary: Color,
    val ink: Color,
    val mutedInk: Color,
    val border: Color,
    val error: Color,
    val isDark: Boolean,
)

private val OlivePaperPalette = OlivePalette(
    background = OlivePaperBackground,
    surfaceCard = OliveCardSurface,
    primary = OlivePrimaryLight,
    primaryMuted = OlivePrimaryMutedLight,
    onPrimary = Color(0xFFF7F5F0),
    ink = OliveInkLight,
    mutedInk = OliveMutedInkLight,
    border = OliveBorderLight,
    error = OliveErrorLight,
    isDark = false,
)

private val DarkCharcoalPalette = OlivePalette(
    background = OliveCharcoalBackground,
    surfaceCard = OliveCardSurfaceDark,
    primary = OliveSageDark,
    primaryMuted = OliveSageDark,
    onPrimary = Color(0xFF161815),
    ink = OliveInkDark,
    mutedInk = OliveMutedInkDark,
    border = OliveBorderDark,
    error = OliveErrorDark,
    isDark = true,
)

private val WarmCreamPalette = OlivePalette(
    background = CreamBackground,
    surfaceCard = CreamCardSurface,
    primary = CreamPrimary,
    primaryMuted = CreamPrimaryMuted,
    onPrimary = Color(0xFFF5EFE2),
    ink = CreamInk,
    mutedInk = CreamMutedInk,
    border = CreamBorder,
    error = OliveErrorLight,
    isDark = false,
)

private val SlatePaperPalette = OlivePalette(
    background = SlateBackground,
    surfaceCard = SlateCardSurface,
    primary = SlatePrimary,
    primaryMuted = SlatePrimaryMuted,
    onPrimary = Color(0xFFF2F4F6),
    ink = SlateInk,
    mutedInk = SlateMutedInk,
    border = SlateBorder,
    error = OliveErrorLight,
    isDark = false,
)

private val MidnightEspressoPalette = OlivePalette(
    background = EspressoBackground,
    surfaceCard = EspressoCardSurface,
    primary = EspressoPrimary,
    primaryMuted = EspressoPrimaryMuted,
    onPrimary = Color(0xFF181512),
    ink = EspressoInk,
    mutedInk = EspressoMutedInk,
    border = EspressoBorder,
    error = OliveErrorDark,
    isDark = true,
)

private val RosePaperPalette = OlivePalette(
    background = RoseBackground,
    surfaceCard = RoseCardSurface,
    primary = RosePrimary,
    primaryMuted = RosePrimaryMuted,
    onPrimary = Color(0xFFFAF3F4),
    ink = RoseInk,
    mutedInk = RoseMutedInk,
    border = RoseBorder,
    error = OliveErrorLight,
    isDark = false,
)

private val CrimsonPaperPalette = OlivePalette(
    background = CrimsonBackground,
    surfaceCard = CrimsonCardSurface,
    primary = CrimsonPrimary,
    primaryMuted = CrimsonPrimaryMuted,
    onPrimary = Color(0xFFF9F1EE),
    ink = CrimsonInk,
    mutedInk = CrimsonMutedInk,
    border = CrimsonBorder,
    error = OliveErrorLight,
    isDark = false,
)

val LocalOlivePalette = staticCompositionLocalOf { OlivePaperPalette }

fun paletteForTheme(themeMode: ThemeMode): OlivePalette = when (themeMode) {
    ThemeMode.OLIVE_PAPER -> OlivePaperPalette
    ThemeMode.DARK_CHARCOAL -> DarkCharcoalPalette
    ThemeMode.WARM_CREAM -> WarmCreamPalette
    ThemeMode.SLATE_PAPER -> SlatePaperPalette
    ThemeMode.MIDNIGHT_ESPRESSO -> MidnightEspressoPalette
    ThemeMode.ROSE_PAPER -> RosePaperPalette
    ThemeMode.CRIMSON_PAPER -> CrimsonPaperPalette
}

@Composable
fun OliveTheme(
    themeMode: ThemeMode = ThemeMode.OLIVE_PAPER,
    content: @Composable () -> Unit,
) {
    val palette = paletteForTheme(themeMode)
    val colorScheme = if (palette.isDark) {
        darkColorScheme(
            primary = palette.primary,
            onPrimary = palette.onPrimary,
            primaryContainer = palette.surfaceCard,
            onPrimaryContainer = palette.ink,
            secondary = palette.primaryMuted,
            onSecondary = palette.onPrimary,
            background = palette.background,
            onBackground = palette.ink,
            surface = palette.background,
            onSurface = palette.ink,
            surfaceVariant = palette.surfaceCard,
            onSurfaceVariant = palette.mutedInk,
            outline = palette.border,
            outlineVariant = palette.border,
            error = palette.error,
        )
    } else {
        lightColorScheme(
            primary = palette.primary,
            onPrimary = palette.onPrimary,
            primaryContainer = palette.surfaceCard,
            onPrimaryContainer = palette.ink,
            secondary = palette.primaryMuted,
            onSecondary = palette.onPrimary,
            background = palette.background,
            onBackground = palette.ink,
            surface = palette.background,
            onSurface = palette.ink,
            surfaceVariant = palette.surfaceCard,
            onSurfaceVariant = palette.mutedInk,
            outline = palette.border,
            outlineVariant = palette.border,
            error = palette.error,
        )
    }

    CompositionLocalProvider(LocalOlivePalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = OliveTypography,
            content = content,
        )
    }
}
