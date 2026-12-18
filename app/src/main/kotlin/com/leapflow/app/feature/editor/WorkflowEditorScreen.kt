package com.leapflow.app.feature.editor

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.leapflow.app.core.data.LeapFlowStore
import com.leapflow.app.core.designsystem.components.CategoryPillRow
import com.leapflow.app.core.designsystem.components.LiquidGlassBox
import com.leapflow.app.core.designsystem.theme.CardPalette
import com.leapflow.app.core.designsystem.theme.LocalLeapTokens
import com.leapflow.app.core.engine.LocalLogicEngine
import com.leapflow.app.core.engine.OfficialShortcutHelper
import com.leapflow.app.core.model.ActionStep
import com.leapflow.app.core.model.ConstraintConfig
import com.leapflow.app.core.model.TriggerConfig
import com.leapflow.app.core.model.Workflow
import com.leapflow.app.core.model.WorkflowIcon
import java.util.UUID
import kotlin.math.roundToInt

/**
 * LeapFlow 2.0 编辑器画布（1:1 对标 Apple Shortcuts 体验 · 纯白 #F9F9F9 液态玻璃）：
 * - 极简顶栏：返回 + `[图标] 名称 ⌄` + `完成`（不再把一堆名称/分类/触发器大表单压在最上面）
 * - 画布主体：自然语言内联蓝色胶囊步骤卡 + 垂直数据连接线 `|` + 条件/循环可视化缩进
 * - 底部浮条：`🔍 搜索操作` + `▶ 试运行`
 * - 空白新建时自动展开两级操作添加器，先选 App 或分类即可上手
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkflowEditorScreen(
    initialWorkflow: Workflow,
    onBack: () -> Unit,
    onSave: (Workflow) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalLeapTokens.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val listState = rememberLazyListState()

    var draggingStepId by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var pendingLayoutOffset by remember { mutableStateOf<Int?>(null) }

    var name by remember(initialWorkflow.id) { mutableStateOf(initialWorkflow.name) }
    var subtitle by remember(initialWorkflow.id) { mutableStateOf(initialWorkflow.subtitle) }
    var category by remember(initialWorkflow.id) { mutableStateOf(initialWorkflow.category) }
    var iconKey by remember(initialWorkflow.id) { mutableStateOf(initialWorkflow.iconKey) }
    var colorKey by remember(initialWorkflow.id) { mutableStateOf(initialWorkflow.colorKey) }
    var showInQuickSheet by remember(initialWorkflow.id) { mutableStateOf(initialWorkflow.showInQuickSheet) }
    var triggers by remember(initialWorkflow.id) { mutableStateOf(initialWorkflow.triggers) }
    var constraints by remember(initialWorkflow.id) { mutableStateOf(initialWorkflow.constraints) }
    var actions by remember(initialWorkflow.id) { mutableStateOf(initialWorkflow.actions) }

    // 空白新建指令默认直接拉起 Apple 两级操作添加器
    var showActionPicker by remember(initialWorkflow.id) { mutableStateOf(initialWorkflow.actions.isEmpty()) }
    var showDeepScanner by remember { mutableStateOf(false) }
    var showMetaSheet by remember { mutableStateOf(false) }
    var editingTriggerIndex by remember { mutableStateOf<Int?>(null) }
    var editingConstraintIndex by remember { mutableStateOf<Int?>(null) }
    var editingStep by remember { mutableStateOf<ActionStep?>(null) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    var runningStepIndex by remember { mutableIntStateOf(-1) }

    val isUntouchedBlankDraft = initialWorkflow.actions.isEmpty() &&
        actions.isEmpty() &&
        name == initialWorkflow.name &&
        triggers == initialWorkflow.triggers &&
        constraints == initialWorkflow.constraints

    val hasUnsavedChanges = !isUntouchedBlankDraft && (
        name != initialWorkflow.name ||
            subtitle != initialWorkflow.subtitle ||
            category != initialWorkflow.category ||
            iconKey != initialWorkflow.iconKey ||
            colorKey != initialWorkflow.colorKey ||
            showInQuickSheet != initialWorkflow.showInQuickSheet ||
            triggers != initialWorkflow.triggers ||
            constraints != initialWorkflow.constraints ||
            actions != initialWorkflow.actions
        )

    fun requestExitEditor() {
        if (hasUnsavedChanges) {
            showDiscardConfirm = true
        } else {
            onBack()
        }
    }

    BackHandler {
        when {
            showDiscardConfirm -> showDiscardConfirm = false
            editingTriggerIndex != null -> editingTriggerIndex = null
            editingConstraintIndex != null -> editingConstraintIndex = null
            editingStep != null -> editingStep = null
            showDeepScanner -> showDeepScanner = false
            showActionPicker -> showActionPicker = false
            showMetaSheet -> showMetaSheet = false
            else -> requestExitEditor()
        }
    }

    val shortcutResultLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            val targetIntent = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    @Suppress("DEPRECATION")
                    data.getParcelableExtra(Intent.EXTRA_SHORTCUT_INTENT, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    val legacyIntent = data.getParcelableExtra<Intent>(Intent.EXTRA_SHORTCUT_INTENT)
                    legacyIntent
                }
            }.getOrNull()
            @Suppress("DEPRECATION")
            val label = data.getStringExtra(Intent.EXTRA_SHORTCUT_NAME)
                ?.takeIf { it.isNotBlank() } ?: "官方快捷方式"
            if (targetIntent != null) {
                if (actions.isEmpty() && isDefaultWorkflowName(name)) {
                    name = label
                }
                actions = actions + ActionStep.AppShortcut(
                    id = "step_${UUID.randomUUID().toString().take(8)}",
                    label = label,
                    intentUri = targetIntent.toUri(Intent.URI_INTENT_SCHEME)
                )
                Toast.makeText(context, "已添加「$label」", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "未获取到该应用返回的快捷方式", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val palette = CardPalette.fromKey(colorKey)
    val icon = WorkflowIcon.fromKey(iconKey)

    fun buildCurrent(): Workflow {
        val autoSubtitle = subtitle.ifBlank {
            when {
                actions.isEmpty() -> "空白快捷指令"
                actions.size == 1 -> actions.first().title()
                else -> "${actions.size} 个步骤"
            }
        }
        return initialWorkflow.copy(
            name = name.ifBlank { "未命名指令" },
            subtitle = autoSubtitle,
            category = category,
            iconKey = iconKey,
            colorKey = colorKey,
            showInQuickSheet = showInQuickSheet,
            triggers = triggers,
            constraints = constraints,
            actions = actions
        )
    }

    val indentLevels = remember(actions) { LocalLogicEngine.computeIndentLevels(actions) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 1. 极简苹果顶栏：返回 + `[图标] 名称 ⌄` + `完成`
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = { requestExitEditor() }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "返回",
                        tint = tokens.textPrimary
                    )
                }

                // 居中可点击液态玻璃标题胶囊：点开后修改名称/图标/侧键/触发器
                LiquidGlassBox(
                    cornerRadius = 22.dp,
                    elevation = 4.dp,
                    topAlpha = 0.94f,
                    bottomAlpha = 0.74f,
                    onClick = { showMetaSheet = true },
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(tokens.accentSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon.vector,
                                contentDescription = null,
                                tint = palette.tint,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Text(
                            text = name.ifBlank { "未命名指令" },
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "指令设置",
                            tint = tokens.textMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Surface(
                    onClick = { onSave(buildCurrent()) },
                    shape = CircleShape,
                    color = Color.Transparent
                ) {
                    Text(
                        text = "完成",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = tokens.accent,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            // 如果挂载了自动触发器，在顶部用 1 条极轻胶囊提示（点击可进设置修改）
            if (triggers.isNotEmpty()) {
                Surface(
                    onClick = { showMetaSheet = true },
                    shape = RoundedCornerShape(14.dp),
                    color = tokens.accentSoft,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "自动触发：${triggers.joinToString(" · ") { it.summary() }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }

            // 2. 主画布：紧凑自然语言胶囊卡片流 + 居中带箭头短线 + 长按上下拖拽调序
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 108.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                if (actions.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 56.dp, horizontal = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "从选择一个 App 或操作开始",
                                style = MaterialTheme.typography.titleLarge,
                                color = tokens.textPrimary,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "先选想控制的 App（如支付宝、微信、地图）或手机动作，再一步步往下接，就像搭积木一样简单。",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Surface(
                                onClick = { showActionPicker = true },
                                shape = CircleShape,
                                color = tokens.accent
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "添加第一个操作",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                } else {
                    itemsIndexed(actions, key = { _, step -> step.id }) { index, step ->
                        val indent = indentLevels.getOrElse(index) { 0 }
                        val isDragging = draggingStepId == step.id
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (!isDragging) Modifier.animateItem() else Modifier)
                                .zIndex(if (isDragging) 12f else 0f)
                                .graphicsLayer {
                                    if (isDragging) {
                                        translationY = dragOffsetY
                                        scaleX = 1.03f
                                        scaleY = 1.03f
                                    }
                                }
                                .pointerInput(step.id) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            draggingStepId = step.id
                                            dragOffsetY = 0f
                                            pendingLayoutOffset = null
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            dragOffsetY += dragAmount.y
                                            val activeId = draggingStepId ?: return@detectDragGesturesAfterLongPress
                                            val visible = listState.layoutInfo.visibleItemsInfo
                                            val activeItem = visible.firstOrNull { it.key == activeId }
                                                ?: return@detectDragGesturesAfterLongPress
                                            val waitingOffset = pendingLayoutOffset
                                            if (waitingOffset != null) {
                                                if (activeItem.offset == waitingOffset) {
                                                    pendingLayoutOffset = null
                                                } else {
                                                    return@detectDragGesturesAfterLongPress
                                                }
                                            }
                                            val activeCenterY = activeItem.offset + activeItem.size / 2f + dragOffsetY
                                            val targetItem = visible.firstOrNull { info ->
                                                val key = info.key as? String ?: return@firstOrNull false
                                                key != activeId &&
                                                    activeCenterY >= info.offset &&
                                                    activeCenterY <= info.offset + info.size
                                            }
                                            if (targetItem != null) {
                                                val targetKey = targetItem.key as String
                                                val fromIdx = actions.indexOfFirst { it.id == activeId }
                                                val toIdx = actions.indexOfFirst { it.id == targetKey }
                                                if (fromIdx >= 0 && toIdx >= 0 && fromIdx != toIdx) {
                                                    val newActiveOffset = if (fromIdx < toIdx) {
                                                        targetItem.offset + targetItem.size - activeItem.size
                                                    } else {
                                                        targetItem.offset
                                                    }
                                                    pendingLayoutOffset = newActiveOffset
                                                    val mutable = actions.toMutableList()
                                                    val moved = mutable.removeAt(fromIdx)
                                                    mutable.add(toIdx, moved)
                                                    actions = mutable
                                                    dragOffsetY += (activeItem.offset - newActiveOffset).toFloat()
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                            }
                                        },
                                        onDragEnd = {
                                            draggingStepId = null
                                            dragOffsetY = 0f
                                            pendingLayoutOffset = null
                                        },
                                        onDragCancel = {
                                            draggingStepId = null
                                            dragOffsetY = 0f
                                            pendingLayoutOffset = null
                                        }
                                    )
                                }
                        ) {
                            if (index > 0) {
                                StepArrowConnector(
                                    isDataConnected = stepsAreDataConnected(actions[index - 1], step)
                                )
                            }
                            SentenceStepCard(
                                step = step,
                                index = index,
                                totalCount = actions.size,
                                indentLevel = indent,
                                isRunning = index == runningStepIndex,
                                onQuickEdit = { editingStep = it },
                                onUpdateStep = { updated ->
                                    actions = actions.map { if (it.id == updated.id) updated else it }
                                },
                                onMoveUp = {
                                    if (index > 0) {
                                        val mutable = actions.toMutableList()
                                        val moved = mutable.removeAt(index)
                                        mutable.add(index - 1, moved)
                                        actions = mutable
                                    }
                                },
                                onMoveDown = {
                                    if (index < actions.lastIndex) {
                                        val mutable = actions.toMutableList()
                                        val moved = mutable.removeAt(index)
                                        mutable.add(index + 1, moved)
                                        actions = mutable
                                    }
                                },
                                onDelete = {
                                    actions = actions.filterNot { it.id == step.id }
                                }
                            )
                        }
                    }
                }
            }
        }

        // 3. 底部悬浮液态玻璃栏：`🔍 搜索操作` + `▶ 试运行`
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LiquidGlassBox(
                modifier = Modifier.weight(1f),
                cornerRadius = 24.dp,
                elevation = 10.dp,
                topAlpha = 0.94f,
                bottomAlpha = 0.80f,
                onClick = { showActionPicker = true }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = tokens.textSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "搜索操作或选择 App…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.textMuted
                    )
                }
            }

            Surface(
                onClick = {
                    val wf = buildCurrent()
                    if (wf.actions.isEmpty()) {
                        Toast.makeText(context, "请先添加至少 1 个操作", Toast.LENGTH_SHORT).show()
                        showActionPicker = true
                    } else {
                        LeapFlowStore.launchWorkflow(
                            context = context,
                            workflow = wf,
                            source = "编辑器试运行",
                            onStepStart = { idx, _ -> runningStepIndex = idx },
                            onComplete = { runningStepIndex = -1 }
                        )
                    }
                },
                shape = CircleShape,
                color = tokens.accent,
                shadowElevation = 6.dp
            ) {
                Box(
                    modifier = Modifier.size(48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "运行测试",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }
    }

    // Apple 两级操作添加器
    if (showActionPicker) {
        AppleActionPickerSheet(
            onDismiss = { showActionPicker = false },
            onAddSteps = { suggestedTitle, newSteps ->
                if (newSteps.isNotEmpty()) {
                    if (actions.isEmpty() && isDefaultWorkflowName(name)) {
                        name = suggestedTitle
                    }
                    actions = actions + newSteps
                    showActionPicker = false
                }
            },
            onLaunchOfficialShortcut = { provider ->
                showActionPicker = false
                runCatching {
                    shortcutResultLauncher.launch(OfficialShortcutHelper.buildPickerIntent(provider))
                }.onFailure {
                    Toast.makeText(context, "无法拉起该快捷方式选择器", Toast.LENGTH_SHORT).show()
                }
            },
            onOpenDeepScanner = {
                showActionPicker = false
                showDeepScanner = true
            }
        )
    }

    // 折叠在二级页底部的实验性深层入口扫描器
    if (showDeepScanner) {
        DeepEntryScannerSheet(
            onDismiss = { showDeepScanner = false },
            onSelectAction = { suggestedTitle, step ->
                if (actions.isEmpty() && isDefaultWorkflowName(name)) {
                    name = suggestedTitle
                }
                actions = actions + step
                showDeepScanner = false
            }
        )
    }

    // 顶部「名称 ⌄」点击后的轻量设置面板（名称 / 图标 / 侧键固定 / 触发器）
    if (showMetaSheet) {
        ModalBottomSheet(
            onDismissRequest = { showMetaSheet = false },
            containerColor = tokens.card,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "快捷指令设置",
                    style = MaterialTheme.typography.titleLarge,
                    color = tokens.textPrimary
                )

                AppleInlineInput("名称", name, "例如：下班通勤") { name = it }
                HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                AppleInlineInput("备注", subtitle, "留空则自动摘要") { subtitle = it }

                Text("选择图标", style = MaterialTheme.typography.labelLarge, color = tokens.textSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(WorkflowIcon.entries) { item ->
                        val selected = item.key == iconKey
                        Surface(
                            onClick = { iconKey = item.key },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) tokens.accentSoft else tokens.surfaceMuted,
                            border = BorderStroke(
                                1.dp,
                                if (selected) tokens.accent else Color.Transparent
                            )
                        ) {
                            Box(
                                modifier = Modifier.size(40.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = item.vector,
                                    contentDescription = item.label,
                                    tint = if (selected) tokens.accent else tokens.textSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("固定到侧键浮层面板", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                        Text("在透明快捷面板中优先展示", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                    }
                    Switch(
                        checked = showInQuickSheet,
                        onCheckedChange = { showInQuickSheet = it },
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = tokens.success,
                            checkedThumbColor = Color.White,
                            uncheckedTrackColor = tokens.controlFill,
                            uncheckedBorderColor = Color.Transparent,
                            uncheckedThumbColor = Color.White
                        )
                    )
                }

                HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("自动触发条件（${triggers.size}）", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            onClick = { editingTriggerIndex = -1 },
                            shape = CircleShape,
                            color = tokens.accentSoft
                        ) {
                            Text(
                                text = "+ 触发器",
                                style = MaterialTheme.typography.labelMedium,
                                color = tokens.accent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                        Surface(
                            onClick = { editingConstraintIndex = -1 },
                            shape = CircleShape,
                            color = tokens.surfaceMuted
                        ) {
                            Text(
                                text = "+ 限制",
                                style = MaterialTheme.typography.labelMedium,
                                color = tokens.textSecondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                triggers.forEachIndexed { idx, trig ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(tokens.surfaceMuted)
                            .clickable { editingTriggerIndex = idx }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "当 ${trig.summary()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "编辑触发器",
                            tint = tokens.accent,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        IconButton(
                            onClick = { triggers = triggers.filterIndexed { i, _ -> i != idx } },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = "删除", tint = tokens.textMuted, modifier = Modifier.size(16.dp))
                        }
                    }
                }

                constraints.forEachIndexed { idx, c ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(tokens.surfaceMuted)
                            .clickable { editingConstraintIndex = idx }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "限制：${c.summary()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "编辑限制条件",
                            tint = tokens.accent,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        IconButton(
                            onClick = { constraints = constraints.filterIndexed { i, _ -> i != idx } },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = "删除", tint = tokens.textMuted, modifier = Modifier.size(16.dp))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    // 触发器可视化创建与参数编辑
    val trigIdx = editingTriggerIndex
    if (trigIdx != null) {
        val initialTrig = triggers.getOrNull(trigIdx)
        TriggerEditorSheet(
            initial = initialTrig,
            onDismiss = { editingTriggerIndex = null },
            onConfirm = { configured ->
                triggers = if (trigIdx >= 0 && trigIdx < triggers.size) {
                    triggers.toMutableList().apply { this[trigIdx] = configured }
                } else {
                    triggers + configured
                }
                editingTriggerIndex = null
            }
        )
    }

    // 限制条件可视化创建与参数编辑
    val consIdx = editingConstraintIndex
    if (consIdx != null) {
        val initialCons = constraints.getOrNull(consIdx)
        ConstraintEditorSheet(
            initial = initialCons,
            onDismiss = { editingConstraintIndex = null },
            onConfirm = { configured ->
                constraints = if (consIdx >= 0 && consIdx < constraints.size) {
                    constraints.toMutableList().apply { this[consIdx] = configured }
                } else if (constraints.none { it == configured }) {
                    constraints + configured
                } else {
                    constraints
                }
                editingConstraintIndex = null
            }
        )
    }

    if (showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
            containerColor = tokens.card,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = "保存对指令的修改？",
                    style = MaterialTheme.typography.titleLarge,
                    color = tokens.textPrimary
                )
            },
            text = {
                Text(
                    text = "当前快捷指令有尚未保存的更改，直接返回将丢失本次编辑内容。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.textSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardConfirm = false
                        onSave(buildCurrent())
                    }
                ) {
                    Text("保存并退出", color = tokens.accent, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { showDiscardConfirm = false }) {
                        Text("继续编辑", color = tokens.textSecondary)
                    }
                    TextButton(
                        onClick = {
                            showDiscardConfirm = false
                            onBack()
                        }
                    ) {
                        Text("放弃修改", color = tokens.danger)
                    }
                }
            }
        )
    }

    // 点击蓝色内联胶囊后的「人话参数微编辑弹窗」
    val targetEdit = editingStep
    if (targetEdit != null) {
        val availableVars = remember(actions, targetEdit.id) {
            collectAvailableVariables(actions, targetEdit.id)
        }
        SmartStepEditSheet(
            step = targetEdit,
            availableVariables = availableVars,
            onDismiss = { editingStep = null },
            onSave = { updated ->
                actions = actions.map { if (it.id == updated.id) updated else it }
                editingStep = null
            }
        )
    }
}

/**
 * 面向普通人的参数微编辑弹窗：
 * - 地图导航直接改「目的地」中文，隐藏原始 baidumap:// URI（按需展开）
 * - 亮度 / 音量使用顺滑 Apple 滑动条
 * - 文本参数内置「一键插入变量胶囊」（上一步结果 / 剪贴板 / 分享文本 / 前序变量），无需手打 {{}}
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SmartStepEditSheet(
    step: ActionStep,
    availableVariables: List<Pair<String, String>>,
    onDismiss: () -> Unit,
    onSave: (ActionStep) -> Unit
) {
    val tokens = LocalLeapTokens.current

    // 针对百度/高德地图深链自动识别目的地参数名，屏蔽底层 URL 细节
    val mapDestKey = remember(step) {
        if (step is ActionStep.OpenUri) {
            val l = step.uri.trim().lowercase()
            when {
                l.startsWith("baidumap://map/direction") -> "destination"
                l.startsWith("baidumap://map/navi") -> "query"
                l.startsWith("androidamap://keywordnavi") -> "keyword"
                else -> null
            }
        } else null
    }
    var showRawUri by remember(step.id) { mutableStateOf(false) }
    var mapDest by remember(step.id) {
        mutableStateOf(
            if (step is ActionStep.OpenUri && mapDestKey != null) {
                extractFriendlyUriParam(step.uri, mapDestKey).orEmpty()
            } else {
                ""
            }
        )
    }
    var httpMethod by remember(step.id) {
        mutableStateOf(if (step is ActionStep.HttpRequest) step.method.uppercase().ifBlank { "GET" } else "GET")
    }
    var httpLabel by remember(step.id) {
        mutableStateOf(if (step is ActionStep.HttpRequest) step.label else "")
    }
    var httpSaveVar by remember(step.id) {
        mutableStateOf(if (step is ActionStep.HttpRequest) step.saveToVar else "result")
    }
    var gestureStartX by remember(step.id) {
        mutableStateOf(if (step is ActionStep.UiGesture) (step.startXPercent * 100f).roundToInt().toString() else "50")
    }
    var gestureStartY by remember(step.id) {
        mutableStateOf(if (step is ActionStep.UiGesture) (step.startYPercent * 100f).roundToInt().toString() else "22")
    }
    var gestureEndX by remember(step.id) {
        mutableStateOf(if (step is ActionStep.UiGesture) (step.endXPercent * 100f).roundToInt().toString() else "50")
    }
    var gestureEndY by remember(step.id) {
        mutableStateOf(if (step is ActionStep.UiGesture) (step.endYPercent * 100f).roundToInt().toString() else "82")
    }

    var f1 by remember(step.id) {
        mutableStateOf(
            when (step) {
                is ActionStep.OpenApp -> step.appName
                is ActionStep.OpenActivity -> step.label
                is ActionStep.AppShortcut -> step.label
                is ActionStep.MediaControl -> step.command
                is ActionStep.DisplayControl -> step.mode
                is ActionStep.SendNotification -> step.notifyTitle
                is ActionStep.PromptInput -> step.title
                is ActionStep.ChooseOption -> step.title
                is ActionStep.OpenUri -> step.label
                is ActionStep.Delay -> (step.millis / 1000.0).toString().removeSuffix(".0")
                is ActionStep.UiWaitAndClick -> step.targetText
                is ActionStep.UiGesture -> step.gestureLabel
                is ActionStep.UiGlobalAction -> step.actionType
                is ActionStep.UiInputText -> step.textTemplate
                is ActionStep.SetRingerMode -> step.mode
                is ActionStep.Vibrate -> step.durationMs.toString()
                is ActionStep.WriteClipboard -> step.textTemplate
                is ActionStep.SetBrightness -> step.percent.toString()
                is ActionStep.SetVolume -> step.streamLabel
                is ActionStep.SetDnd -> if (step.enabled) "ON" else "OFF"
                is ActionStep.ToggleFlashlight -> "TOGGLE"
                is ActionStep.HttpRequest -> step.url
                is ActionStep.ShowMessage -> step.title
                is ActionStep.IfStart -> step.leftTemplate
                is ActionStep.RepeatStart -> step.countTemplate
                is ActionStep.StopWorkflow -> step.messageTemplate
                is ActionStep.RunWorkflow -> step.targetWorkflowId
                is ActionStep.TextTransform -> step.sourceTemplate
                is ActionStep.MathEval -> step.expressionTemplate
                is ActionStep.StoreValue -> step.key
                is ActionStep.ReadValue -> step.key
                is ActionStep.SystemShare -> step.textTemplate
                is ActionStep.SetAlarmTimer -> step.mode
                is ActionStep.SpeakText -> step.textTemplate
                is ActionStep.GetDeviceInfo -> step.metric
                else -> ""
            }
        )
    }

    var f2 by remember(step.id) {
        mutableStateOf(
            when (step) {
                is ActionStep.OpenApp -> step.packageName
                is ActionStep.OpenActivity -> step.packageName
                is ActionStep.AppShortcut -> step.intentUri
                is ActionStep.SendNotification -> step.contentTemplate
                is ActionStep.PromptInput -> step.hint
                is ActionStep.ChooseOption -> step.optionsCsv
                is ActionStep.OpenUri -> step.uri
                is ActionStep.UiWaitAndClick -> step.timeoutMs.toString()
                is ActionStep.SetVolume -> step.percent.toString()
                is ActionStep.HttpRequest -> step.bodyTemplate
                is ActionStep.ShowMessage -> step.messageTemplate
                is ActionStep.IfStart -> step.operator
                is ActionStep.RepeatStart -> step.indexVar
                is ActionStep.RunWorkflow -> step.targetWorkflowName
                is ActionStep.TextTransform -> step.operation
                is ActionStep.MathEval -> step.saveToVar
                is ActionStep.StoreValue -> step.valueTemplate
                is ActionStep.ReadValue -> step.defaultValue
                is ActionStep.SetAlarmTimer -> step.hourOrSeconds.toString()
                is ActionStep.GetDeviceInfo -> step.saveToVar
                else -> ""
            }
        )
    }

    var f3 by remember(step.id) {
        mutableStateOf(
            when (step) {
                is ActionStep.OpenActivity -> step.activityName
                is ActionStep.PromptInput -> step.saveToVar
                is ActionStep.ChooseOption -> step.saveToVar
                is ActionStep.HttpRequest -> step.jsonExtractPath
                is ActionStep.IfStart -> step.rightTemplate
                is ActionStep.TextTransform -> step.arg1
                is ActionStep.ReadValue -> step.saveToVar
                is ActionStep.SetAlarmTimer -> step.minute.toString()
                else -> ""
            }
        )
    }

    var f4 by remember(step.id) {
        mutableStateOf(
            when (step) {
                is ActionStep.TextTransform -> step.arg2
                is ActionStep.SetAlarmTimer -> step.label
                else -> ""
            }
        )
    }

    var f5 by remember(step.id) {
        mutableStateOf(
            when (step) {
                is ActionStep.TextTransform -> step.saveToVar
                else -> ""
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = tokens.card,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = step.title(),
                style = MaterialTheme.typography.titleLarge,
                color = tokens.textPrimary
            )

            when (step) {
                is ActionStep.OpenUri -> {
                    if (mapDestKey != null) {
                        AppleInlineInput("目的地", mapDest, "输入地点名（如 故宫 / 广州南站）") {
                            mapDest = it
                            f2 = replaceFriendlyUriParam(f2, mapDestKey, it.trim().ifBlank { "故宫" })
                        }
                        VariableInsertBar(availableVariables) { token ->
                            val encodedToken = token.replace("}}", "|urlencode}}")
                            mapDest = encodedToken
                            f2 = replaceFriendlyUriParam(f2, mapDestKey, encodedToken)
                        }
                        Text(
                            text = if (showRawUri) "收起完整链接" else "高级：编辑原始深链 URI",
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.accent,
                            modifier = Modifier.clickable {
                                if (showRawUri) {
                                    extractFriendlyUriParam(f2, mapDestKey)?.let { mapDest = it }
                                }
                                showRawUri = !showRawUri
                            }
                        )
                        if (showRawUri) {
                            AppleInlineInput("显示名称", f1, "例如：百度地图驾车导航") { f1 = it }
                            HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                            AppleInlineInput("完整 URI", f2, "baidumap://...") {
                                f2 = it
                                extractFriendlyUriParam(it, mapDestKey)?.let { extracted -> mapDest = extracted }
                            }
                        }
                    } else if (step.uri.startsWith("tel:", true)) {
                        var phone by remember(step.id) { mutableStateOf(step.uri.removePrefix("tel:")) }
                        AppleInlineInput("电话号码", phone, "输入号码，例如 10086") {
                            phone = it
                            f2 = "tel:${it.trim()}"
                        }
                    } else {
                        AppleInlineInput("名称", f1, "例如：打开网页") { f1 = it }
                        HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                        AppleInlineInput("链接地址", f2, "https://... 或应用协议") { f2 = it }
                        VariableInsertBar(availableVariables) { token -> f2 += token }
                    }
                }

                is ActionStep.SetBrightness -> {
                    val pct = (f1.toIntOrNull() ?: step.percent).coerceIn(1, 100)
                    Text("屏幕亮度：$pct%", style = MaterialTheme.typography.titleMedium, color = tokens.accent)
                    Slider(
                        value = pct.toFloat(),
                        onValueChange = { f1 = it.roundToInt().toString() },
                        valueRange = 1f..100f,
                        colors = SliderDefaults.colors(thumbColor = tokens.accent, activeTrackColor = tokens.accent)
                    )
                }

                is ActionStep.SetVolume -> {
                    val streams = remember { listOf("媒体", "铃声", "闹钟") }
                    CategoryPillRow(
                        categories = streams,
                        selected = f1,
                        onSelect = { f1 = it },
                        contentPadding = PaddingValues(0.dp)
                    )
                    val pct = (f2.toIntOrNull() ?: step.percent).coerceIn(0, 100)
                    Text("$f1 音量：$pct%", style = MaterialTheme.typography.titleMedium, color = tokens.accent)
                    Slider(
                        value = pct.toFloat(),
                        onValueChange = { f2 = it.roundToInt().toString() },
                        valueRange = 0f..100f,
                        colors = SliderDefaults.colors(thumbColor = tokens.accent, activeTrackColor = tokens.accent)
                    )
                }

                is ActionStep.Delay -> {
                    val quickSecs = remember { listOf("0.5", "1", "2", "3", "5") }
                    CategoryPillRow(
                        categories = quickSecs.map { "${it}秒" },
                        selected = "${f1}秒",
                        onSelect = { f1 = it.removeSuffix("秒") },
                        contentPadding = PaddingValues(0.dp)
                    )
                    AppleInlineInput("等待秒数", f1, "例如 0.6 或 2") { f1 = it }
                }

                is ActionStep.SetDnd -> {
                    CategoryPillRow(
                        categories = listOf("开启勿扰", "关闭勿扰"),
                        selected = if (f1 == "ON") "开启勿扰" else "关闭勿扰",
                        onSelect = { f1 = if (it == "开启勿扰") "ON" else "OFF" },
                        contentPadding = PaddingValues(0.dp)
                    )
                }

                is ActionStep.SetRingerMode -> {
                    val opts = remember { listOf("静音" to "SILENT", "震动" to "VIBRATE", "响铃" to "NORMAL") }
                    CategoryPillRow(
                        categories = opts.map { it.first },
                        selected = opts.firstOrNull { it.second == f1.uppercase() }?.first ?: "",
                        onSelect = { p -> f1 = opts.first { it.first == p }.second },
                        contentPadding = PaddingValues(0.dp)
                    )
                }

                is ActionStep.MediaControl -> {
                    val opts = remember { listOf("播放 / 暂停" to "PLAY_PAUSE", "下一曲" to "NEXT", "上一曲" to "PREVIOUS", "停止" to "STOP") }
                    CategoryPillRow(
                        categories = opts.map { it.first },
                        selected = opts.firstOrNull { it.second == f1.uppercase() }?.first ?: "",
                        onSelect = { p -> f1 = opts.first { it.first == p }.second },
                        contentPadding = PaddingValues(0.dp)
                    )
                }

                is ActionStep.DisplayControl -> {
                    val opts = remember {
                        listOf(
                            "切换自动旋转" to "AUTO_ROTATE_TOGGLE",
                            "自动亮度开" to "AUTO_BRIGHTNESS_ON",
                            "自动亮度关" to "AUTO_BRIGHTNESS_OFF",
                            "锁定竖屏" to "LOCK_PORTRAIT",
                            "锁定横屏" to "LOCK_LANDSCAPE"
                        )
                    }
                    CategoryPillRow(
                        categories = opts.map { it.first },
                        selected = opts.firstOrNull { it.second == f1.uppercase() }?.first ?: "",
                        onSelect = { p -> f1 = opts.first { it.first == p }.second },
                        contentPadding = PaddingValues(0.dp)
                    )
                }

                is ActionStep.PromptInput -> {
                    AppleInlineInput("提问标题", f1, "例如：想去哪里？") { f1 = it }
                    HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                    AppleInlineInput("占位提示", f2, "输入提示语") { f2 = it }
                    HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                    AppleInlineInput("保存变量", f3, "英文/数字，如 dest") { f3 = sanitizeVarName(it) }
                }

                is ActionStep.ChooseOption -> {
                    AppleInlineInput("菜单标题", f1, "例如：选择目的地") { f1 = it }
                    HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                    AppleInlineInput("选项列表", f2, "用逗号隔开，如 故宫,天安门,北京南站") { f2 = it }
                    HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                    AppleInlineInput("保存变量", f3, "英文/数字，如 choice") { f3 = sanitizeVarName(it) }
                }

                is ActionStep.SendNotification -> {
                    AppleInlineInput("通知标题", f1, "例如：提醒") { f1 = it }
                    HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                    AppleInlineInput("通知内容", f2, "正文内容") { f2 = it }
                    VariableInsertBar(availableVariables) { token -> f2 += token }
                }

                is ActionStep.ShowMessage -> {
                    AppleInlineInput("弹窗标题", f1, "执行完成") { f1 = it }
                    HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                    AppleInlineInput("展示内容", f2, "自定义文案或引用变量") { f2 = it }
                    VariableInsertBar(availableVariables) { token -> f2 += token }
                }

                is ActionStep.WriteClipboard, is ActionStep.SystemShare, is ActionStep.SpeakText, is ActionStep.UiInputText -> {
                    AppleInlineInput("文本内容", f1, "输入文本或点下方插入变量") { f1 = it }
                    VariableInsertBar(availableVariables) { token -> f1 += token }
                }

                is ActionStep.SetAlarmTimer -> {
                    val modeOpts = remember { listOf("倒计时" to "TIMER", "定闹钟" to "ALARM") }
                    CategoryPillRow(
                        categories = modeOpts.map { it.first },
                        selected = modeOpts.firstOrNull { it.second == f1.uppercase() }?.first ?: "倒计时",
                        onSelect = { p -> f1 = modeOpts.first { it.first == p }.second },
                        contentPadding = PaddingValues(0.dp)
                    )
                    if (f1.equals("ALARM", true)) {
                        AppleInlineInput("小时(0-23)", f2, "如 7") { f2 = it }
                        HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                        AppleInlineInput("分钟(0-59)", f3, "如 30") { f3 = it }
                    } else {
                        val quickMin = remember { listOf("1分钟" to "60", "3分钟" to "180", "5分钟" to "300", "15分钟" to "900", "30分钟" to "1800") }
                        CategoryPillRow(
                            categories = quickMin.map { it.first },
                            selected = quickMin.firstOrNull { it.second == f2 }?.first ?: "",
                            onSelect = { p -> f2 = quickMin.first { it.first == p }.second },
                            contentPadding = PaddingValues(0.dp)
                        )
                        AppleInlineInput("时长（秒）", f2, "如 300") { f2 = it }
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                    AppleInlineInput("提醒标签", f4, "如 泡茶提醒") { f4 = it }
                }

                is ActionStep.GetDeviceInfo -> {
                    val opts = remember {
                        listOf(
                            "当前电量" to "BATTERY_LEVEL",
                            "是否充电" to "IS_CHARGING",
                            "当前时间" to "DATE_TIME",
                            "剪贴板" to "CLIPBOARD",
                            "当前应用" to "CURRENT_APP"
                        )
                    }
                    CategoryPillRow(
                        categories = opts.map { it.first },
                        selected = opts.firstOrNull { it.second == f1.uppercase() }?.first ?: "",
                        onSelect = { p -> f1 = opts.first { it.first == p }.second },
                        contentPadding = PaddingValues(0.dp)
                    )
                    AppleInlineInput("保存变量", f2, "如 battery") { f2 = sanitizeVarName(it) }
                }

                is ActionStep.IfStart -> {
                    val ops = remember {
                        listOf(
                            "包含" to "CONTAINS",
                            "不包含" to "NOT_CONTAINS",
                            "等于" to "EQUALS",
                            "不等于" to "NOT_EQUALS",
                            "开头是" to "STARTS_WITH",
                            "结尾是" to "ENDS_WITH",
                            "大于" to "GT",
                            "大于等于" to "GTE",
                            "小于" to "LT",
                            "小于等于" to "LTE",
                            "正则" to "REGEX",
                            "为空" to "IS_EMPTY",
                            "非空" to "NOT_EMPTY"
                        )
                    }
                    AppleInlineInput("判断内容", f1, "选择下方变量或输入") { f1 = it }
                    VariableInsertBar(availableVariables) { token -> f1 = token }
                    CategoryPillRow(
                        categories = ops.map { it.first },
                        selected = ops.firstOrNull { it.second == f2.uppercase() }?.first ?: "",
                        onSelect = { p -> f2 = ops.first { it.first == p }.second },
                        contentPadding = PaddingValues(0.dp)
                    )
                    if (f2.uppercase() !in listOf("IS_EMPTY", "NOT_EMPTY")) {
                        AppleInlineInput("比较值", f3, "输入目标文字或数字") { f3 = it }
                    }
                }

                is ActionStep.RepeatStart -> {
                    val quickN = remember { listOf("2次" to "2", "3次" to "3", "5次" to "5", "10次" to "10") }
                    CategoryPillRow(
                        categories = quickN.map { it.first },
                        selected = "${f1}次",
                        onSelect = { p -> f1 = quickN.first { it.first == p }.second },
                        contentPadding = PaddingValues(0.dp)
                    )
                    AppleInlineInput("重复次数", f1, "上限 200") { f1 = it }
                }

                is ActionStep.RunWorkflow -> {
                    val all = remember { LeapFlowStore.workflows.value }
                    Text("点选要运行的子指令：", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                    CategoryPillRow(
                        categories = all.map { it.name },
                        selected = f2,
                        onSelect = { picked ->
                            all.firstOrNull { it.name == picked }?.let { wf ->
                                f1 = wf.id
                                f2 = wf.name
                            }
                        },
                        contentPadding = PaddingValues(0.dp)
                    )
                }

                is ActionStep.TextTransform -> {
                    val ops = remember {
                        listOf(
                            "去空格" to "TRIM",
                            "替换" to "REPLACE",
                            "正则替换" to "REGEX_REPLACE",
                            "正则提取" to "REGEX_EXTRACT",
                            "大写" to "UPPER",
                            "小写" to "LOWER",
                            "URL编码" to "URL_ENCODE",
                            "URL解码" to "URL_DECODE",
                            "Base64编码" to "BASE64_ENCODE",
                            "Base64解码" to "BASE64_DECODE",
                            "SHA256" to "SHA256",
                            "字数" to "LENGTH",
                            "取分隔首段" to "SPLIT_FIRST",
                            "取指定行" to "SPLIT_LINE"
                        )
                    }
                    AppleInlineInput("源文本", f1, "选择变量或输入") { f1 = it }
                    VariableInsertBar(availableVariables) { token -> f1 = token }
                    CategoryPillRow(
                        categories = ops.map { it.first },
                        selected = ops.firstOrNull { it.second == f2.uppercase() }?.first ?: "",
                        onSelect = { p -> f2 = ops.first { it.first == p }.second },
                        contentPadding = PaddingValues(0.dp)
                    )
                    when (f2.uppercase()) {
                        "REPLACE", "REGEX_REPLACE", "REGEX_EXTRACT" -> {
                            AppleInlineInput("查找/正则", f3, "关键词或正则表达式") { f3 = it }
                        }
                        "SPLIT_FIRST" -> {
                            AppleInlineInput("分隔符", f3, "留空则按换行分隔") { f3 = it }
                        }
                        "SPLIT_LINE" -> {
                            AppleInlineInput("行号", f3, "从 1 开始，如 1") { f3 = it }
                        }
                    }
                    if (f2.uppercase() in listOf("REPLACE", "REGEX_REPLACE")) {
                        AppleInlineInput("替换为", f4, "新文本") { f4 = it }
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                    AppleInlineInput("保存变量", f5, "英文/数字，如 text_out") { f5 = sanitizeVarName(it) }
                }

                is ActionStep.MathEval -> {
                    AppleInlineInput("数学表达式", f1, "如 ({{input}} * 0.85) + 10") { f1 = it }
                    VariableInsertBar(availableVariables) { token -> f1 += token }
                }

                is ActionStep.StoreValue -> {
                    AppleInlineInput("存储名称", f1, "如 车位号") { f1 = it }
                    HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                    AppleInlineInput("保存内容", f2, "选择变量或输入") { f2 = it }
                    VariableInsertBar(availableVariables) { token -> f2 = token }
                }

                is ActionStep.ReadValue -> {
                    AppleInlineInput("存储名称", f1, "要读取的名称") { f1 = it }
                    HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                    AppleInlineInput("兜底默认值", f2, "未保存过时使用") { f2 = it }
                    HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                    AppleInlineInput("保存变量", f3, "如 stored") { f3 = sanitizeVarName(it) }
                }

                is ActionStep.UiWaitAndClick -> {
                    AppleInlineInput("屏幕文字", f1, "例如：羊城通") { f1 = it }
                    HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                    AppleInlineInput("最长等待(ms)", f2, "4500") { f2 = it }
                }

                is ActionStep.UiGlobalAction -> {
                    val opts = remember {
                        listOf("截屏" to "TAKE_SCREENSHOT", "锁屏" to "LOCK_SCREEN", "分屏" to "SPLIT_SCREEN", "控制中心" to "QUICK_SETTINGS", "返回" to "BACK", "桌面" to "HOME")
                    }
                    CategoryPillRow(
                        categories = opts.map { it.first },
                        selected = opts.firstOrNull { it.second == f1.uppercase() }?.first ?: "",
                        onSelect = { p -> f1 = opts.first { it.first == p }.second },
                        contentPadding = PaddingValues(0.dp)
                    )
                }

                is ActionStep.OpenApp -> {
                    AppleInlineInput("应用名称", f1, "例如：微信") { f1 = it }
                    HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                    AppleInlineInput("应用包名", f2, "com.tencent.mm") { f2 = it }
                }

                is ActionStep.OpenActivity -> {
                    AppleInlineInput("显示名称", f1, "例如：扫一扫") { f1 = it }
                    HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                    AppleInlineInput("包名", f2, "com.xxx.app") { f2 = it }
                    HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                    AppleInlineInput("页面类名", f3, "Activity 类名") { f3 = it }
                }

                is ActionStep.AppShortcut -> {
                    AppleInlineInput("快捷名称", f1, "名称") { f1 = it }
                }

                is ActionStep.HttpRequest -> {
                    val methods = remember { listOf("GET", "POST", "PUT", "DELETE", "PATCH") }
                    CategoryPillRow(
                        categories = methods,
                        selected = httpMethod,
                        onSelect = { httpMethod = it },
                        contentPadding = PaddingValues(0.dp)
                    )
                    AppleInlineInput("显示名称", httpLabel, "例如：调用 AI 接口") { httpLabel = it }
                    HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                    AppleInlineInput("接口 URL", f1, "https://... 或 http://192.168...") { f1 = it }
                    VariableInsertBar(availableVariables) { token -> f1 += token }
                    if (httpMethod != "GET" && httpMethod != "HEAD") {
                        HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                        AppleInlineInput("请求体(JSON)", f2, "{\"text\":\"{{clipboard}}\"}") { f2 = it }
                        VariableInsertBar(availableVariables) { token -> f2 += token }
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                    AppleInlineInput("提取路径", f3, "可选 JSONPath，如 json.text") { f3 = it }
                    HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                    AppleInlineInput("保存变量", httpSaveVar, "如 result") { httpSaveVar = sanitizeVarName(it) }
                }

                is ActionStep.Vibrate -> {
                    AppleInlineInput("震动毫秒", f1, "60") { f1 = it }
                }

                is ActionStep.StopWorkflow -> {
                    AppleInlineInput("结束提示", f1, "已停止执行") { f1 = it }
                }

                is ActionStep.UiGesture -> {
                    val presets = remember {
                        listOf(
                            "下拉小程序栏" to listOf("50", "22", "50", "82"),
                            "上滑翻页" to listOf("50", "78", "50", "24"),
                            "向左滑" to listOf("85", "50", "15", "50"),
                            "向右滑" to listOf("15", "50", "85", "50")
                        )
                    }
                    CategoryPillRow(
                        categories = presets.map { it.first },
                        selected = f1,
                        onSelect = { label ->
                            val coords = presets.first { it.first == label }.second
                            f1 = label
                            gestureStartX = coords[0]
                            gestureStartY = coords[1]
                            gestureEndX = coords[2]
                            gestureEndY = coords[3]
                        },
                        contentPadding = PaddingValues(0.dp)
                    )
                    AppleInlineInput("手势说明", f1, "下拉打开小程序栏") { f1 = it }
                    HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                    AppleInlineInput("起点 X (%)", gestureStartX, "2~98，如 50") { gestureStartX = it }
                    AppleInlineInput("起点 Y (%)", gestureStartY, "2~98，如 22") { gestureStartY = it }
                    AppleInlineInput("终点 X (%)", gestureEndX, "2~98，如 50") { gestureEndX = it }
                    AppleInlineInput("终点 Y (%)", gestureEndY, "2~98，如 82") { gestureEndY = it }
                }

                is ActionStep.ToggleFlashlight,
                is ActionStep.ElseBranch,
                is ActionStep.EndIf,
                is ActionStep.EndRepeat -> {
                    Text("此步骤无需额外参数配置。", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Surface(
                    onClick = {
                        val updated: ActionStep = when (step) {
                            is ActionStep.OpenUri -> {
                                val resolvedUri = if (mapDestKey != null && !showRawUri) {
                                    val newDest = mapDest.trim().ifBlank { "故宫" }
                                    replaceFriendlyUriParam(f2.ifBlank { step.uri }, mapDestKey, newDest)
                                } else {
                                    f2.ifBlank { step.uri }
                                }
                                step.copy(
                                    label = f1.ifBlank { step.label },
                                    uri = resolvedUri
                                )
                            }
                            is ActionStep.OpenApp -> step.copy(appName = f1.ifBlank { step.appName }, packageName = f2.ifBlank { step.packageName })
                            is ActionStep.OpenActivity -> step.copy(label = f1.ifBlank { step.label }, packageName = f2.ifBlank { step.packageName }, activityName = f3.ifBlank { step.activityName })
                            is ActionStep.AppShortcut -> step.copy(label = f1.ifBlank { step.label }, intentUri = f2.ifBlank { step.intentUri })
                            is ActionStep.MediaControl -> step.copy(command = f1.trim().uppercase().ifBlank { step.command })
                            is ActionStep.DisplayControl -> step.copy(mode = f1.trim().uppercase().ifBlank { step.mode })
                            is ActionStep.SendNotification -> step.copy(notifyTitle = f1.ifBlank { step.notifyTitle }, contentTemplate = f2)
                            is ActionStep.PromptInput -> step.copy(title = f1.ifBlank { step.title }, hint = f2.ifBlank { step.hint }, saveToVar = sanitizeVarName(f3).ifBlank { step.saveToVar })
                            is ActionStep.ChooseOption -> step.copy(title = f1.ifBlank { step.title }, optionsCsv = f2.ifBlank { step.optionsCsv }, saveToVar = sanitizeVarName(f3).ifBlank { step.saveToVar })
                            is ActionStep.Delay -> {
                                val sec = f1.trim().toDoubleOrNull()?.coerceIn(0.05, 60.0)
                                step.copy(millis = if (sec != null) (sec * 1000.0).roundToInt().toLong() else step.millis)
                            }
                            is ActionStep.UiWaitAndClick -> step.copy(targetText = f1.ifBlank { step.targetText }, timeoutMs = f2.toLongOrNull()?.coerceIn(500L, 30000L) ?: step.timeoutMs)
                            is ActionStep.UiGesture -> {
                                val sx = (gestureStartX.toFloatOrNull()?.div(100f) ?: step.startXPercent).coerceIn(0.02f, 0.98f)
                                val sy = (gestureStartY.toFloatOrNull()?.div(100f) ?: step.startYPercent).coerceIn(0.02f, 0.98f)
                                val ex = (gestureEndX.toFloatOrNull()?.div(100f) ?: step.endXPercent).coerceIn(0.02f, 0.98f)
                                val ey = (gestureEndY.toFloatOrNull()?.div(100f) ?: step.endYPercent).coerceIn(0.02f, 0.98f)
                                step.copy(
                                    gestureLabel = f1.ifBlank { step.gestureLabel },
                                    startXPercent = sx,
                                    startYPercent = sy,
                                    endXPercent = ex,
                                    endYPercent = ey
                                )
                            }
                            is ActionStep.UiGlobalAction -> step.copy(actionType = f1.trim().uppercase().ifBlank { step.actionType })
                            is ActionStep.UiInputText -> step.copy(textTemplate = f1)
                            is ActionStep.SetRingerMode -> step.copy(mode = f1.trim().uppercase().ifBlank { step.mode })
                            is ActionStep.Vibrate -> step.copy(durationMs = f1.toLongOrNull()?.coerceIn(15L, 1000L) ?: step.durationMs)
                            is ActionStep.WriteClipboard -> step.copy(textTemplate = f1)
                            is ActionStep.SetBrightness -> step.copy(percent = f1.toIntOrNull()?.coerceIn(1, 100) ?: step.percent)
                            is ActionStep.SetVolume -> step.copy(streamLabel = f1.ifBlank { step.streamLabel }, percent = f2.toIntOrNull()?.coerceIn(0, 100) ?: step.percent)
                            is ActionStep.SetDnd -> step.copy(enabled = f1 == "ON")
                            is ActionStep.ToggleFlashlight -> step
                            is ActionStep.HttpRequest -> step.copy(
                                label = httpLabel.ifBlank { step.label },
                                method = httpMethod.ifBlank { step.method },
                                url = f1.ifBlank { step.url },
                                bodyTemplate = f2,
                                jsonExtractPath = f3,
                                saveToVar = sanitizeVarName(httpSaveVar).ifBlank { step.saveToVar }
                            )
                            is ActionStep.ShowMessage -> step.copy(title = f1.ifBlank { step.title }, messageTemplate = f2)
                            is ActionStep.IfStart -> step.copy(leftTemplate = f1.ifBlank { step.leftTemplate }, operator = f2.trim().uppercase().ifBlank { step.operator }, rightTemplate = f3)
                            is ActionStep.ElseBranch -> step
                            is ActionStep.EndIf -> step
                            is ActionStep.RepeatStart -> step.copy(countTemplate = f1.trim().ifBlank { step.countTemplate }, indexVar = sanitizeVarName(f2).ifBlank { step.indexVar })
                            is ActionStep.EndRepeat -> step
                            is ActionStep.StopWorkflow -> step.copy(messageTemplate = f1)
                            is ActionStep.RunWorkflow -> step.copy(targetWorkflowId = f1.ifBlank { step.targetWorkflowId }, targetWorkflowName = f2.ifBlank { step.targetWorkflowName })
                            is ActionStep.TextTransform -> step.copy(sourceTemplate = f1.ifBlank { step.sourceTemplate }, operation = f2.trim().uppercase().ifBlank { step.operation }, arg1 = f3, arg2 = f4, saveToVar = sanitizeVarName(f5).ifBlank { step.saveToVar })
                            is ActionStep.MathEval -> step.copy(expressionTemplate = f1.ifBlank { step.expressionTemplate }, saveToVar = sanitizeVarName(f2).ifBlank { step.saveToVar })
                            is ActionStep.StoreValue -> step.copy(key = f1.trim().ifBlank { step.key }, valueTemplate = f2)
                            is ActionStep.ReadValue -> step.copy(key = f1.trim().ifBlank { step.key }, defaultValue = f2, saveToVar = sanitizeVarName(f3).ifBlank { step.saveToVar })
                            is ActionStep.SystemShare -> step.copy(textTemplate = f1)
                            is ActionStep.SetAlarmTimer -> step.copy(mode = f1.trim().uppercase().ifBlank { step.mode }, hourOrSeconds = f2.trim().toIntOrNull()?.coerceIn(0, 86400) ?: step.hourOrSeconds, minute = f3.trim().toIntOrNull()?.coerceIn(0, 59) ?: step.minute, label = f4.ifBlank { step.label })
                            is ActionStep.SpeakText -> step.copy(textTemplate = f1)
                            is ActionStep.GetDeviceInfo -> step.copy(metric = f1.trim().uppercase().ifBlank { step.metric }, saveToVar = sanitizeVarName(f2).ifBlank { step.saveToVar })
                        }
                        onSave(updated)
                    },
                    shape = CircleShape,
                    color = tokens.accent
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Text("确定", style = MaterialTheme.typography.labelLarge, color = Color.White)
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TriggerEditorSheet(
    initial: TriggerConfig?,
    onDismiss: () -> Unit,
    onConfirm: (TriggerConfig) -> Unit
) {
    val tokens = LocalLeapTokens.current
    val types = remember { listOf("蓝牙", "Wi-Fi", "定时", "充电", "通知") }
    var selectedType by remember(initial) {
        mutableStateOf(
            when (initial) {
                is TriggerConfig.Wifi -> "Wi-Fi"
                is TriggerConfig.Schedule -> "定时"
                is TriggerConfig.Battery -> "充电"
                is TriggerConfig.Notification -> "通知"
                else -> "蓝牙"
            }
        )
    }

    var btDevice by remember(initial) {
        mutableStateOf((initial as? TriggerConfig.Bluetooth)?.deviceName ?: "*")
    }
    var btOnConnect by remember(initial) {
        mutableStateOf((initial as? TriggerConfig.Bluetooth)?.onConnect ?: true)
    }
    var wifiSsid by remember(initial) {
        mutableStateOf((initial as? TriggerConfig.Wifi)?.ssid ?: "*")
    }
    var wifiOnConnect by remember(initial) {
        mutableStateOf((initial as? TriggerConfig.Wifi)?.onConnect ?: true)
    }
    var schedTime by remember(initial) {
        mutableStateOf((initial as? TriggerConfig.Schedule)?.timeText ?: "08:30")
    }
    var schedRepeat by remember(initial) {
        mutableStateOf((initial as? TriggerConfig.Schedule)?.repeatLabel ?: "工作日")
    }
    var batteryOnCharge by remember(initial) {
        mutableStateOf(
            (initial as? TriggerConfig.Battery)?.description?.let {
                !(it.contains("断开") || it.contains("拔出"))
            } ?: true
        )
    }
    var notifyApp by remember(initial) {
        mutableStateOf((initial as? TriggerConfig.Notification)?.appName ?: "任意应用")
    }
    var notifyKeyword by remember(initial) {
        mutableStateOf((initial as? TriggerConfig.Notification)?.keyword ?: "取件码")
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = tokens.card,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (initial == null) "添加自动触发条件" else "编辑自动触发条件",
                style = MaterialTheme.typography.titleLarge,
                color = tokens.textPrimary
            )
            CategoryPillRow(
                categories = types,
                selected = selectedType,
                onSelect = { selectedType = it },
                contentPadding = PaddingValues(0.dp)
            )
            when (selectedType) {
                "蓝牙" -> {
                    CategoryPillRow(
                        categories = listOf("连上蓝牙时", "断开蓝牙时"),
                        selected = if (btOnConnect) "连上蓝牙时" else "断开蓝牙时",
                        onSelect = { btOnConnect = (it == "连上蓝牙时") },
                        contentPadding = PaddingValues(0.dp)
                    )
                    AppleInlineInput("设备名称", btDevice, "输入蓝牙名（填 * 表示任意设备）") { btDevice = it }
                }
                "Wi-Fi" -> {
                    CategoryPillRow(
                        categories = listOf("连上 Wi-Fi 时", "离开 Wi-Fi 时"),
                        selected = if (wifiOnConnect) "连上 Wi-Fi 时" else "离开 Wi-Fi 时",
                        onSelect = { wifiOnConnect = (it == "连上 Wi-Fi 时") },
                        contentPadding = PaddingValues(0.dp)
                    )
                    AppleInlineInput("Wi-Fi 名称", wifiSsid, "输入 SSID（填 * 无需位置权限）") { wifiSsid = it }
                }
                "定时" -> {
                    val repeats = remember { listOf("每天", "工作日", "周末") }
                    CategoryPillRow(
                        categories = repeats,
                        selected = schedRepeat,
                        onSelect = { schedRepeat = it },
                        contentPadding = PaddingValues(0.dp)
                    )
                    val quickTimes = remember { listOf("07:30", "08:30", "18:00", "22:30") }
                    CategoryPillRow(
                        categories = quickTimes,
                        selected = schedTime,
                        onSelect = { schedTime = it },
                        contentPadding = PaddingValues(0.dp)
                    )
                    AppleInlineInput("触发时间", schedTime, "24小时制 HH:mm，如 08:30") { schedTime = it }
                }
                "充电" -> {
                    CategoryPillRow(
                        categories = listOf("开始充电", "断开充电"),
                        selected = if (batteryOnCharge) "开始充电" else "断开充电",
                        onSelect = { batteryOnCharge = (it == "开始充电") },
                        contentPadding = PaddingValues(0.dp)
                    )
                }
                "通知" -> {
                    AppleInlineInput("来源应用", notifyApp, "应用名/包名，或填 任意应用") { notifyApp = it }
                    HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                    AppleInlineInput("包含关键词", notifyKeyword, "例如：取件码 / 验证码") { notifyKeyword = it }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Surface(
                    onClick = {
                        val built: TriggerConfig = when (selectedType) {
                            "Wi-Fi" -> TriggerConfig.Wifi(
                                ssid = wifiSsid.trim().ifBlank { "*" },
                                onConnect = wifiOnConnect
                            )
                            "定时" -> TriggerConfig.Schedule(
                                timeText = normalizeHhMm(schedTime, "08:30"),
                                repeatLabel = schedRepeat
                            )
                            "充电" -> TriggerConfig.Battery(
                                description = if (batteryOnCharge) "开始充电" else "断开充电"
                            )
                            "通知" -> TriggerConfig.Notification(
                                appName = notifyApp.trim().ifBlank { "任意应用" },
                                keyword = notifyKeyword.trim()
                            )
                            else -> TriggerConfig.Bluetooth(
                                deviceName = btDevice.trim().ifBlank { "*" },
                                onConnect = btOnConnect
                            )
                        }
                        onConfirm(built)
                    },
                    shape = CircleShape,
                    color = tokens.accent
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Text("确定", style = MaterialTheme.typography.labelLarge, color = Color.White)
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ConstraintEditorSheet(
    initial: ConstraintConfig?,
    onDismiss: () -> Unit,
    onConfirm: (ConstraintConfig) -> Unit
) {
    val tokens = LocalLeapTokens.current
    val types = remember { listOf("时间段", "屏幕状态") }
    var selectedType by remember(initial) {
        mutableStateOf(if (initial is ConstraintConfig.ScreenState) "屏幕状态" else "时间段")
    }
    var startTime by remember(initial) {
        mutableStateOf((initial as? ConstraintConfig.TimeRange)?.start ?: "08:00")
    }
    var endTime by remember(initial) {
        mutableStateOf((initial as? ConstraintConfig.TimeRange)?.end ?: "22:00")
    }
    var mustBeUnlocked by remember(initial) {
        mutableStateOf((initial as? ConstraintConfig.ScreenState)?.mustBeUnlocked ?: true)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = tokens.card,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (initial == null) "添加触发限制条件" else "编辑触发限制条件",
                style = MaterialTheme.typography.titleLarge,
                color = tokens.textPrimary
            )
            CategoryPillRow(
                categories = types,
                selected = selectedType,
                onSelect = { selectedType = it },
                contentPadding = PaddingValues(0.dp)
            )
            if (selectedType == "时间段") {
                CategoryPillRow(
                    categories = listOf("白天 08:00-22:00", "办公 08:30-19:00", "夜间 22:30-07:00"),
                    selected = "",
                    onSelect = { preset ->
                        val range = preset.substringAfter(' ').split('-')
                        if (range.size == 2) {
                            startTime = range[0]
                            endTime = range[1]
                        }
                    },
                    contentPadding = PaddingValues(0.dp)
                )
                AppleInlineInput("开始时间", startTime, "HH:mm，如 08:00") { startTime = it }
                HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                AppleInlineInput("结束时间", endTime, "HH:mm，支持跨午夜如 07:00") { endTime = it }
            } else {
                CategoryPillRow(
                    categories = listOf("仅屏幕解锁时生效", "仅锁屏时生效"),
                    selected = if (mustBeUnlocked) "仅屏幕解锁时生效" else "仅锁屏时生效",
                    onSelect = { mustBeUnlocked = (it == "仅屏幕解锁时生效") },
                    contentPadding = PaddingValues(0.dp)
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Surface(
                    onClick = {
                        val built: ConstraintConfig = if (selectedType == "屏幕状态") {
                            ConstraintConfig.ScreenState(mustBeUnlocked = mustBeUnlocked)
                        } else {
                            ConstraintConfig.TimeRange(
                                start = normalizeHhMm(startTime, "08:00"),
                                end = normalizeHhMm(endTime, "22:00")
                            )
                        }
                        onConfirm(built)
                    },
                    shape = CircleShape,
                    color = tokens.accent
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Text("确定", style = MaterialTheme.typography.labelLarge, color = Color.White)
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

private fun normalizeHhMm(raw: String, fallback: String): String {
    val parts = raw.trim().replace('：', ':').split(':')
    if (parts.size != 2) return fallback
    val h = parts[0].trim().toIntOrNull() ?: return fallback
    val m = parts[1].trim().toIntOrNull() ?: return fallback
    if (h !in 0..23 || m !in 0..59) return fallback
    return "%02d:%02d".format(h, m)
}

/** 一键插入变量胶囊条：点选即可插入上一步结果 / 剪贴板 / 分享文本或前序步骤变量，无需手打 {{}} */
@Composable
private fun VariableInsertBar(
    variables: List<Pair<String, String>>,
    onInsert: (String) -> Unit
) {
    val tokens = LocalLeapTokens.current
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(variables) { (label, token) ->
            Surface(
                onClick = { onInsert(token) },
                shape = RoundedCornerShape(8.dp),
                color = tokens.accentSoft
            ) {
                Text(
                    text = "+ $label",
                    style = MaterialTheme.typography.labelMedium,
                    color = tokens.accent,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
private fun AppleInlineInput(
    label: String,
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit
) {
    val tokens = LocalLeapTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = tokens.textPrimary,
            modifier = Modifier.width(84.dp)
        )
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(placeholder, style = MaterialTheme.typography.bodyMedium, color = tokens.textMuted)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = tokens.textPrimary),
                cursorBrush = SolidColor(tokens.accent),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

private fun collectAvailableVariables(
    actions: List<ActionStep>,
    currentStepId: String
): List<Pair<String, String>> {
    val list = mutableListOf(
        "上一步结果" to "{{last_output}}",
        "剪贴板" to "{{clipboard}}",
        "分享文本" to "{{shared_text}}"
    )
    for (step in actions) {
        if (step.id == currentStepId) break
        when (step) {
            is ActionStep.PromptInput -> list += "输入：${step.title.take(6)}" to "{{${step.saveToVar}}}"
            is ActionStep.ChooseOption -> list += "选择：${step.title.take(6)}" to "{{${step.saveToVar}}}"
            is ActionStep.GetDeviceInfo -> list += "设备状态" to "{{${step.saveToVar}}}"
            is ActionStep.TextTransform -> list += "处理文本" to "{{${step.saveToVar}}}"
            is ActionStep.MathEval -> list += "计算结果" to "{{${step.saveToVar}}}"
            is ActionStep.ReadValue -> list += "读取：${step.key}" to "{{${step.saveToVar}}}"
            is ActionStep.HttpRequest -> list += "接口返回" to "{{${step.saveToVar}}}"
            else -> Unit
        }
    }
    return list.distinctBy { it.second }
}

private fun isDefaultWorkflowName(name: String): Boolean {
    val t = name.trim()
    return t.isEmpty() || t == "新建快捷指令" || t == "未命名指令" || t == "新建自动规则"
}

private fun sanitizeVarName(raw: String): String =
    raw.filter { ch ->
        ch in 'a'..'z' || ch in 'A'..'Z' || ch in '0'..'9' || ch == '_' || ch == '.' || ch == '-'
    }
