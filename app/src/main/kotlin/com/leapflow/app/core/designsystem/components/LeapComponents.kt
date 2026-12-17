package com.leapflow.app.core.designsystem.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.leapflow.app.core.designsystem.theme.CardPalette
import com.leapflow.app.core.designsystem.theme.LocalLeapTokens
import com.leapflow.app.core.model.AppMode
import com.leapflow.app.core.model.Workflow
import com.leapflow.app.core.model.WorkflowIcon

/**
 * 极清冷珍珠空气感背景：为上层液态玻璃卡片提供真实的光学折射底色，干净克制不脏不彩。
 */
@Composable
fun LiquidAmbientCanvas(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val tokens = LocalLeapTokens.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(tokens.canvas)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            tokens.auraTopLeft.copy(alpha = 0.72f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.12f, size.height * 0.08f),
                        radius = size.width * 0.95f
                    ),
                    radius = size.width * 0.95f,
                    center = Offset(size.width * 0.12f, size.height * 0.08f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            tokens.card.copy(alpha = 0.52f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.88f, size.height * 0.36f),
                        radius = size.width * 0.85f
                    ),
                    radius = size.width * 0.85f,
                    center = Offset(size.width * 0.88f, size.height * 0.36f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            tokens.auraBottomRight.copy(alpha = 0.80f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.72f, size.height * 0.88f),
                        radius = size.width * 0.9f
                    ),
                    radius = size.width * 0.9f,
                    center = Offset(size.width * 0.72f, size.height * 0.88f)
                )
            },
        content = content
    )
}

/**
 * 液态玻璃基础容器（Liquid Glass）：
 * - 竖向光学半透明渐变体（顶部亮透、底部柔润）
 * - 斜向镜面折射高光描边（左上 100% 纯白高光 -> 右下极细冷影边）
 * - 极轻柔和环境投影
 */
@Composable
fun LiquidGlassBox(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    elevation: Dp = 6.dp,
    topAlpha: Float = 0.86f,
    bottomAlpha: Float = 0.62f,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val tokens = LocalLeapTokens.current
    val shape = RoundedCornerShape(cornerRadius)
    val rimBrush = Brush.linearGradient(
        colors = listOf(
            tokens.glassRimBright,
            tokens.glassRimMid,
            tokens.glassRimShadow
        )
    )
    val glassFill = Brush.verticalGradient(
        colors = listOf(
            tokens.card.copy(alpha = topAlpha),
            tokens.card.copy(alpha = bottomAlpha)
        )
    )

    val clickMod = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier

    Box(
        modifier = modifier
            .shadow(
                elevation = elevation,
                shape = shape,
                ambientColor = Color(0x1A0F172A),
                spotColor = Color(0x160F172A)
            )
            .clip(shape)
            .background(glassFill)
            .border(width = 1.1.dp, brush = rimBrush, shape = shape)
            .then(clickMod),
        content = content
    )
}

/**
 * P0 视觉主角：Apple Liquid Glass 液态玻璃指令卡片
 * 去除每张卡上杂乱的蓝色图钉，改为极克制的微光圆点 + 晶莹玻璃微透镜图标。
 */
