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
    val canvas: Color = LiquidCanvasBase,
    val auraTopLeft: Color = LiquidAuraTopLeft,
    val auraBottomRight: Color = LiquidAuraBottomRight,
    val card: Color = ApplePureWhite,
    val glassTop: Color = LiquidGlassTop,
    val glassBottom: Color = LiquidGlassBottom,
    val glassSheetTop: Color = LiquidGlassSheetTop,
    val glassSheetBottom: Color = LiquidGlassSheetBottom,
    val glassRimBright: Color = LiquidGlassRimBright,
    val glassRimMid: Color = LiquidGlassRimMid,
    val glassRimShadow: Color = LiquidGlassRimShadow,
    val surfaceMuted: Color = AppleSubtleFill,
    val controlFill: Color = AppleTertiaryFill,
    val border: Color = AppleHairline,
    val glassPanel: Color = LiquidGlassSheetTop,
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

private val LiquidLightColorScheme = lightColorScheme(
    primary = AppleBlue,
    onPrimary = ApplePureWhite,
    primaryContainer = AppleBlueSoft,
    onPrimaryContainer = AppleBlue,
    background = LiquidCanvasBase,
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
            colorScheme = LiquidLightColorScheme,
            typography = LeapTypography,
            content = content
        )
    }
}
