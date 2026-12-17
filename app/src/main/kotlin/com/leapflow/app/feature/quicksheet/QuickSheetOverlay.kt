package com.leapflow.app.feature.quicksheet

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.leapflow.app.core.designsystem.components.CategoryPillRow
import com.leapflow.app.core.designsystem.components.LiquidGlassBox
import com.leapflow.app.core.designsystem.components.ModeStatusPill
import com.leapflow.app.core.designsystem.components.ShortcutGridCard
import com.leapflow.app.core.designsystem.theme.LocalLeapTokens
import com.leapflow.app.core.model.AppMode
import com.leapflow.app.core.model.Workflow

/**
 * Apple Liquid Glass 液态玻璃侧键面板：
 * 晶莹半透明悬浮玻璃壳 + 镜面高光环边 + 柔和通透瓦片网格。
 */
@Composable
fun QuickSheetOverlay(
    workflows: List<Workflow>,
    appMode: AppMode,
    onRunWorkflow: (Workflow) -> Unit,
    onToggleMode: () -> Unit,
    onOpenMainApp: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalLeapTokens.current
    val pinned = remember(workflows) { workflows.filter { it.showInQuickSheet } }
    val categories = remember(pinned) { listOf("全部") + pinned.map { it.category }.distinct() }
    var selectedCategory by remember { mutableStateOf("全部") }

    val visibleItems = remember(pinned, selectedCategory) {
        if (selectedCategory == "全部") pinned else pinned.filter { it.category == selectedCategory }
    }

    val sheetShape = RoundedCornerShape(34.dp)
    val sheetRim = Brush.linearGradient(
        listOf(
            Color.White,
            Color.White.copy(alpha = 0.65f),
            Color(0x200F172A)
        )
    )
    val sheetFill = Brush.verticalGradient(
        listOf(
            Color(0xF0FFFFFF),
            Color(0xDCEEF3FA)
        )
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0x280F172A))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp)
                .navigationBarsPadding()
                .shadow(
                    elevation = 22.dp,
                    shape = sheetShape,
                    ambientColor = Color(0x260F172A),
                    spotColor = Color(0x200F172A)
                )
                .clip(sheetShape)
                .background(sheetFill)
                .border(1.2.dp, sheetRim, sheetShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(36.dp)
                        .height(4.5.dp)
                        .clip(CircleShape)
                        .background(tokens.grabber.copy(alpha = 0.85f))
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "LeapFlow",
                            style = MaterialTheme.typography.titleLarge,
                            color = tokens.textPrimary
                        )
                        Text(
                            text = "侧键液态面板 · 轻触即达",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ModeStatusPill(mode = appMode, onClick = onToggleMode)
                        LiquidGlassBox(
                            cornerRadius = 15.dp,
                            elevation = 2.dp,
                            topAlpha = 0.90f,
                            bottomAlpha = 0.72f,
                            onClick = onDismiss
                        ) {
                            Box(
                                modifier = Modifier.size(30.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "关闭",
                                    tint = tokens.textSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                CategoryPillRow(
                    categories = categories,
                    selected = selectedCategory,
                    onSelect = { selectedCategory = it },
                    contentPadding = PaddingValues(horizontal = 18.dp)
                )

                Spacer(modifier = Modifier.height(12.dp))

                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 356.dp),
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(visibleItems, key = { it.id }) { workflow ->
                        ShortcutGridCard(
                            workflow = workflow,
                            compact = true,
                            onSheetSurface = true,
                            onClick = { onRunWorkflow(workflow) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = tokens.border,
                    modifier = Modifier.padding(horizontal = 18.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${visibleItems.size} 项指令",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textMuted
                    )
                    Surface(
                        onClick = onOpenMainApp,
                        shape = CircleShape,
                        color = Color.Transparent
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "打开主应用",
                                style = MaterialTheme.typography.labelLarge,
                                color = tokens.accent
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = null,
                                tint = tokens.accent,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
