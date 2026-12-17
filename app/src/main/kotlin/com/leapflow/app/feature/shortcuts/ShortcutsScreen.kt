package com.leapflow.app.feature.shortcuts

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.leapflow.app.core.designsystem.components.CategoryPillRow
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
    onPreviewQuickSheet: () -> Unit,
    onToggleQuickSheetPin: (String) -> Unit,
    onBindSlot: (Int, String) -> Unit,
    onDeleteWorkflow: (String) -> Unit,
    onSwitchToAutomation: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalLeapTokens.current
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
        modifier = modifier
            .fillMaxSize()
            .background(tokens.canvas),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 114.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Apple 大标题导航栏
        item(span = { GridItemSpan(2) }) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "快捷指令",
                        style = MaterialTheme.typography.displaySmall,
                        color = tokens.textPrimary
                    )
                    Text(
                        text = "LeapFlow · ${manualWorkflows.count { it.showInQuickSheet }} 项已固定到侧键面板",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ModeStatusPill(mode = appMode, onClick = onSwitchToAutomation)
                    Surface(
                        onClick = onCreateNew,
                        shape = CircleShape,
                        color = tokens.card,
                        border = BorderStroke(0.5.dp, tokens.border),
                        shadowElevation = 0.5.dp
                    ) {
                        Box(
                            modifier = Modifier.size(36.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "新建指令",
                                tint = tokens.accent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }

        // Apple 原生风格无边框搜索栏
        item(span = { GridItemSpan(2) }) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(tokens.controlFill)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = tokens.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = "搜索指令",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.textSecondary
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

        // 极简纯白双快捷操作条
        item(span = { GridItemSpan(2) }) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AppleQuickPill(
                    icon = Icons.Rounded.Layers,
                    iconTint = tokens.accent,
                    title = "侧键面板预览",
                    onClick = onPreviewQuickSheet,
                    modifier = Modifier.weight(1f)
                )
                AppleQuickPill(
                    icon = Icons.Rounded.AutoAwesome,
                    iconTint = tokens.textPrimary,
                    title = "预设模板库",
                    onClick = onOpenTemplates,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 分类筛选胶囊
        item(span = { GridItemSpan(2) }) {
            CategoryPillRow(
                categories = categories,
                selected = selectedCategory,
                onSelect = { selectedCategory = it },
                contentPadding = PaddingValues(0.dp)
            )
        }

        // 纯白极简双列网格
        items(filtered, key = { it.id }) { workflow ->
            ShortcutGridCard(
                workflow = workflow,
                onClick = { onRunWorkflow(workflow) },
                onMoreClick = { actionTarget = workflow }
            )
        }
    }

    val target = actionTarget
    if (target != null) {
        ModalBottomSheet(
            onDismissRequest = { actionTarget = null },
            containerColor = tokens.card,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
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
private fun AppleQuickPill(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalLeapTokens.current
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = tokens.card,
        border = BorderStroke(0.5.dp, tokens.border),
        shadowElevation = 0.5.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(17.dp)
            )
            Spacer(modifier = Modifier.width(7.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = tokens.textPrimary
            )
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
