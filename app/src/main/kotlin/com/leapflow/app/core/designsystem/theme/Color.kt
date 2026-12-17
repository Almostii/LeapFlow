package com.leapflow.app.core.designsystem.theme

import androidx.compose.ui.graphics.Color

// Apple iOS System Light Palette (95% Achromatic Neutral, 5% Restrained Accent)
val AppleGroupedBg = Color(0xFFF2F2F7)      // systemGroupedBackground
val ApplePureWhite = Color(0xFFFFFFFF)      // secondarySystemGroupedBackground
val AppleTertiaryFill = Color(0xFFEBEBF0)   // tertiarySystemFill (search bar, segmented track)
val AppleSubtleFill = Color(0xFFF5F5F7)     // soft tile fill on pure white sheet
val AppleHairline = Color(0xFFE5E5EA)       // opaqueSeparator
val AppleGlassWhite = Color(0xF5FFFFFF)     // frosted modal / dock surface
val AppleGrabber = Color(0xFFC7C7CC)        // sheet grabber & chevron

val AppleLabel = Color(0xFF1C1C1E)          // primary label
val AppleSecondaryLabel = Color(0xFF8E8E93) // secondaryLabel
val AppleTertiaryLabel = Color(0xFFAEAEB2)  // tertiaryLabel

val AppleBlue = Color(0xFF007AFF)           // systemBlue
val AppleBlueSoft = Color(0x16007AFF)       // ultra-subtle tint pill
val AppleGreen = Color(0xFF34C759)          // systemGreen (iOS Switch & ready dot)
val AppleOrange = Color(0xFFFF9500)         // systemOrange (subtle warning)
val AppleRed = Color(0xFFFF3B30)            // systemRed (destructive)

/**
 * 克制的 Apple 图标点缀色：仅用于白色卡片内的小图标胶囊，绝不铺满整张卡片。
 */
enum class CardPalette(
    val key: String,
    val label: String,
    val tint: Color,
    val badgeBg: Color
) {
    GRAPHITE("graphite", "石墨黑", Color(0xFF1C1C1E), Color(0xFFF2F2F7)),
    BLUE("cobalt", "系统蓝", Color(0xFF007AFF), Color(0x14007AFF)),
    GREEN("emerald", "森林绿", Color(0xFF28A745), Color(0x1428A745)),
    SLATE("azure", "钛灰蓝", Color(0xFF486581), Color(0x14486581)),
    INDIGO("violet", "深靛蓝", Color(0xFF5856D6), Color(0x145856D6)),
    ORANGE("amber", "暖橘棕", Color(0xFFE07A00), Color(0x14E07A00)),
    CORAL("coral", "赤陶红", Color(0xFFD94A38), Color(0x14D94A38)),
    ROSE("rose", "梅子粉", Color(0xFFC94B77), Color(0x14C94B77));

    companion object {
        fun fromKey(key: String): CardPalette = entries.firstOrNull { it.key == key } ?: GRAPHITE
    }
}
