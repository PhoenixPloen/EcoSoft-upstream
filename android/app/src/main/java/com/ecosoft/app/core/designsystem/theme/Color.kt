package com.ecosoft.app.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Colour tokens from DESIGN.md §Colors. Every literal in the app MUST come from
 * this file (or the stream extension below, which DESIGN.md authorises as a
 * legal identifier of NTP 900.058:2019).
 */

// region Raw palettes — DESIGN.md YAML, dark is canonical.

internal val DarkPrimary = Color(0xFFE0CEFF)
internal val DarkOnPrimary = Color(0xFF392364)
internal val DarkPrimaryContainer = Color(0xFFC7AEF9)
internal val DarkOnPrimaryContainer = Color(0xFF543E80)
internal val DarkSecondary = Color(0xFFD0BFE9)
internal val DarkOnSecondary = Color(0xFF362A4C)
internal val DarkSecondaryContainer = Color(0xFF504366)
internal val DarkOnSecondaryContainer = Color(0xFFC2B1DB)
internal val DarkTertiary = Color(0xFFBCDBEA)
internal val DarkOnTertiary = Color(0xFF153440)
internal val DarkTertiaryContainer = Color(0xFFA1BFCE)
internal val DarkOnTertiaryContainer = Color(0xFF314E5B)
internal val DarkError = Color(0xFFFFB4AB)
internal val DarkOnError = Color(0xFF690005)
internal val DarkErrorContainer = Color(0xFF93000A)
internal val DarkOnErrorContainer = Color(0xFFFFDAD6)
internal val DarkBackground = Color(0xFF161218)
internal val DarkOnBackground = Color(0xFFE9E0E8)
internal val DarkSurface = Color(0xFF161218)
internal val DarkSurfaceDim = Color(0xFF161218)
internal val DarkSurfaceBright = Color(0xFF3C373E)
internal val DarkSurfaceContainerLowest = Color(0xFF100D13)
internal val DarkSurfaceContainerLow = Color(0xFF1E1A20)
internal val DarkSurfaceContainer = Color(0xFF221E24)
internal val DarkSurfaceContainerHigh = Color(0xFF2D282F)
internal val DarkSurfaceContainerHighest = Color(0xFF38333A)
internal val DarkOnSurface = Color(0xFFE9E0E8)
internal val DarkSurfaceVariant = Color(0xFF49454F)
internal val DarkOnSurfaceVariant = Color(0xFFCBC4D1)
internal val DarkOutline = Color(0xFF948E9A)
internal val DarkOutlineVariant = Color(0xFF49454F)
internal val DarkInverseSurface = Color(0xFFE9E0E8)
internal val DarkInverseOnSurface = Color(0xFF332F35)
internal val DarkInversePrimary = Color(0xFF685296)
internal val DarkSuccess = Color(0xFF88D982)
internal val DarkOnSuccess = Color(0xFF003909)
internal val DarkSuccessContainer = Color(0xFF005312)
internal val DarkOnSuccessContainer = Color(0xFFA3F69C)

