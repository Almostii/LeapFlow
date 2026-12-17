package com.leapflow.app.core.designsystem.theme

import androidx.compose.ui.graphics.Color

// Pure Light Snow & Mist Palette (Light-Only Design System)
val PureCanvas = Color(0xFFF4F6FA)
val PureWhite = Color(0xFFFFFFFF)
val SoftSurface = Color(0xFFEEF2F8)
val SoftBorder = Color(0xFFE2E8F2)
val GlassWhitePanel = Color(0xF5FFFFFF)
val GlassWhiteRim = Color(0xFFFFFFFF)

val InkPrimary = Color(0xFF0F172A)
val InkSecondary = Color(0xFF52607A)
val InkMuted = Color(0xFF8A97AE)

val BrandCobalt = Color(0xFF3B66FF)
val BrandCobaltSoft = Color(0xFFEAF0FF)
val SemanticSuccess = Color(0xFF10B981)
val SemanticWarning = Color(0xFFF59E0B)
val SemanticDanger = Color(0xFFEF4444)

// 8 Curated Luminous Card Gradients tuned for crisp white surfaces
enum class CardPalette(
    val key: String,
    val label: String,
    val start: Color,
    val end: Color,
    val tint: Color
) {
    COBALT("cobalt", "晴空蓝", Color(0xFF4C7BFF), Color(0xFF2B54E6), Color(0xFF3B66FF)),
    EMERALD("emerald", "青翠绿", Color(0xFF16C79A), Color(0xFF0D9473), Color(0xFF10B981)),
    CORAL("coral", "珊瑚橘", Color(0xFFFF7A59), Color(0xFFE84C3D), Color(0xFFF96342)),
    VIOLET("violet", "鸢尾紫", Color(0xFF8B62FF), Color(0xFF633CE8), Color(0xFF7C4DFF)),
    AZURE("azure", "冰川青", Color(0xFF22B8EE), Color(0xFF0284C7), Color(0xFF0EA5E9)),
    AMBER("amber", "暖阳金", Color(0xFFFFB224), Color(0xFFD97706), Color(0xFFF59E0B)),
    ROSE("rose", "绯樱粉", Color(0xFFF45C9B), Color(0xFFDB2777), Color(0xFFEC4899)),
    GRAPHITE("graphite", "星岩灰", Color(0xFF5B6B84), Color(0xFF334155), Color(0xFF475569));

    companion object {
        fun fromKey(key: String): CardPalette = entries.firstOrNull { it.key == key } ?: COBALT
    }
}
