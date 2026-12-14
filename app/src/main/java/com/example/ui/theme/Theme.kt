package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class PolyExtendedColors(
    val isDark: Boolean,
    val peach: Color,
    val matcha: Color,
    val lavender: Color,
    val butter: Color,
    val iceBlue: Color,
    val softPink: Color,
    val cream: Color,
    val charcoal: Color,
    val surfaceRaised: Color,
    val surfaceRecessed: Color,
    val dotGrid: Color,
    val meterGreen: Color,
    val recordRed: Color,
    val clipRed: Color,
    val reducedMotion: Boolean
)

val LocalPolyColors = staticCompositionLocalOf {
    PolyExtendedColors(
        isDark = false,
        peach = PolyPeach,
        matcha = PolyMatcha,
        lavender = PolyLavender,
        butter = PolyButter,
        iceBlue = PolyIceBlue,
        softPink = PolySoftPink,
        cream = PolyCream,
        charcoal = PolyCharcoal,
        surfaceRaised = CreamLightest,
        surfaceRecessed = CreamContainer,
        dotGrid = OutlineWarm.copy(alpha = 0.45f),
        meterGreen = SignalActive,
        recordRed = SignalRecord,
        clipRed = SignalClip,
        reducedMotion = false
    )
}

private val LightPolyColorScheme = lightColorScheme(
    primary = PolyCharcoal,
    onPrimary = PolyCream,
    primaryContainer = PolyPeach,
    onPrimaryContainer = PolyCharcoal,
    secondary = PolyMatcha,
    onSecondary = PolyCharcoal,
    secondaryContainer = PolyIceBlue,
    onSecondaryContainer = PolyCharcoal,
    tertiary = PolyLavender,
    onTertiary = PolyCharcoal,
    tertiaryContainer = PolyButter,
    onTertiaryContainer = PolyCharcoal,
    background = CreamSurface,
    onBackground = CharcoalInk,
    surface = CreamSurface,
    onSurface = CharcoalInk,
    surfaceVariant = CreamContainer,
    onSurfaceVariant = CharcoalMuted,
    surfaceContainerLowest = CreamLightest,
    surfaceContainerLow = CreamSurface,
    surfaceContainer = CreamContainer,
    surfaceContainerHigh = CreamContainerHigh,
    outline = OutlineWarm,
    outlineVariant = OutlineWarm.copy(alpha = 0.55f),
    error = SignalClip,
    onError = PolyCream
)

private val DarkPolyColorScheme = darkColorScheme(
    primary = PolyPeach,
    onPrimary = PolyCharcoal,
    primaryContainer = CharcoalContainerHigh,
    onPrimaryContainer = PolyPeach,
    secondary = PolyMatcha,
    onSecondary = PolyCharcoal,
    secondaryContainer = CharcoalContainerHigh,
    onSecondaryContainer = PolyMatcha,
    tertiary = PolyLavender,
    onTertiary = PolyCharcoal,
    tertiaryContainer = CharcoalContainerHigh,
    onTertiaryContainer = PolyLavender,
    background = CharcoalDeep,
    onBackground = CreamInk,
    surface = CharcoalSurface,
    onSurface = CreamInk,
    surfaceVariant = CharcoalContainer,
    onSurfaceVariant = CreamMuted,
    surfaceContainerLowest = CharcoalDeep,
    surfaceContainerLow = CharcoalSurface,
    surfaceContainer = CharcoalContainer,
    surfaceContainerHigh = CharcoalContainerHigh,
    outline = OutlineDark,
    outlineVariant = OutlineDark.copy(alpha = 0.6f),
    error = SignalClip,
    onError = PolyCharcoal
)

val PolyShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun PolyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    reducedMotion: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkPolyColorScheme else LightPolyColorScheme
    val extended = PolyExtendedColors(
        isDark = darkTheme,
        peach = PolyPeach,
        matcha = PolyMatcha,
        lavender = PolyLavender,
        butter = PolyButter,
        iceBlue = PolyIceBlue,
        softPink = PolySoftPink,
        cream = PolyCream,
        charcoal = PolyCharcoal,
        surfaceRaised = if (darkTheme) CharcoalContainer else CreamLightest,
        surfaceRecessed = if (darkTheme) CharcoalDeep else CreamContainer,
        dotGrid = if (darkTheme) OutlineDark.copy(alpha = 0.4f) else OutlineWarm.copy(alpha = 0.45f),
        meterGreen = SignalActive,
        recordRed = SignalRecord,
        clipRed = SignalClip,
        reducedMotion = reducedMotion
    )

    CompositionLocalProvider(LocalPolyColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PolyTypography,
            shapes = PolyShapes,
            content = content
        )
    }
}