internal val LightPrimary = Color(0xFF685296)
internal val LightOnPrimary = Color(0xFFFFFFFF)
internal val LightPrimaryContainer = Color(0xFFC7AEF9)
internal val LightOnPrimaryContainer = Color(0xFF543E80)
internal val LightSecondary = Color(0xFF66587C)
internal val LightOnSecondary = Color(0xFFFFFFFF)
internal val LightSecondaryContainer = Color(0xFFE4D3FE)
internal val LightOnSecondaryContainer = Color(0xFF66597D)
internal val LightTertiary = Color(0xFF45626F)
internal val LightOnTertiary = Color(0xFFFFFFFF)
internal val LightTertiaryContainer = Color(0xFFA1BFCE)
internal val LightOnTertiaryContainer = Color(0xFF314E5B)
internal val LightError = Color(0xFFBA1A1A)
internal val LightOnError = Color(0xFFFFFFFF)
internal val LightErrorContainer = Color(0xFFFFDAD6)
internal val LightOnErrorContainer = Color(0xFF93000A)
internal val LightBackground = Color(0xFFFFF7FD)
internal val LightOnBackground = Color(0xFF1E1A20)
internal val LightSurface = Color(0xFFFFF7FD)
internal val LightSurfaceDim = Color(0xFFE0D7E0)
internal val LightSurfaceBright = Color(0xFFFFF7FD)
internal val LightSurfaceContainerLowest = Color(0xFFFFFFFF)
internal val LightSurfaceContainerLow = Color(0xFFFAF1FA)
internal val LightSurfaceContainer = Color(0xFFF4EBF4)
internal val LightSurfaceContainerHigh = Color(0xFFEFE5EE)
internal val LightSurfaceContainerHighest = Color(0xFFE9E0E8)
internal val LightOnSurface = Color(0xFF1E1A20)
internal val LightSurfaceVariant = Color(0xFFE7E0ED)
internal val LightOnSurfaceVariant = Color(0xFF49454F)
internal val LightOutline = Color(0xFF7A7580)
internal val LightOutlineVariant = Color(0xFFCBC4D1)
internal val LightInverseSurface = Color(0xFF332F35)
internal val LightInverseOnSurface = Color(0xFFF7EEF7)
internal val LightInversePrimary = Color(0xFFD2BBFF)
internal val LightSuccess = Color(0xFF1B6D24)
internal val LightOnSuccess = Color(0xFFFFFFFF)
internal val LightSuccessContainer = Color(0xFFA3F69C)
internal val LightOnSuccessContainer = Color(0xFF002204)

// endregion

internal val EcoDarkColorScheme: ColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    inversePrimary = DarkInversePrimary,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkTertiary,
    onTertiary = DarkOnTertiary,
    tertiaryContainer = DarkTertiaryContainer,
    onTertiaryContainer = DarkOnTertiaryContainer,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceTint = DarkPrimary,
    inverseSurface = DarkInverseSurface,
    inverseOnSurface = DarkInverseOnSurface,
    error = DarkError,
    onError = DarkOnError,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    scrim = Color(0xFF000000),
    surfaceBright = DarkSurfaceBright,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerHighest = DarkSurfaceContainerHighest,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainerLowest = DarkSurfaceContainerLowest,
    surfaceDim = DarkSurfaceDim,
)

internal val EcoLightColorScheme: ColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    inversePrimary = LightInversePrimary,
    secondary = LightSecondary,
    onSecondary = LightOnSecondary,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightOnSecondaryContainer,
    tertiary = LightTertiary,
    onTertiary = LightOnTertiary,
    tertiaryContainer = LightTertiaryContainer,
    onTertiaryContainer = LightOnTertiaryContainer,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceTint = LightPrimary,
    inverseSurface = LightInverseSurface,
    inverseOnSurface = LightInverseOnSurface,
    error = LightError,
    onError = LightOnError,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightOnErrorContainer,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    scrim = Color(0xFF000000),
    surfaceBright = LightSurfaceBright,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainerHighest = LightSurfaceContainerHighest,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainerLowest = LightSurfaceContainerLowest,
    surfaceDim = LightSurfaceDim,
)

/** A normative waste-stream colour: dot/icon, container and high-contrast text. */
@Immutable
data class StreamColors(
    val color: Color,
    val container: Color,
    val onContainer: Color,
)

/**
 * Design-system extensions not expressible in Material 3: success and the five
 * NTP 900.058:2019 stream colours. Green/red reuse the semantic pairs.
 */