@Composable
fun ShortcutGridCard(
    workflow: Workflow,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    onSheetSurface: Boolean = false,
    onMoreClick: (() -> Unit)? = null
) {
    val tokens = LocalLeapTokens.current
    val palette = CardPalette.fromKey(workflow.colorKey)
    val icon = WorkflowIcon.fromKey(workflow.iconKey)
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.965f else 1f,
        animationSpec = spring(dampingRatio = 0.70f, stiffness = 520f),
        label = "liquidCardScale"
    )
    val shape = RoundedCornerShape(if (compact) 18.dp else 20.dp)
    val rimBrush = Brush.linearGradient(
        colors = listOf(
            tokens.card,
            tokens.card.copy(alpha = 0.62f),
            Color(0x220F172A)
        )
    )
    val cardFill = if (onSheetSurface) {
        Brush.verticalGradient(
            listOf(
                tokens.card.copy(alpha = 0.94f),
                Color(0xD6EFF3F8)
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                tokens.card.copy(alpha = 0.92f),
                tokens.card.copy(alpha = 0.72f)
            )
        )
    }

    Box(
        modifier = modifier
            .scale(scale)
            .shadow(
                elevation = if (onSheetSurface) 3.dp else 7.dp,
                shape = shape,
                ambientColor = Color(0x180F172A),
                spotColor = Color(0x140F172A)
            )
            .clip(shape)
            .background(cardFill)
            .border(1.1.dp, rimBrush, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(if (compact) 12.dp else 13.dp)
            .height(if (compact) 74.dp else 86.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                // 轻拟物陶瓷微透镜图标（带微弱背框与高光斜边，不与白卡融合）
                val lensShape = RoundedCornerShape(if (compact) 10.dp else 11.dp)
                Box(
                    modifier = Modifier
                        .size(if (compact) 32.dp else 34.dp)
                        .shadow(2.5.dp, lensShape, ambientColor = Color(0x1C0F172A), spotColor = Color(0x160F172A))
                        .clip(lensShape)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0xFFF6F8FC),
                                    Color(0xFFE7EDF6)
                                )
                            )
                        )
                        .border(
                            width = 1.dp,
                            brush = Brush.verticalGradient(
                                listOf(
                                    Color(0xFFFFFFFF),
                                    Color(0xFFD0DAE8)
                                )
                            ),
                            shape = lensShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon.vector,
                        contentDescription = workflow.name,
                        tint = palette.tint,
                        modifier = Modifier.size(if (compact) 17.dp else 18.dp)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // 极简侧键固定微光指示点（替代吵闹的大图钉图标）
                    if (workflow.showInQuickSheet && !compact) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(tokens.accent.copy(alpha = 0.65f))
                        )
                    }
                    if (onMoreClick != null) {
                        IconButton(
                            onClick = onMoreClick,
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreHoriz,
                                contentDescription = "更多操作",
                                tint = tokens.textMuted,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            Column {
                Text(
                    text = workflow.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = workflow.subtitle.ifBlank { "${workflow.actions.size} 个步骤" },
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * 轻量液态玻璃分类筛选条：
 * 去除刺眼的纯黑选中块，改为晶莹玻璃选中滑块 + 轻透明未选文字，不抢下方主卡片焦点。
 */
@Composable
fun CategoryPillRow(
    categories: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp)
) {
    val tokens = LocalLeapTokens.current
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items(categories) { category ->
            val active = category == selected
            if (active) {
                LiquidGlassBox(
                    cornerRadius = 20.dp,
                    elevation = 4.dp,
                    topAlpha = 0.96f,
                    bottomAlpha = 0.80f,
                    onClick = { onSelect(category) }
                ) {
                    Text(
                        text = category,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = tokens.textPrimary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onSelect(category) }
                        .padding(horizontal = 13.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = category,
                        style = MaterialTheme.typography.labelLarge,
                        color = tokens.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
fun LightCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    elevation: Dp = 6.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    LiquidGlassBox(
        modifier = modifier,
        cornerRadius = cornerRadius,
        elevation = elevation,
        onClick = onClick
    ) {
        content()
    }
}

@Composable
fun ModeStatusPill(
    mode: AppMode,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalLeapTokens.current
    val dotColor = if (mode == AppMode.AUTO_GUARD) tokens.accent else tokens.success
    val label = if (mode == AppMode.AUTO_GUARD) "自动" else "手动"

    LiquidGlassBox(
        modifier = modifier,
        cornerRadius = 20.dp,
        elevation = 3.dp,
        topAlpha = 0.90f,
        bottomAlpha = 0.72f,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = tokens.textPrimary
            )
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val tokens = LocalLeapTokens.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = tokens.textPrimary
            )
            if (subtitle != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary
                )
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
    }
}
