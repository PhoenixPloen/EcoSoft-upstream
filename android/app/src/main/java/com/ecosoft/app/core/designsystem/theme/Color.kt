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

// region Raw palettes — DESIGN.md YAML, light is canonical.

internal val DarkPrimary = Color(0xFF81C784)
internal val DarkOnPrimary = Color(0xFF00390D)
internal val DarkPrimaryContainer = Color(0xFF1B5E20)
internal val DarkOnPrimaryContainer = Color(0xFFC8E6C9)
internal val DarkSecondary = Color(0xFF90CAF9)
internal val DarkOnSecondary = Color(0xFF003258)
internal val DarkSecondaryContainer = Color(0xFF0D47A1)
internal val DarkOnSecondaryContainer = Color(0xFFBBDEFB)
internal val DarkTertiary = Color(0xFFFFB74D)
internal val DarkOnTertiary = Color(0xFF4E1D00)
internal val DarkTertiaryContainer = Color(0xFFB23C00)
internal val DarkOnTertiaryContainer = Color(0xFFFFE0B2)
internal val DarkError = Color(0xFFEF9A9A)
internal val DarkOnError = Color(0xFF690005)
internal val DarkErrorContainer = Color(0xFF93000A)
internal val DarkOnErrorContainer = Color(0xFFFFCDD2)
internal val DarkBackground = Color(0xFF0F1510)
internal val DarkOnBackground = Color(0xFFE1E8E2)
internal val DarkSurface = Color(0xFF0F1510)
internal val DarkSurfaceDim = Color(0xFF0F1510)
internal val DarkSurfaceBright = Color(0xFF343E36)
internal val DarkSurfaceContainerLowest = Color(0xFF0A0F0B)
internal val DarkSurfaceContainerLow = Color(0xFF161D17)
internal val DarkSurfaceContainer = Color(0xFF1B231C)
internal val DarkSurfaceContainerHigh = Color(0xFF232D25)
internal val DarkSurfaceContainerHighest = Color(0xFF2C372E)
internal val DarkOnSurface = Color(0xFFE1E8E2)
internal val DarkSurfaceVariant = Color(0xFF3F4A41)
internal val DarkOnSurfaceVariant = Color(0xFFBFCAC0)
internal val DarkOutline = Color(0xFF89948B)
internal val DarkOutlineVariant = Color(0xFF3F4A41)
internal val DarkInverseSurface = Color(0xFFE1E8E2)
internal val DarkInverseOnSurface = Color(0xFF2C362E)
internal val DarkInversePrimary = Color(0xFF1B5E20)
internal val DarkSuccess = Color(0xFF81C784)
internal val DarkOnSuccess = Color(0xFF00390D)
internal val DarkSuccessContainer = Color(0xFF1B5E20)
internal val DarkOnSuccessContainer = Color(0xFFC8E6C9)
internal val DarkWarning = Color(0xFFFFD54F)
internal val DarkOnWarning = Color(0xFF3E2A00)
internal val DarkWarningContainer = Color(0xFF5C4000)
internal val DarkOnWarningContainer = Color(0xFFFFF9C4)

internal val LightPrimary = Color(0xFF1B5E20)
internal val LightOnPrimary = Color(0xFFFFFFFF)
internal val LightPrimaryContainer = Color(0xFFC8E6C9)
internal val LightOnPrimaryContainer = Color(0xFF0D3B12)
internal val LightSecondary = Color(0xFF1565C0)
internal val LightOnSecondary = Color(0xFFFFFFFF)
internal val LightSecondaryContainer = Color(0xFFBBDEFB)
internal val LightOnSecondaryContainer = Color(0xFF0A3871)
internal val LightTertiary = Color(0xFFE65100)
internal val LightOnTertiary = Color(0xFFFFFFFF)
internal val LightTertiaryContainer = Color(0xFFFFE0B2)
internal val LightOnTertiaryContainer = Color(0xFF5C1900)
internal val LightError = Color(0xFFD32F2F)
internal val LightOnError = Color(0xFFFFFFFF)
internal val LightErrorContainer = Color(0xFFFFCDD2)
internal val LightOnErrorContainer = Color(0xFF7F0000)
internal val LightBackground = Color(0xFFF6F9F6)
internal val LightOnBackground = Color(0xFF1A241C)
internal val LightSurface = Color(0xFFF6F9F6)
internal val LightSurfaceDim = Color(0xFFDCE5DD)
internal val LightSurfaceBright = Color(0xFFF6F9F6)
internal val LightSurfaceContainerLowest = Color(0xFFFFFFFF)
internal val LightSurfaceContainerLow = Color(0xFFF0F6F1)
internal val LightSurfaceContainer = Color(0xFFEBF3EC)
internal val LightSurfaceContainerHigh = Color(0xFFE3EDE4)
internal val LightSurfaceContainerHighest = Color(0xFFDCE8DD)
internal val LightOnSurface = Color(0xFF1A241C)
internal val LightSurfaceVariant = Color(0xFFDCE5DD)
internal val LightOnSurfaceVariant = Color(0xFF4A574C)
internal val LightOutline = Color(0xFF728074)
internal val LightOutlineVariant = Color(0xFFC2CEC3)
internal val LightInverseSurface = Color(0xFF2C362E)
internal val LightInverseOnSurface = Color(0xFFEDF4EE)
internal val LightInversePrimary = Color(0xFF81C784)
internal val LightSuccess = Color(0xFF2E7D32)
internal val LightOnSuccess = Color(0xFFFFFFFF)
internal val LightSuccessContainer = Color(0xFFC8E6C9)
internal val LightOnSuccessContainer = Color(0xFF0D3B12)
internal val LightWarning = Color(0xFFF9A825)
internal val LightOnWarning = Color(0xFF1A241C)
internal val LightWarningContainer = Color(0xFFFFF9C4)
internal val LightOnWarningContainer = Color(0xFF5D4000)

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
 * Design-system extensions not expressible in Material 3: success, warning and
 * the five NTP 900.058:2019 stream colours. Green/red reuse the semantic pairs.
 */
@Immutable
data class EcoExtendedColors(
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val onWarning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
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
    warning = DarkWarning,
    onWarning = DarkOnWarning,
    warningContainer = DarkWarningContainer,
    onWarningContainer = DarkOnWarningContainer,
    priorityHigh = DarkError,
    onPriorityHigh = DarkOnError,
    priorityHighContainer = DarkErrorContainer,
    onPriorityHighContainer = DarkOnErrorContainer,
    priorityMedium = DarkWarning,
    onPriorityMedium = DarkOnWarning,
    priorityMediumContainer = DarkWarningContainer,
    onPriorityMediumContainer = DarkOnWarningContainer,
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
    warning = LightWarning,
    onWarning = LightOnWarning,
    warningContainer = LightWarningContainer,
    onWarningContainer = LightOnWarningContainer,
    priorityHigh = LightError,
    onPriorityHigh = LightOnError,
    priorityHighContainer = LightErrorContainer,
    onPriorityHighContainer = LightOnErrorContainer,
    priorityMedium = LightWarning,
    onPriorityMedium = LightOnWarning,
    priorityMediumContainer = LightWarningContainer,
    onPriorityMediumContainer = LightOnWarningContainer,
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
        // A green-tinted near-black; reuses the light inverse-surface tone so
        // the dot reads on sage surfaces without adding a new literal.
        color = LightInverseSurface,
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
