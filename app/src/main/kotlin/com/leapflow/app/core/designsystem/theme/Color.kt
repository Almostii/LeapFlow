package com.leapflow.app.core.designsystem.theme

import androidx.compose.ui.graphics.Color

// Apple Liquid Glass Light Palette (Cool Pearl Air + Translucent Specular Glass)
val LiquidCanvasBase = Color(0xFFEDF1F7)        // crisp cool pearl mist
val LiquidAuraTopLeft = Color(0xFFD8E6FF)       // whisper-soft cool ice glow (gives glass refraction)
val LiquidAuraBottomRight = Color(0xFFE5ECF8)   // soft titanium silver ambient glow

val LiquidGlassTop = Color(0xEBFFFFFF)          // bright top specular glass fill
val LiquidGlassBottom = Color(0xB8FFFFFF)       // translucent lower glass fill
val LiquidGlassSheetTop = Color(0xF2FFFFFF)     // frosted modal sheet top
val LiquidGlassSheetBottom = Color(0xDCFFFFFF)  // frosted modal sheet bottom
val LiquidGlassRimBright = Color(0xFFFFFFFF)    // top-left 100% specular highlight edge
val LiquidGlassRimMid = Color(0x66FFFFFF)       // mid glass edge
val LiquidGlassRimShadow = Color(0x1C0F172A)    // bottom-right subtle refractive edge

val ApplePureWhite = Color(0xFFFFFFFF)
val AppleSubtleFill = Color(0x99EEF2F8)
val AppleTertiaryFill = Color(0xB8E4E9F2)
val AppleHairline = Color(0x220F172A)
val AppleGrabber = Color(0xFFBFC6D4)

val AppleLabel = Color(0xFF14181F)
val AppleSecondaryLabel = Color(0xFF6B7485)
val AppleTertiaryLabel = Color(0xFF9AA3B5)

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
    GRAPHITE("graphite", "石墨黑", Color(0xFF1A1F29), Color(0x1014181F)),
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
