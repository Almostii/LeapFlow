package com.leapflow.app.core.designsystem.theme

import androidx.compose.ui.graphics.Color

// Soft Eye-Comfort Liquid Glass Palette (White reference calibrated to rgb(249, 249, 249) / #F9F9F9)
val LiquidCanvasBase = Color(0xFFE8ECF3)        // softly muted pearl gray canvas
val LiquidAuraTopLeft = Color(0xFFD5E1F2)       // calm cool mist glow
val LiquidAuraBottomRight = Color(0xFFDDE4F0)   // soft titanium ambient glow

val ApplePureWhite = Color(0xFFF9F9F9)          // rgb(249, 249, 249) calibrated soft white
val LiquidGlassTop = Color(0xECF9F9F9)          // soft off-white top glass fill
val LiquidGlassBottom = Color(0xBEF9F9F9)       // translucent lower glass fill
val LiquidGlassSheetTop = Color(0xF2F9F9F9)     // frosted modal sheet top
val LiquidGlassSheetBottom = Color(0xDCEAF0F7)  // frosted modal sheet bottom
val LiquidGlassRimBright = Color(0xFFF9F9F9)    // calibrated soft-white specular edge
val LiquidGlassRimMid = Color(0x66F9F9F9)       // mid refractive edge
val LiquidGlassRimShadow = Color(0x200F172A)    // bottom-right subtle cool edge

val AppleSubtleFill = Color(0xA6E6EBF2)
val AppleTertiaryFill = Color(0xC0DCE2EC)
val AppleHairline = Color(0x220F172A)
val AppleGrabber = Color(0xFFB5BDCB)

val AppleLabel = Color(0xFF161B22)
val AppleSecondaryLabel = Color(0xFF667082)
val AppleTertiaryLabel = Color(0xFF939DB0)

val AppleBlue = Color(0xFF007AFF)
val AppleBlueSoft = Color(0x14007AFF)
val AppleGreen = Color(0xFF2CC865)
val AppleOrange = Color(0xFFF08C00)
val AppleRed = Color(0xFFFF3B30)

/**
 * 极度克制的单色图标点缀：仅用于玻璃透镜内的小图标，保持整屏纯净无杂色。
 */
enum class CardPalette(
    val key: String,
    val label: String,
    val tint: Color,
    val badgeBg: Color
) {
    GRAPHITE("graphite", "石墨黑", Color(0xFF1C212B), Color(0x1014181F)),
    BLUE("cobalt", "苹果蓝", Color(0xFF007AFF), Color(0x14007AFF)),
    GREEN("emerald", "翠微绿", Color(0xFF1F9D55), Color(0x141F9D55)),
    SLATE("azure", "钛灰蓝", Color(0xFF475569), Color(0x14475569)),
    INDIGO("violet", "深靛蓝", Color(0xFF5856D6), Color(0x145856D6)),
    ORANGE("amber", "暖琥珀", Color(0xFFD97706), Color(0x14D97706)),
    CORAL("coral", "赤陶红", Color(0xFFDC4C3E), Color(0x14DC4C3E)),
    ROSE("rose", "绯梅粉", Color(0xFFC84B78), Color(0x14C84B78));

    companion object {
        fun fromKey(key: String): CardPalette = entries.firstOrNull { it.key == key } ?: GRAPHITE
    }
}