@Immutable
data class EcoExtendedColors(
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val priorityHigh: Color,
    val onPriorityHigh: Color,
    val priorityHighContainer: Color,
    val onPriorityHighContainer: Color,
    val priorityMedium: Color,
    val onPriorityMedium: Color,
    val priorityMediumContainer: Color,
    val onPriorityMediumContainer: Color,
    val priorityLow: Color,
    val onPriorityLow: Color,
    val priorityLowContainer: Color,
    val onPriorityLowContainer: Color,
    val streamGreen: StreamColors,
    val streamBlack: StreamColors,
    val streamBrown: StreamColors,
    val streamRed: StreamColors,
    val streamSpecial: StreamColors,
)

internal val DarkExtendedColors = EcoExtendedColors(
    success = DarkSuccess,
    onSuccess = DarkOnSuccess,
    successContainer = DarkSuccessContainer,
    onSuccessContainer = DarkOnSuccessContainer,
    priorityHigh = DarkError,
    onPriorityHigh = DarkOnError,
    priorityHighContainer = DarkErrorContainer,
    onPriorityHighContainer = DarkOnErrorContainer,
    priorityMedium = DarkTertiary,
    onPriorityMedium = DarkOnTertiary,
    priorityMediumContainer = DarkTertiaryContainer,
    onPriorityMediumContainer = DarkOnTertiaryContainer,
    priorityLow = DarkSuccess,
    onPriorityLow = DarkOnSuccess,
    priorityLowContainer = DarkSuccessContainer,
    onPriorityLowContainer = DarkOnSuccessContainer,
    streamGreen = StreamColors(
        color = DarkSuccess,
        container = DarkSuccessContainer,
        onContainer = DarkOnSuccessContainer,
    ),
    streamBlack = StreamColors(
        // The norm's "black" is a dark neutral; on a dark canvas it is rendered
        // with the outline tone so the dot never disappears.
        color = DarkOutline,
        container = DarkSurfaceContainerHighest,
        onContainer = DarkOnSurface,
    ),
    streamBrown = StreamColors(
        color = Color(0xFFE0B68E),
        container = Color(0xFF5A3A22),
        onContainer = Color(0xFFFFDCC1),
    ),
    streamRed = StreamColors(
        color = DarkError,
        container = DarkErrorContainer,
        onContainer = DarkOnErrorContainer,
    ),
    streamSpecial = StreamColors(
        // DESIGN.md: the norm assigns no colour; use outline + highest surface.
        color = DarkOutline,
        container = DarkSurfaceContainerHighest,
        onContainer = DarkOnSurface,
    ),
)

internal val LightExtendedColors = EcoExtendedColors(
    success = LightSuccess,
    onSuccess = LightOnSuccess,
    successContainer = LightSuccessContainer,
    onSuccessContainer = LightOnSuccessContainer,
    priorityHigh = LightError,
    onPriorityHigh = LightOnError,
    priorityHighContainer = LightErrorContainer,
    onPriorityHighContainer = LightOnErrorContainer,
    priorityMedium = LightTertiary,
    onPriorityMedium = LightOnTertiary,
    priorityMediumContainer = LightTertiaryContainer,
    onPriorityMediumContainer = LightOnTertiaryContainer,
    priorityLow = LightSuccess,
    onPriorityLow = LightOnSuccess,
    priorityLowContainer = LightSuccessContainer,
    onPriorityLowContainer = LightOnSuccessContainer,
    streamGreen = StreamColors(
        color = LightSuccess,
        container = LightSuccessContainer,
        onContainer = LightOnSuccessContainer,
    ),
    streamBlack = StreamColors(
        color = Color(0xFF3B3740),
        container = LightSurfaceContainerHighest,
        onContainer = LightOnSurface,
    ),
    streamBrown = StreamColors(
        color = Color(0xFF6B4423),
        container = Color(0xFFF5DEC8),
        onContainer = Color(0xFF2B1700),
    ),
    streamRed = StreamColors(
        color = LightError,
        container = LightErrorContainer,
        onContainer = LightOnErrorContainer,
    ),
    streamSpecial = StreamColors(
        color = LightOutline,
        container = LightSurfaceContainerHighest,
        onContainer = LightOnSurface,
    ),
)
