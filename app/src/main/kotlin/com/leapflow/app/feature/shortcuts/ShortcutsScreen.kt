package com.leapflow.app.feature.shortcuts

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.leapflow.app.core.designsystem.components.CategoryPillRow
import com.leapflow.app.core.designsystem.components.LiquidGlassBox
import com.leapflow.app.core.designsystem.components.ModeStatusPill
import com.leapflow.app.core.designsystem.components.ShortcutGridCard
import com.leapflow.app.core.designsystem.theme.LocalLeapTokens
import com.leapflow.app.core.model.AppMode
import com.leapflow.app.core.model.Workflow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShortcutsScreen(
    workflows: List<Workflow>,
    appMode: AppMode,
    onRunWorkflow: (Workflow) -> Unit,
    onEditWorkflow: (Workflow) -> Unit,
    onCreateNew: () -> Unit,
    onOpenTemplates: () -> Unit,
    onOpenDeepScanner: () -> Unit,
    onPreviewQuickSheet: () -> Unit,
    onToggleQuickSheetPin: (String) -> Unit,
    onBindSlot: (Int, String) -> Unit,
    onDeleteWorkflow: (String) -> Unit,
    onSwitchToAutomation: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalLeapTokens.current
    var searchExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("全部") }
    var actionTarget by remember { mutableStateOf<Workflow?>(null) }

    val manualWorkflows = remember(workflows) {
        workflows.filter { !it.isAutomation || it.showInQuickSheet }
    }
    val categories = remember(manualWorkflows) {
        listOf("全部", "侧键固定") + manualWorkflows.map { it.category }.distinct()
    }
    val filtered = remember(manualWorkflows, selectedCategory, searchQuery) {
        manualWorkflows.filter { wf ->
            val catMatch = when (selectedCategory) {
                "全部" -> true
                "侧键固定" -> wf.showInQuickSheet
                else -> wf.category == selectedCategory
            }
            val queryMatch = searchQuery.isBlank() ||
                wf.name.contains(searchQuery, ignoreCase = true) ||
                wf.subtitle.contains(searchQuery, ignoreCase = true)
            catMatch && queryMatch
        }
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 116.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // P1 精简顶栏：左上角专属品牌小标题 + 右侧轻量玻璃微控件
        item(span = { GridItemSpan(2) }) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "LeapFlow",
                            style = MaterialTheme.typography.displaySmall,
                            color = tokens.textPrimary
                        )
                        Text(
                            text = "捷跃 · ${manualWorkflows.count { it.showInQuickSheet }} 项侧键就绪",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ModeStatusPill(mode = appMode, onClick = onSwitchToAutomation)

                        LiquidGlassBox(
                            cornerRadius = 18.dp,
                            elevation = 3.dp,
                            topAlpha = 0.90f,
                            bottomAlpha = 0.72f,
                            onClick = {
                                searchExpanded = !searchExpanded
                                if (!searchExpanded) searchQuery = ""
                            }
                        ) {
                            Box(
                                modifier = Modifier.size(34.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (searchExpanded) Icons.Rounded.Close else Icons.Rounded.Search,
                                    contentDescription = "搜索",
                                    tint = tokens.textPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        LiquidGlassBox(
                            cornerRadius = 18.dp,
                            elevation = 3.dp,
                            topAlpha = 0.94f,
                            bottomAlpha = 0.76f,
                            onClick = onCreateNew
                        ) {
                            Box(
                                modifier = Modifier.size(34.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "新建指令",
                                    tint = tokens.accent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                // 按需展开的液态玻璃搜索框（默认收起，释放顶部核心视觉空间）
                AnimatedVisibility(visible = searchExpanded) {
                    LiquidGlassBox(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 14.dp,
                        elevation = 3.dp,
                        topAlpha = 0.90f,
                        bottomAlpha = 0.75f
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = tokens.textSecondary,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(modifier = Modifier.weight(1f)) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = "搜索指令名称或用途",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = tokens.textMuted
                                    )
                                }
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = tokens.textPrimary),
                                    cursorBrush = SolidColor(tokens.accent),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }

        // 轻量液态玻璃分类筛选条（紧贴顶栏，绝不喧宾夺主）
        item(span = { GridItemSpan(2) }) {
            CategoryPillRow(
                categories = categories,
                selected = selectedCategory,
                onSelect = { selectedCategory = it },
                contentPadding = PaddingValues(0.dp)
            )
        }

        // P0 绝对视觉主角：液态玻璃双列指令网格（位置大幅上提，开屏即达）
        items(filtered, key = { it.id }) { workflow ->
            ShortcutGridCard(
                workflow = workflow,
                onClick = { onRunWorkflow(workflow) },
                onMoreClick = { actionTarget = workflow }
            )
        }

        // P2 次级轻量工具条（收纳于主网格下方，不再压在指令卡片头顶抢戏）
        item(span = { GridItemSpan(2) }) {
            Column(
                modifier = Modifier.padding(top = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "探索与调试",
                    style = MaterialTheme.typography.labelMedium,
                    color = tokens.textMuted,
                    modifier = Modifier.padding(start = 4.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SecondaryGlassTile(
                        icon = Icons.Rounded.Explore,
                        iconTint = tokens.accent,
                        title = "深层入口扫描",
                        subtitle = "0模拟点击直达",
                        onClick = onOpenDeepScanner,
                        modifier = Modifier.weight(1f)
                    )
                    SecondaryGlassTile(
                        icon = Icons.Rounded.Layers,
                        iconTint = tokens.textPrimary,
                        title = "侧键面板预览",
                        subtitle = "测试悬浮弹窗",
                        onClick = onPreviewQuickSheet,
                        modifier = Modifier.weight(1f)
                    )
                }
                SecondaryGlassTile(
                    icon = Icons.Rounded.AutoAwesome,
                    iconTint = tokens.textPrimary,
                    title = "预设场景模板库",
                    subtitle = "百度/高德导航、支付宝乘车码、Webhook 一键导入",
                    onClick = onOpenTemplates,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    val target = actionTarget
    if (target != null) {
        ModalBottomSheet(
            onDismissRequest = { actionTarget = null },
            containerColor = tokens.card,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp)
            ) {
                Text(
                    text = target.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = tokens.textPrimary
                )
                Text(
                    text = "${target.actions.size} 个步骤 · ${target.lastRunSummary}",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary
                )
                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                Spacer(modifier = Modifier.height(4.dp))

                SheetActionRow(
                    icon = Icons.Rounded.Edit,
                    label = "编辑动作流",
                    onClick = {
                        actionTarget = null
                        onEditWorkflow(target)
                    }
                )
                SheetActionRow(
                    icon = Icons.Rounded.PushPin,
                    label = if (target.showInQuickSheet) "从侧键面板取消固定" else "固定到侧键面板",
                    onClick = {
                        onToggleQuickSheetPin(target.id)
                        actionTarget = null
                    }
                )
                SheetActionRow(
                    icon = Icons.Rounded.RocketLaunch,
                    label = "绑定到「捷跃·直达1」",
                    onClick = {
                        onBindSlot(1, target.id)
                        actionTarget = null
                    }
                )
                SheetActionRow(
                    icon = Icons.Rounded.RocketLaunch,
                    label = "绑定到「捷跃·直达2」",
                    onClick = {
                        onBindSlot(2, target.id)
                        actionTarget = null
                    }
                )
                HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                SheetActionRow(
                    icon = Icons.Rounded.Delete,
                    label = "删除指令",
                    tint = tokens.danger,
                    onClick = {
                        onDeleteWorkflow(target.id)
                        actionTarget = null
                    }
                )
                Spacer(modifier = Modifier.height(22.dp))
            }
        }
    }
}

@Composable
private fun SecondaryGlassTile(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalLeapTokens.current
    LiquidGlassBox(
        modifier = modifier,
        cornerRadius = 18.dp,
        elevation = 3.dp,
        topAlpha = 0.72f,
        bottomAlpha = 0.48f,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = tokens.textPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = tokens.textMuted
                )
            }
        }
    }
}

@Composable
private fun SheetActionRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tint: Color = LocalLeapTokens.current.textPrimary
) {
    Surface(
        onClick = onClick,
        color = Color.Transparent,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.width(13.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = tint
            )
        }
    }
}
