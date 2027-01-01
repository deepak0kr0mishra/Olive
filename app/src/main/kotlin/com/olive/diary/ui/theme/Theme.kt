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
    val surfaceElevated: Color,
    val accentTint: Color,
    val primary: Color,
    val primaryMuted: Color,
    val onPrimary: Color,
    val ink: Color,
    val mutedInk: Color,
    val border: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
    val isDark: Boolean,
)

private val OlivePaperPalette = OlivePalette(
    background = OlivePaperBackground,
    surfaceCard = OliveCardSurface,
    surfaceElevated = OliveElevatedLight,
    accentTint = Color(0xFFE8EDE0),
    primary = OlivePrimaryLight,
    primaryMuted = OlivePrimaryMutedLight,
    onPrimary = Color(0xFFF8F6F1),
    ink = OliveInkLight,
    mutedInk = OliveMutedInkLight,
    border = OliveBorderLight,
    success = OliveSuccessLight,
    warning = OliveWarningLight,
    error = OliveErrorLight,
    isDark = false,
)

private val DarkCharcoalPalette = OlivePalette(
    background = OliveCharcoalBackground,
    surfaceCard = OliveCardSurfaceDark,
    surfaceElevated = OliveElevatedDark,
    accentTint = Color(0xFF1D241B),
    primary = OliveSageDark,
    primaryMuted = OliveSageMutedDark,
    onPrimary = Color(0xFF121512),
    ink = OliveInkDark,
    mutedInk = OliveMutedInkDark,
    border = OliveBorderDark,
    success = OliveSuccessDark,
    warning = OliveWarningDark,
    error = OliveErrorDark,
    isDark = true,
)

private val WarmCreamPalette = OlivePalette(
    background = CreamBackground,
    surfaceCard = CreamCardSurface,
    surfaceElevated = Color(0xFFF8F4EA),
    accentTint = Color(0xFFEBE4D4),
    primary = CreamPrimary,
    primaryMuted = CreamPrimaryMuted,
    onPrimary = Color(0xFFF5EFE2),
    ink = CreamInk,
    mutedInk = CreamMutedInk,
    border = CreamBorder,
    success = OliveSuccessLight,
    warning = OliveWarningLight,
    error = OliveErrorLight,
    isDark = false,
)

private val SlatePaperPalette = OlivePalette(
    background = SlateBackground,
    surfaceCard = SlateCardSurface,
    surfaceElevated = Color(0xFFF7F8FA),
    accentTint = Color(0xFFE2E8ED),
    primary = SlatePrimary,
    primaryMuted = SlatePrimaryMuted,
    onPrimary = Color(0xFFF2F4F6),
    ink = SlateInk,
    mutedInk = SlateMutedInk,
    border = SlateBorder,
    success = OliveSuccessLight,
    warning = OliveWarningLight,
    error = OliveErrorLight,
    isDark = false,
)

private val MidnightEspressoPalette = OlivePalette(
    background = EspressoBackground,
    surfaceCard = EspressoCardSurface,
    surfaceElevated = Color(0xFF2B2620),
    accentTint = Color(0xFF27211A),
    primary = EspressoPrimary,
    primaryMuted = EspressoPrimaryMuted,
    onPrimary = Color(0xFF181512),
    ink = EspressoInk,
    mutedInk = EspressoMutedInk,
    border = EspressoBorder,
    success = OliveSuccessDark,
    warning = OliveWarningDark,
    error = OliveErrorDark,
    isDark = true,
)

private val RosePaperPalette = OlivePalette(
    background = RoseBackground,
    surfaceCard = RoseCardSurface,
    surfaceElevated = Color(0xFFFDF8F9),
    accentTint = Color(0xFFF2E2E5),
    primary = RosePrimary,
    primaryMuted = RosePrimaryMuted,
    onPrimary = Color(0xFFFAF3F4),
    ink = RoseInk,
    mutedInk = RoseMutedInk,
    border = RoseBorder,
    success = OliveSuccessLight,
    warning = OliveWarningLight,
    error = OliveErrorLight,
    isDark = false,
)

private val CrimsonPaperPalette = OlivePalette(
    background = CrimsonBackground,
    surfaceCard = CrimsonCardSurface,
    surfaceElevated = Color(0xFFFCF6F4),
    accentTint = Color(0xFFF0E0DC),
    primary = CrimsonPrimary,
    primaryMuted = CrimsonPrimaryMuted,
    onPrimary = Color(0xFFF9F1EE),
    ink = CrimsonInk,
    mutedInk = CrimsonMutedInk,
    border = CrimsonBorder,
    success = OliveSuccessLight,
    warning = OliveWarningLight,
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
