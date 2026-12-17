package com.leapflow.app.core.designsystem.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class LeapLightTokens(
    val canvas: Color = AppleGroupedBg,
    val card: Color = ApplePureWhite,
    val surfaceMuted: Color = AppleSubtleFill,
    val controlFill: Color = AppleTertiaryFill,
    val border: Color = AppleHairline,
    val glassPanel: Color = AppleGlassWhite,
    val grabber: Color = AppleGrabber,
    val textPrimary: Color = AppleLabel,
    val textSecondary: Color = AppleSecondaryLabel,
    val textMuted: Color = AppleTertiaryLabel,
    val accent: Color = AppleBlue,
    val accentSoft: Color = AppleBlueSoft,
    val success: Color = AppleGreen,
    val warning: Color = AppleOrange,
    val danger: Color = AppleRed
)

val LocalLeapTokens = staticCompositionLocalOf { LeapLightTokens() }

private val AppleLightColorScheme = lightColorScheme(
    primary = AppleBlue,
    onPrimary = ApplePureWhite,
    primaryContainer = AppleBlueSoft,
    onPrimaryContainer = AppleBlue,
    background = AppleGroupedBg,
    onBackground = AppleLabel,
    surface = ApplePureWhite,
    onSurface = AppleLabel,
    surfaceVariant = AppleSubtleFill,
    onSurfaceVariant = AppleSecondaryLabel,
    outline = AppleHairline,
    error = AppleRed,
    onError = ApplePureWhite
)

@Composable
fun LeapFlowTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLeapTokens provides LeapLightTokens()) {
        MaterialTheme(
            colorScheme = AppleLightColorScheme,
            typography = LeapTypography,
            content = content
        )
    }
}
