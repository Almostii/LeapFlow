package com.leapflow.app.feature.shortcuts

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.provider.MediaStore
import androidx.compose.animation.AnimatedVisibility
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.leapflow.app.QuickLaunchActivity
import com.leapflow.app.R
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Subway
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Wifi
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.leapflow.app.core.designsystem.components.AppIconCache
import com.leapflow.app.core.designsystem.components.AppIconImage
import com.leapflow.app.core.designsystem.components.LiquidGlassBox
import com.leapflow.app.core.designsystem.components.ShortcutGridCard
import com.leapflow.app.core.designsystem.theme.LocalLeapTokens
import com.leapflow.app.core.model.ActionStep
import com.leapflow.app.core.model.Workflow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

private data class QuickAppAction(
    val id: String,
    val label: String,
    val fullTitle: String,
    val icon: ImageVector,
    val buildStep: () -> ActionStep
)

private data class QuickAppGroup(
    val id: String,
    val appLabel: String,
    val packageName: String?, // null 表示「系统工具」
    val actions: List<QuickAppAction>
)

/**
 * LeapFlow 2.0 首页「所有快捷指令」（Apple Shortcuts 风格 · 纯白 #F9F9F9 液态玻璃）：
 * - 上半区：我的快捷指令（2 列极简液态玻璃网格）
 * - 下半区：来自本机已装 App 的开箱即用快捷指令分组卡（点圆图标即运行，长按一键保存/定制）
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ShortcutsScreen(
    workflows: List<Workflow>,
    onRunWorkflow: (Workflow) -> Unit,
    onEditWorkflow: (Workflow) -> Unit,
    onCreateNew: () -> Unit,
    onRunQuickAction: (title: String, step: ActionStep) -> Unit,
    onCreateFromQuickAction: (title: String, step: ActionStep) -> Unit,
    onToggleQuickSheetPin: (String) -> Unit,
    onSetSideKeyDirect: (String) -> Unit,
    onPinToDesktop: (Workflow) -> Unit,
    onDeleteWorkflow: (String) -> Unit,
    onReorderWorkflows: (fromId: String, toId: String) -> Unit = { _, _ -> },
    onReorderFinished: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tokens = LocalLeapTokens.current
    val haptic = LocalHapticFeedback.current
    val gridState = rememberLazyGridState()

    var searchExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var actionTarget by remember { mutableStateOf<Workflow?>(null) }
    var selectedGroup by remember { mutableStateOf<QuickAppGroup?>(null) }
    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    var pendingGridOffset by remember { mutableStateOf<IntOffset?>(null) }

    val manualWorkflows = remember(workflows) {
        workflows.filter { !it.isAutomation || it.showInQuickSheet }
    }
    val manualWorkflowIds = remember(manualWorkflows) {
        manualWorkflows.map { it.id }.toSet()
    }
    val latestManualIds by rememberUpdatedState(manualWorkflowIds)
    val latestOnReorder by rememberUpdatedState(onReorderWorkflows)
    val latestOnReorderFinished by rememberUpdatedState(onReorderFinished)

    val filteredWorkflows = remember(manualWorkflows, searchQuery) {
        if (searchQuery.isBlank()) {
            manualWorkflows
        } else {
            manualWorkflows.filter { wf ->
                wf.name.contains(searchQuery, ignoreCase = true) ||
                    wf.subtitle.contains(searchQuery, ignoreCase = true)
            }
        }
    }

    // 异步检测手机里实际安装的常用 App（跨机型动态适配相机/时钟/日历/计算器/录音机），只展示可用分组卡
    val installedAppGroups by produceState<List<QuickAppGroup>>(initialValue = emptyList()) {
        value = withContext(Dispatchers.IO) {
            buildInstantAppGroups(context)
        }
    }

    val filteredGroups = remember(installedAppGroups, searchQuery) {
        if (searchQuery.isBlank()) {
            installedAppGroups
        } else {
            installedAppGroups.mapNotNull { group ->
                val appHit = group.appLabel.contains(searchQuery, ignoreCase = true)
                val matchingActions = if (appHit) {
                    group.actions
                } else {
                    group.actions.filter {
                        it.label.contains(searchQuery, ignoreCase = true) ||
                            it.fullTitle.contains(searchQuery, ignoreCase = true)
                    }
                }
                if (matchingActions.isEmpty()) null else group.copy(actions = matchingActions)
            }
        }
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        state = gridState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 132.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 极简顶栏：仅保留 LeapFlow 品牌标题 + 搜索 + 蓝色新建 "+"
        item(span = { GridItemSpan(2) }) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "LeapFlow",
                        style = MaterialTheme.typography.displaySmall,
                        color = tokens.textPrimary
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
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
                                modifier = Modifier.size(36.dp),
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
                            elevation = 4.dp,
                            topAlpha = 0.96f,
                            bottomAlpha = 0.80f,
                            onClick = onCreateNew
                        ) {
                            Box(
                                modifier = Modifier.size(36.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "新建快捷指令",
                                    tint = tokens.accent,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = searchExpanded) {
                    LiquidGlassBox(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 14.dp,
                        elevation = 3.dp,
                        topAlpha = 0.92f,
                        bottomAlpha = 0.76f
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
                                        text = "搜索指令或本机 App 快捷方式",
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

        // Section 1: 我的快捷指令
        if (filteredWorkflows.isNotEmpty()) {
            item(span = { GridItemSpan(2) }) {
                Text(
                    text = "我的快捷指令",
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.textSecondary,
                    modifier = Modifier.padding(top = 2.dp, start = 2.dp)
                )
            }

            items(filteredWorkflows, key = { it.id }) { workflow ->
                val isDragging = draggingId == workflow.id
                Box(
                    modifier = Modifier
                        .then(if (!isDragging) Modifier.animateItem() else Modifier)
                        .zIndex(if (isDragging) 12f else 0f)
                        .graphicsLayer {
                            if (isDragging) {
                                translationX = dragOffset.x
                                translationY = dragOffset.y
                                scaleX = 1.04f
                                scaleY = 1.04f
                            }
                        }
                        .pointerInput(workflow.id, searchQuery) {
                            if (searchQuery.isNotBlank()) return@pointerInput
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    draggingId = workflow.id
                                    dragOffset = Offset.Zero
                                    pendingGridOffset = null
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    dragOffset += dragAmount
                                    val activeId = draggingId ?: return@detectDragGesturesAfterLongPress
                                    val visibleItems = gridState.layoutInfo.visibleItemsInfo
                                    val activeItem = visibleItems.firstOrNull { it.key == activeId }
                                        ?: return@detectDragGesturesAfterLongPress
                                    val waitingOffset = pendingGridOffset
                                    if (waitingOffset != null) {
                                        if (activeItem.offset == waitingOffset) {
                                            pendingGridOffset = null
                                        } else {
                                            return@detectDragGesturesAfterLongPress
                                        }
                                    }
                                    val centerX = activeItem.offset.x + activeItem.size.width / 2f + dragOffset.x
                                    val centerY = activeItem.offset.y + activeItem.size.height / 2f + dragOffset.y
                                    val targetItem = visibleItems.firstOrNull { info ->
                                        val targetKey = info.key as? String ?: return@firstOrNull false
                                        targetKey != activeId &&
                                            targetKey in latestManualIds &&
                                            centerX >= info.offset.x &&
                                            centerX <= info.offset.x + info.size.width &&
                                            centerY >= info.offset.y &&
                                            centerY <= info.offset.y + info.size.height
                                    }
                                    if (targetItem != null) {
                                        val targetId = targetItem.key as String
                                        val dx = (activeItem.offset.x - targetItem.offset.x).toFloat()
                                        val dy = (activeItem.offset.y - targetItem.offset.y).toFloat()
                                        pendingGridOffset = targetItem.offset
                                        latestOnReorder(activeId, targetId)
                                        dragOffset = Offset(dragOffset.x + dx, dragOffset.y + dy)
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                },
                                onDragEnd = {
                                    draggingId = null
                                    dragOffset = Offset.Zero
                                    pendingGridOffset = null
                                    latestOnReorderFinished()
                                },
                                onDragCancel = {
                                    draggingId = null
                                    dragOffset = Offset.Zero
                                    pendingGridOffset = null
                                    latestOnReorderFinished()
                                }
                            )
                        }
                ) {
                    ShortcutGridCard(
                        workflow = workflow,
                        onClick = { onRunWorkflow(workflow) },
                        onMoreClick = { actionTarget = workflow }
                    )
                }
            }
        }

        // Section 2: 常用快捷方式（无多余说明小字）
        if (filteredGroups.isNotEmpty()) {
            item(span = { GridItemSpan(2) }) {
                Text(
                    text = "常用快捷方式",
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.textSecondary,
                    modifier = Modifier.padding(top = 10.dp, start = 2.dp)
                )
            }

            filteredGroups.forEach { group ->
                item(
                    key = "app_group_${group.id}",
                    span = { GridItemSpan(2) }
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        // 组标题：[真实 App 图标] App 名称 >（点击可查看该组全部快捷方式或新建）
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .combinedClickable(
                                    onClick = { selectedGroup = group }
                                )
                                .padding(horizontal = 2.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (group.packageName != null) {
                                AppIconImage(
                                    packageName = group.packageName,
                                    fallbackLabel = group.appLabel,
                                    size = 24.dp,
                                    cornerRadius = 6.dp
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xFF636366)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Settings,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = group.appLabel,
                                style = MaterialTheme.typography.titleMedium,
                                color = tokens.textPrimary
                            )
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = tokens.textMuted,
                                modifier = Modifier.size(17.dp)
                            )
                        }

                        // 纯白 #F9F9F9 液态玻璃横卡（更紧凑矮身 + 轻拟物陶瓷动作键，层级分明不与白底融合）
                        LiquidGlassBox(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 20.dp,
                            elevation = 5.dp,
                            topAlpha = 0.90f,
                            bottomAlpha = 0.70f
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                group.actions.take(4).forEach { act ->
                                    val tileShape = RoundedCornerShape(14.dp)
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(14.dp))
                                            .combinedClickable(
                                                onClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    onRunQuickAction(act.fullTitle, act.buildStep())
                                                },
                                                onLongClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    onCreateFromQuickAction(act.fullTitle, act.buildStep())
                                                }
                                            )
                                            .padding(vertical = 2.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        // 拟物态轻陶瓷背框（参考方案 A 图标：微冷瓷底 + 上亮下微影高光边）
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .shadow(
                                                    elevation = 3.dp,
                                                    shape = tileShape,
                                                    ambientColor = Color(0x1E0F172A),
                                                    spotColor = Color(0x180F172A)
                                                )
                                                .clip(tileShape)
                                                .background(
                                                    Brush.verticalGradient(
                                                        listOf(
                                                            Color(0xFFF5F7FC),
                                                            Color(0xFFE6ECF6)
                                                        )
                                                    )
                                                )
                                                .border(
                                                    width = 1.dp,
                                                    brush = Brush.verticalGradient(
                                                        listOf(
                                                            Color(0xFFFFFFFF),
                                                            Color(0xFFCCD7E6)
                                                        )
                                                    ),
                                                    shape = tileShape
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = act.icon,
                                                contentDescription = act.label,
                                                tint = tokens.accent,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(5.dp))
                                        Text(
                                            text = act.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = tokens.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                                // 少于 4 项时补齐占位，保持苹果卡片左对齐节奏
                                repeat((4 - group.actions.size).coerceAtLeast(0)) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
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
                    label = "设为侧键直达指令",
                    onClick = {
                        onSetSideKeyDirect(target.id)
                        actionTarget = null
                    }
                )
                SheetActionRow(
                    icon = Icons.AutoMirrored.Rounded.OpenInNew,
                    label = "添加到桌面快捷方式",
                    onClick = {
                        onPinToDesktop(target)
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

    val activeGroup = selectedGroup
    if (activeGroup != null) {
        ModalBottomSheet(
            onDismissRequest = { selectedGroup = null },
            containerColor = tokens.card,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (activeGroup.packageName != null) {
                        AppIconImage(
                            packageName = activeGroup.packageName,
                            fallbackLabel = activeGroup.appLabel,
                            size = 32.dp,
                            cornerRadius = 8.dp
                        )
                    }
                    Column {
                        Text(
                            text = "${activeGroup.appLabel} · 快捷操作",
                            style = MaterialTheme.typography.titleLarge,
                            color = tokens.textPrimary
                        )
                        Text(
                            text = "轻触直接运行，点右侧「+」可存为自定义快捷指令",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                activeGroup.actions.forEach { act ->
                    Surface(
                        onClick = {
                            selectedGroup = null
                            onRunQuickAction(act.fullTitle, act.buildStep())
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = tokens.surfaceMuted,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = act.icon,
                                contentDescription = act.label,
                                tint = tokens.accent,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = act.fullTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = tokens.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                onClick = {
                                    selectedGroup = null
                                    onCreateFromQuickAction(act.fullTitle, act.buildStep())
                                },
                                shape = CircleShape,
                                color = tokens.accentSoft
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "存为快捷指令",
                                    tint = tokens.accent,
                                    modifier = Modifier
                                        .padding(6.dp)
                                        .size(16.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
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

private fun quickStepId(): String = "q_${UUID.randomUUID().toString().take(8)}"

private fun resolveInstalledPackage(
    context: Context,
    preferredPackages: List<String>,
    fallbackIntent: Intent? = null
): String? {
    for (pkg in preferredPackages) {
        if (AppIconCache.isPackageInstalled(context, pkg)) return pkg
    }
    if (fallbackIntent != null) {
        val resolvedPkg = runCatching {
            context.packageManager.resolveActivity(fallbackIntent, 0)?.activityInfo?.packageName
        }.getOrNull()
        if (!resolvedPkg.isNullOrBlank() && resolvedPkg != "android") {
            return resolvedPkg
        }
    }
    return null
}

private fun canResolveIntent(context: Context, intent: Intent): Boolean =
    runCatching { context.packageManager.resolveActivity(intent, 0) != null }.getOrDefault(false)

private fun buildInstantAppGroups(context: Context): List<QuickAppGroup> {
    val groups = mutableListOf<QuickAppGroup>()

    if (AppIconCache.isPackageInstalled(context, "com.miui.notes")) {
        groups += QuickAppGroup(
            id = "miui_notes",
            appLabel = "笔记",
            packageName = "com.miui.notes",
            actions = listOf(
                QuickAppAction("note_todo", "新建待办", "小米笔记 · 新建待办", Icons.Rounded.CheckCircleOutline) {
                    ActionStep.OpenUri(
                        quickStepId(),
                        "小米笔记 · 新建待办",
                        "intent:#Intent;action=com.miui.todo.shortcut.action.INSERT_OR_EDIT;component=com.miui.notes/.notesui.feature.note.presentation.list.AINoteListActivity;end"
                    )
                },
                QuickAppAction("note_new", "新建笔记", "新建文字笔记", Icons.Rounded.EditNote) {
                    ActionStep.OpenActivity(quickStepId(), "新建笔记", "com.miui.notes", "com.miui.notes.ui.activity.CreateTextNoteBridgeActivity")
                },
                QuickAppAction("note_doodle", "新建涂鸦", "新建涂鸦笔记", Icons.Rounded.Brush) {
                    ActionStep.OpenActivity(quickStepId(), "新建涂鸦", "com.miui.notes", "com.miui.notes.ui.activity.CreateDoodleNoteBridgeActivity")
                },
                QuickAppAction("note_open", "打开笔记", "打开笔记", Icons.AutoMirrored.Rounded.OpenInNew) {
                    ActionStep.OpenApp(quickStepId(), "笔记", "com.miui.notes")
                }
            )
        )
    }

    val cameraPkg = resolveInstalledPackage(
        context,
        listOf("com.android.camera", "com.google.android.GoogleCamera", "com.sec.android.app.camera", "com.oplus.camera", "com.huawei.camera"),
        Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
    )
    if (cameraPkg != null || canResolveIntent(context, Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))) {
        val camActions = buildList {
            add(QuickAppAction("cam_photo", "直接拍照", "相机 · 拍照", Icons.Rounded.CameraAlt) {
                ActionStep.OpenUri(quickStepId(), "直接拍照", MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
            })
            add(QuickAppAction("cam_video", "直接录像", "相机 · 录像", Icons.Rounded.Videocam) {
                ActionStep.OpenUri(quickStepId(), "直接录像", MediaStore.INTENT_ACTION_VIDEO_CAMERA)
            })
            if (cameraPkg != null) {
                add(QuickAppAction("cam_open", "打开相机", "打开相机", Icons.AutoMirrored.Rounded.OpenInNew) {
                    ActionStep.OpenApp(quickStepId(), "相机", cameraPkg)
                })
            }
        }
        groups += QuickAppGroup(id = "camera", appLabel = "相机", packageName = cameraPkg, actions = camActions)
    }

    val clockPkg = resolveInstalledPackage(
        context,
        listOf("com.android.deskclock", "com.google.android.deskclock", "com.sec.android.app.clockpackage", "com.coloros.alarmclock"),
        Intent(AlarmClock.ACTION_SHOW_ALARMS)
    )
    if (clockPkg != null || canResolveIntent(context, Intent(AlarmClock.ACTION_SET_ALARM))) {
        groups += QuickAppGroup(
            id = "clock",
            appLabel = "时钟",
            packageName = clockPkg,
            actions = listOf(
                QuickAppAction("clk_timer5", "5分倒计时", "开启 5 分钟倒计时", Icons.Rounded.HourglassTop) {
                    ActionStep.SetAlarmTimer(quickStepId(), "TIMER", 300, 0, "倒计时")
                },
                QuickAppAction("clk_alarm", "设闹钟", "设定闹钟", Icons.Rounded.Alarm) {
                    ActionStep.SetAlarmTimer(quickStepId(), "ALARM", 7, 30, "闹钟")
                },
                QuickAppAction("clk_show_alarms", "闹钟列表", "查看闹钟", Icons.Rounded.Alarm) {
                    ActionStep.OpenUri(quickStepId(), "查看闹钟", AlarmClock.ACTION_SHOW_ALARMS)
                },
                QuickAppAction("clk_show_timers", "计时器", "查看计时器", Icons.Rounded.HourglassTop) {
                    ActionStep.OpenUri(quickStepId(), "查看计时器", AlarmClock.ACTION_SHOW_TIMERS)
                }
            )
        )
    }

    if (AppIconCache.isPackageInstalled(context, "com.eg.android.AlipayGphone")) {
        groups += QuickAppGroup(
            id = "alipay",
            appLabel = "支付宝",
            packageName = "com.eg.android.AlipayGphone",
            actions = listOf(
                QuickAppAction("ali_scan", "扫一扫", "支付宝 · 扫一扫", Icons.Rounded.QrCodeScanner) {
                    ActionStep.OpenUri(quickStepId(), "支付宝扫一扫", "alipays://platformapi/startapp?appId=10000007")
                },
                QuickAppAction("ali_pay", "付款码", "支付宝 · 付款码", Icons.Rounded.Payments) {
                    ActionStep.OpenUri(quickStepId(), "支付宝付款码", "alipays://platformapi/startapp?appId=20000056&source=shortcut")
                },
                QuickAppAction("ali_bus", "乘车码", "支付宝 · 乘车码", Icons.Rounded.Subway) {
                    ActionStep.OpenUri(quickStepId(), "支付宝乘车码", "alipays://platformapi/startapp?appId=20002047&chInfo=xiaomi_wallet_kjzm&scene=busMetro")
                },
                QuickAppAction("ali_bill", "查账单", "支付宝 · 账单", Icons.AutoMirrored.Rounded.ReceiptLong) {
                    ActionStep.OpenUri(quickStepId(), "支付宝账单", "alipays://platformapi/startapp?appId=20000003")
                }
            )
        )
    }

    if (AppIconCache.isPackageInstalled(context, "com.tencent.mm")) {
        groups += QuickAppGroup(
            id = "wechat",
            appLabel = "微信",
            packageName = "com.tencent.mm",
            actions = listOf(
                QuickAppAction("wx_scan", "扫一扫", "微信 · 扫一扫", Icons.Rounded.QrCodeScanner) {
                    ActionStep.OpenUri(quickStepId(), "微信扫一扫", "weixin://dl/scan")
                },
                QuickAppAction("wx_open", "打开微信", "打开微信", Icons.AutoMirrored.Rounded.OpenInNew) {
                    ActionStep.OpenApp(quickStepId(), "微信", "com.tencent.mm")
                }
            )
        )
    }

    if (AppIconCache.isPackageInstalled(context, "com.baidu.BaiduMap")) {
        groups += QuickAppGroup(
            id = "baidumap",
            appLabel = "百度地图",
            packageName = "com.baidu.BaiduMap",
            actions = listOf(
                QuickAppAction("bd_dir", "驾车路线", "百度地图 · 驾车路线", Icons.Rounded.DirectionsCar) {
                    ActionStep.OpenUri(
                        quickStepId(),
                        "百度地图驾车导航",
                        "baidumap://map/direction?origin=我的位置&destination=故宫&mode=driving&coord_type=bd09ll&src=andr.leapflow.app"
                    )
                },
                QuickAppAction("bd_navi", "直接导航", "百度地图 · 直接导航", Icons.Rounded.Navigation) {
                    ActionStep.OpenUri(
                        quickStepId(),
                        "百度地图直接导航",
                        "baidumap://map/navi?query=故宫&coord_type=bd09ll&src=andr.leapflow.app"
                    )
                }
            )
        )
    }

    if (AppIconCache.isPackageInstalled(context, "com.autonavi.minimap")) {
        groups += QuickAppGroup(
            id = "amap",
            appLabel = "高德地图",
            packageName = "com.autonavi.minimap",
            actions = listOf(
                QuickAppAction("amap_navi", "关键词导航", "高德地图 · 导航", Icons.Rounded.Navigation) {
                    ActionStep.OpenUri(
                        quickStepId(),
                        "高德地图导航",
                        "androidamap://keywordNavi?sourceApplication=LeapFlow&keyword=故宫&style=2"
                    )
                },
                QuickAppAction("amap_open", "打开高德", "打开高德地图", Icons.AutoMirrored.Rounded.OpenInNew) {
                    ActionStep.OpenApp(quickStepId(), "高德地图", "com.autonavi.minimap")
                }
            )
        )
    }

    resolveInstalledPackage(
        context,
        listOf("com.android.calendar", "com.xiaomi.calendar", "com.google.android.calendar", "com.samsung.android.calendar"),
        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR)
    )?.let { calPkg ->
        groups += QuickAppGroup(
            id = "calendar",
            appLabel = "日历",
            packageName = calPkg,
            actions = listOf(
                QuickAppAction("cal_insert", "新建日程", "日历 · 新建日程", Icons.Rounded.EventAvailable) {
                    ActionStep.OpenUri(
                        quickStepId(),
                        "日历 · 新建日程",
                        "intent:#Intent;action=android.intent.action.INSERT;type=vnd.android.cursor.dir/event;end"
                    )
                },
                QuickAppAction("cal_open", "查看日历", "打开日历", Icons.Rounded.CalendarMonth) {
                    ActionStep.OpenApp(quickStepId(), "日历", calPkg)
                }
            )
        )
    }

    resolveInstalledPackage(
        context,
        listOf("com.android.soundrecorder", "com.google.android.apps.recorder", "com.sec.android.app.voicenote", "com.coloros.soundrecorder")
    )?.let { recPkg ->
        groups += QuickAppGroup(
            id = "recorder",
            appLabel = "录音机",
            packageName = recPkg,
            actions = listOf(
                QuickAppAction("rec_open", "打开录音", "打开录音机", Icons.Rounded.Mic) {
                    ActionStep.OpenApp(quickStepId(), "录音机", recPkg)
                }
            )
        )
    }

    resolveInstalledPackage(
        context,
        listOf("com.miui.calculator", "com.google.android.calculator", "com.android.calculator2", "com.sec.android.app.popupcalculator", "com.coloros.calculator"),
        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALCULATOR)
    )?.let { calcPkg ->
        groups += QuickAppGroup(
            id = "calculator",
            appLabel = "计算器",
            packageName = calcPkg,
            actions = listOf(
                QuickAppAction("calc_open", "计算器", "打开计算器", Icons.Rounded.Calculate) {
                    ActionStep.OpenApp(quickStepId(), "计算器", calcPkg)
                }
            )
        )
    }

    if (AppIconCache.isPackageInstalled(context, "com.xiaomi.scanner")) {
        groups += QuickAppGroup(
            id = "mi_scanner",
            appLabel = "小米扫一扫",
            packageName = "com.xiaomi.scanner",
            actions = listOf(
                QuickAppAction("mi_scan", "扫一扫", "小米扫一扫", Icons.Rounded.QrCodeScanner) {
                    ActionStep.OpenActivity(quickStepId(), "小米扫一扫", "com.xiaomi.scanner", "com.xiaomi.scanner.app.ScanActivity")
                }
            )
        )
    }

    groups += QuickAppGroup(
        id = "sys_tools",
        appLabel = "系统工具",
        packageName = null,
        actions = listOf(
            QuickAppAction("sys_torch", "手电筒", "切换手电筒开关", Icons.Rounded.FlashlightOn) {
                ActionStep.ToggleFlashlight(quickStepId())
            },
            QuickAppAction("sys_mute", "一键静音", "手机静音", Icons.Rounded.NotificationsOff) {
                ActionStep.SetRingerMode(quickStepId(), "SILENT")
            },
            QuickAppAction("sys_net", "网络面板", "弹出快捷网络面板", Icons.Rounded.Wifi) {
                ActionStep.OpenUri(quickStepId(), "快捷网络面板", "android.settings.panel.action.INTERNET_CONNECTIVITY")
            },
            QuickAppAction("sys_vol", "音量面板", "弹出快捷音量面板", Icons.AutoMirrored.Rounded.VolumeUp) {
                ActionStep.OpenUri(quickStepId(), "快捷音量面板", "android.settings.panel.action.VOLUME")
            }
        )
    )

    return groups
}

internal fun pinWorkflowToDesktop(context: Context, workflow: Workflow) {
    if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
        com.leapflow.app.core.data.LeapFlowStore.showBanner("当前桌面启动器不支持创建快捷方式")
        return
    }
    val launchIntent = Intent(context, QuickLaunchActivity::class.java).apply {
        action = Intent.ACTION_VIEW
        putExtra(QuickLaunchActivity.EXTRA_WORKFLOW_ID, workflow.id)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }
    val shortcutInfo = ShortcutInfoCompat.Builder(context, "pin_${workflow.id}")
        .setShortLabel(workflow.name.take(12).ifBlank { "快捷指令" })
        .setLongLabel(workflow.name.ifBlank { "LeapFlow 快捷指令" })
        .setIcon(IconCompat.createWithResource(context, R.mipmap.ic_launcher))
        .setIntent(launchIntent)
        .build()

    val requested = runCatching {
        ShortcutManagerCompat.requestPinShortcut(context, shortcutInfo, null)
    }.getOrDefault(false)

    com.leapflow.app.core.data.LeapFlowStore.showBanner(
        if (requested) {
            "已请求添加「${workflow.name}」到桌面（澎湃系统需允许桌面快捷方式权限）"
        } else {
            "未能发起桌面快捷方式创建请求，请检查桌面快捷方式权限"
        }
    )
}
