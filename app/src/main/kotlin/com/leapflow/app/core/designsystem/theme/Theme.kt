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
    val canvas: Color = PureCanvas,
    val card: Color = PureWhite,
    val surfaceMuted: Color = SoftSurface,
    val border: Color = SoftBorder,
    val glassPanel: Color = GlassWhitePanel,
    val glassRim: Color = GlassWhiteRim,
    val textPrimary: Color = InkPrimary,
    val textSecondary: Color = InkSecondary,
    val textMuted: Color = InkMuted,
    val accent: Color = BrandCobalt,
    val accentSoft: Color = BrandCobaltSoft,
    val success: Color = SemanticSuccess,
    val warning: Color = SemanticWarning,
    val danger: Color = SemanticDanger
)

val LocalLeapTokens = staticCompositionLocalOf { LeapLightTokens() }

private val PureLightColorScheme = lightColorScheme(
    primary = BrandCobalt,
    onPrimary = PureWhite,
    primaryContainer = BrandCobaltSoft,
    onPrimaryContainer = BrandCobalt,
    background = PureCanvas,
    onBackground = InkPrimary,
    surface = PureWhite,
    onSurface = InkPrimary,
    surfaceVariant = SoftSurface,
    onSurfaceVariant = InkSecondary,
    outline = SoftBorder,
    error = SemanticDanger,
    onError = PureWhite
)

@Composable
fun LeapFlowTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLeapTokens provides LeapLightTokens()) {
        MaterialTheme(
            colorScheme = PureLightColorScheme,
            typography = LeapTypography,
            content = content
        )
    }
}
