package com.leapflow.app.feature.editor

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.leapflow.app.core.data.LeapFlowStore
import com.leapflow.app.core.designsystem.components.LightCard
import com.leapflow.app.core.designsystem.theme.CardPalette
import com.leapflow.app.core.designsystem.theme.LocalLeapTokens
import com.leapflow.app.core.model.ActionStep
import com.leapflow.app.core.model.Workflow
import com.leapflow.app.core.model.WorkflowIcon
import androidx.compose.ui.platform.LocalContext
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkflowEditorScreen(
    initialWorkflow: Workflow,
    onBack: () -> Unit,
    onSave: (Workflow) -> Unit,
    onRun: (Workflow) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalLeapTokens.current
    val context = LocalContext.current

    var name by remember(initialWorkflow.id) { mutableStateOf(initialWorkflow.name) }
    var subtitle by remember(initialWorkflow.id) { mutableStateOf(initialWorkflow.subtitle) }
    var category by remember(initialWorkflow.id) { mutableStateOf(initialWorkflow.category) }
    var iconKey by remember(initialWorkflow.id) { mutableStateOf(initialWorkflow.iconKey) }
    var colorKey by remember(initialWorkflow.id) { mutableStateOf(initialWorkflow.colorKey) }
    var showInQuickSheet by remember(initialWorkflow.id) { mutableStateOf(initialWorkflow.showInQuickSheet) }
    var actions by remember(initialWorkflow.id) { mutableStateOf(initialWorkflow.actions) }
    var showActionPicker by remember { mutableStateOf(false) }
    var editingStep by remember { mutableStateOf<ActionStep?>(null) }
    var runningStepIndex by remember { mutableIntStateOf(-1) }

    val palette = CardPalette.fromKey(colorKey)
    val icon = WorkflowIcon.fromKey(iconKey)

    fun buildCurrent(): Workflow = initialWorkflow.copy(
        name = name.ifBlank { "未命名指令" },
        subtitle = subtitle,
        category = category,
        iconKey = iconKey,
        colorKey = colorKey,
        showInQuickSheet = showInQuickSheet,
        actions = actions
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // iOS 极简导航栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "返回",
                    tint = tokens.accent
                )
            }
            Text(
                text = "编辑指令",
                style = MaterialTheme.typography.titleLarge,
                color = tokens.textPrimary
            )
            Surface(
                onClick = { onSave(buildCurrent()) },
                shape = CircleShape,
                color = Color.Transparent
            ) {
                Text(
                    text = "完成",
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.accent,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Apple 极简纯白概览卡（告别彩色背景横幅）
            item {
                LightCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(palette.badgeBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon.vector,
                                contentDescription = null,
                                tint = palette.tint,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = name.ifBlank { "未命名指令" },
                                style = MaterialTheme.typography.headlineMedium,
                                color = tokens.textPrimary
                            )
                            Text(
                                text = subtitle.ifBlank { "$category · ${actions.size} 个步骤" },
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary
                            )
                        }
                    }
                }
            }

            // iOS 分组表单卡片
            item {
                LightCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                        AppleFormInputRow(
                            label = "名称",
                            value = name,
                            placeholder = "例如：一键回家导航",
                            onValueChange = { name = it }
                        )
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = tokens.border,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                        AppleFormInputRow(
                            label = "说明",
                            value = subtitle,
                            placeholder = "简短副标题（可选）",
                            onValueChange = { subtitle = it }
                        )
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = tokens.border,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )

                        Text(
                            text = "图标点缀色",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(CardPalette.entries) { item ->
                                val selected = item.key == colorKey
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(item.tint)
                                        .border(
                                            width = if (selected) 2.5.dp else 0.dp,
                                            color = if (selected) tokens.border else Color.Transparent,
                                            shape = CircleShape
                                        )
                                        .clickable { colorKey = item.key },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = tokens.border,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )

                        Text(
                            text = "图标",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(WorkflowIcon.entries) { item ->
                                val selected = item.key == iconKey
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (selected) tokens.textPrimary else tokens.surfaceMuted
                                        )
                                        .clickable { iconKey = item.key },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = item.vector,
                                        contentDescription = item.label,
                                        tint = if (selected) Color.White else tokens.textSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = tokens.border,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "固定到侧键面板",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = tokens.textPrimary
                                )
                                Text(
                                    text = "按下物理侧键时直接展示",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary
                                )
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
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "动作步骤（${actions.size}）",
                        style = MaterialTheme.typography.titleLarge,
                        color = tokens.textPrimary
                    )
                    Text(
                        text = "按顺序执行",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary
                    )
                }
            }

            itemsIndexed(actions, key = { _, step -> step.id }) { index, step ->
                val isRunning = index == runningStepIndex
                val borderColor by animateColorAsState(
                    targetValue = if (isRunning) tokens.accent else tokens.border,
                    label = "stepBorder"
                )

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(
                        onClick = { editingStep = step },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = tokens.card,
                        border = BorderStroke(if (isRunning) 1.5.dp else 0.5.dp, borderColor),
                        shadowElevation = 0.5.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(if (isRunning) tokens.accent else tokens.surfaceMuted),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${index + 1}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isRunning) Color.White else tokens.textSecondary
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = step.tag(),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = tokens.accent
                                    )
                                    Text(
                                        text = step.title(),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = tokens.textPrimary
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = step.detail(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary,
                                    maxLines = 2
                                )
                            }

                            Row {
                                IconButton(
                                    onClick = {
                                        if (index > 0) {
                                            val list = actions.toMutableList()
                                            val item = list.removeAt(index)
                                            list.add(index - 1, item)
                                            actions = list
                                        }
                                    },
                                    enabled = index > 0,
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowUp,
                                        contentDescription = "上移",
                                        tint = if (index > 0) tokens.textSecondary else tokens.textMuted.copy(alpha = 0.35f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (index < actions.lastIndex) {
                                            val list = actions.toMutableList()
                                            val item = list.removeAt(index)
                                            list.add(index + 1, item)
                                            actions = list
                                        }
                                    },
                                    enabled = index < actions.lastIndex,
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = "下移",
                                        tint = if (index < actions.lastIndex) tokens.textSecondary else tokens.textMuted.copy(alpha = 0.35f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { actions = actions.filterNot { it.id == step.id } },
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = "删除步骤",
                                        tint = tokens.textMuted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (index < actions.lastIndex) {
                        Box(
                            modifier = Modifier
                                .padding(vertical = 2.dp)
                                .width(1.dp)
                                .height(12.dp)
                                .background(tokens.grabber)
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }

        Surface(
            color = tokens.glassPanel,
            border = BorderStroke(0.5.dp, tokens.border)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    onClick = { showActionPicker = true },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    color = tokens.surfaceMuted
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = tokens.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "添加动作",
                            style = MaterialTheme.typography.labelLarge,
                            color = tokens.textPrimary
                        )
                    }
                }

                Surface(
                    onClick = {
                        val wf = buildCurrent()
                        onRun(wf)
                        LeapFlowStore.launchWorkflow(
                            context = context,
                            workflow = wf,
                            source = "编辑器试运行",
                            showToastOnResult = true,
                            onStepStart = { idx, _ -> runningStepIndex = idx },
                            onComplete = { runningStepIndex = -1 }
                        )
                    },
                    modifier = Modifier.weight(0.8f),
                    shape = RoundedCornerShape(14.dp),
                    color = tokens.textPrimary
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "试运行",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }

    if (showActionPicker) {
        ModalBottomSheet(
            onDismissRequest = { showActionPicker = false },
            containerColor = tokens.card,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            val catalog = remember { buildActionCatalog() }
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Text(
                        text = "添加动作",
                        style = MaterialTheme.typography.titleLarge,
                        color = tokens.textPrimary
                    )
                    Text(
                        text = "深链直达、无障碍触控、系统控制与网络请求",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }
                items(catalog) { candidate ->
                    val preview = candidate()
                    Surface(
                        onClick = {
                            actions = actions + candidate()
                            showActionPicker = false
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = tokens.surfaceMuted,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = preview.tag(),
                                style = MaterialTheme.typography.labelMedium,
                                color = tokens.accent,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.width(44.dp)
                            )
                            Column {
                                Text(
                                    text = preview.title(),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = tokens.textPrimary
                                )
                                Text(
                                    text = preview.detail(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // 单步参数可视化编辑 BottomSheet
    val currentStep = editingStep
    if (currentStep != null) {
        StepConfigBottomSheet(
            step = currentStep,
            onDismiss = { editingStep = null },
            onSave = { updated ->
                actions = actions.map { if (it.id == updated.id) updated else it }
                editingStep = null
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StepConfigBottomSheet(
    step: ActionStep,
    onDismiss: () -> Unit,
    onSave: (ActionStep) -> Unit
) {
    val tokens = LocalLeapTokens.current
    var continueOnError by remember(step.id) { mutableStateOf(step.continueOnError) }

    var field1 by remember(step.id) {
        mutableStateOf(
            when (step) {
                is ActionStep.OpenApp -> step.appName
                is ActionStep.OpenUri -> step.label
                is ActionStep.Delay -> step.millis.toString()
                is ActionStep.UiWaitAndClick -> step.targetText
                is ActionStep.UiGesture -> step.gestureLabel
                is ActionStep.SetBrightness -> step.percent.toString()
                is ActionStep.SetVolume -> step.streamLabel
                is ActionStep.SetDnd -> if (step.enabled) "开启" else "关闭"
                is ActionStep.ToggleFlashlight -> "TOGGLE"
                is ActionStep.HttpRequest -> step.url
                is ActionStep.ShowMessage -> step.title
            }
        )
    }
    var field2 by remember(step.id) {
        mutableStateOf(
            when (step) {
                is ActionStep.OpenApp -> step.packageName
                is ActionStep.OpenUri -> step.uri
                is ActionStep.UiWaitAndClick -> step.timeoutMs.toString()
                is ActionStep.SetVolume -> step.percent.toString()
                is ActionStep.HttpRequest -> step.bodyTemplate
                is ActionStep.ShowMessage -> step.messageTemplate
                else -> ""
            }
        )
    }
    var field3 by remember(step.id) {
        mutableStateOf(
            when (step) {
                is ActionStep.HttpRequest -> step.jsonExtractPath
                else -> ""
            }
        )
    }
    var dndEnabled by remember(step.id) {
        mutableStateOf((step as? ActionStep.SetDnd)?.enabled ?: true)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = tokens.card,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "配置参数 · ${step.tag()}",
                style = MaterialTheme.typography.titleLarge,
                color = tokens.textPrimary
            )

            when (step) {
                is ActionStep.OpenApp -> {
                    AppleFormInputRow("应用名", field1, "例如：微信") { field1 = it }
                    HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                    AppleFormInputRow("包名", field2, "例如：com.tencent.mm") { field2 = it }
                }

                is ActionStep.OpenUri -> {
                    AppleFormInputRow("名称", field1, "例如：百度回家") { field1 = it }
                    HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                    AppleFormInputRow("URI", field2, "baidumap://...") { field2 = it }
                }

                is ActionStep.Delay -> {
                    AppleFormInputRow("毫秒", field1, "例如：600") { field1 = it }
                }

                is ActionStep.UiWaitAndClick -> {
                    AppleFormInputRow("文字", field1, "例如：羊城通") { field1 = it }
                    HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                    AppleFormInputRow("超时", field2, "毫秒，例如 4500") { field2 = it }
                }

                is ActionStep.UiGesture -> {
                    AppleFormInputRow("说明", field1, "例如：下拉打开小程序栏") { field1 = it }
                }

                is ActionStep.SetBrightness -> {
                    AppleFormInputRow("亮度%", field1, "1 到 100") { field1 = it }
                }

                is ActionStep.SetVolume -> {
                    AppleFormInputRow("通道", field1, "媒体 / 铃声 / 闹钟") { field1 = it }
                    HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                    AppleFormInputRow("音量%", field2, "0 到 100") { field2 = it }
                }

                is ActionStep.SetDnd -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("开启勿扰模式", style = MaterialTheme.typography.bodyMedium, color = tokens.textPrimary)
                        Switch(
                            checked = dndEnabled,
                            onCheckedChange = { dndEnabled = it },
                            colors = SwitchDefaults.colors(checkedTrackColor = tokens.success, checkedThumbColor = Color.White)
                        )
                    }
                }

                is ActionStep.ToggleFlashlight -> {
                    Text("每次触发自动在「开 / 关」之间切换后置闪光灯。", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                }

                is ActionStep.HttpRequest -> {
                    AppleFormInputRow("URL", field1, "https://...") { field1 = it }
                    HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                    AppleFormInputRow("Body", field2, "{\"text\":\"{{clipboard}}\"}") { field2 = it }
                    HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                    AppleFormInputRow("提取", field3, "JSONPath 如 data.reply") { field3 = it }
                }

                is ActionStep.ShowMessage -> {
                    AppleFormInputRow("标题", field1, "弹窗标题") { field1 = it }
                    HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                    AppleFormInputRow("内容", field2, "支持 {{last_output}}") { field2 = it }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = tokens.border)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "此步失败时继续执行后续步骤",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary
                )
                Switch(
                    checked = continueOnError,
                    onCheckedChange = { continueOnError = it },
                    colors = SwitchDefaults.colors(checkedTrackColor = tokens.success, checkedThumbColor = Color.White)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Surface(
                    onClick = {
                        val updated: ActionStep = when (step) {
                            is ActionStep.OpenApp -> step.copy(
                                appName = field1.ifBlank { step.appName },
                                packageName = field2.ifBlank { step.packageName },
                                continueOnError = continueOnError
                            )
                            is ActionStep.OpenUri -> step.copy(
                                label = field1.ifBlank { step.label },
                                uri = field2.ifBlank { step.uri },
                                continueOnError = continueOnError
                            )
                            is ActionStep.Delay -> step.copy(
                                millis = field1.toLongOrNull()?.coerceIn(50L, 60000L) ?: step.millis,
                                continueOnError = continueOnError
                            )
                            is ActionStep.UiWaitAndClick -> step.copy(
                                targetText = field1.ifBlank { step.targetText },
                                timeoutMs = field2.toLongOrNull()?.coerceIn(500L, 30000L) ?: step.timeoutMs,
                                continueOnError = continueOnError
                            )
                            is ActionStep.UiGesture -> step.copy(
                                gestureLabel = field1.ifBlank { step.gestureLabel },
                                continueOnError = continueOnError
                            )
                            is ActionStep.SetBrightness -> step.copy(
                                percent = field1.toIntOrNull()?.coerceIn(1, 100) ?: step.percent,
                                continueOnError = continueOnError
                            )
                            is ActionStep.SetVolume -> step.copy(
                                streamLabel = field1.ifBlank { step.streamLabel },
                                percent = field2.toIntOrNull()?.coerceIn(0, 100) ?: step.percent,
                                continueOnError = continueOnError
                            )
                            is ActionStep.SetDnd -> step.copy(
                                enabled = dndEnabled,
                                continueOnError = continueOnError
                            )
                            is ActionStep.ToggleFlashlight -> step.copy(continueOnError = continueOnError)
                            is ActionStep.HttpRequest -> step.copy(
                                url = field1.ifBlank { step.url },
                                bodyTemplate = field2,
                                jsonExtractPath = field3,
                                continueOnError = continueOnError
                            )
                            is ActionStep.ShowMessage -> step.copy(
                                title = field1.ifBlank { step.title },
                                messageTemplate = field2,
                                continueOnError = continueOnError
                            )
                        }
                        onSave(updated)
                    },
                    shape = CircleShape,
                    color = tokens.accent
                ) {
                    Text(
                        text = "应用修改",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}

@Composable
private fun AppleFormInputRow(
    label: String,
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit
) {
    val tokens = LocalLeapTokens.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.textSecondary,
            modifier = Modifier.width(52.dp)
        )
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.textMuted
                )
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

private fun buildActionCatalog(): List<() -> ActionStep> {
    fun uid() = "step_${UUID.randomUUID().toString().take(8)}"
    return listOf(
        {
            ActionStep.OpenUri(
                id = uid(),
                label = "百度地图回家导航",
                uri = "baidumap://map/direction?destination=name:家&mode=driving&src=com.leapflow.app"
            )
        },
        {
            ActionStep.OpenUri(
                id = uid(),
                label = "支付宝乘车码",
                uri = "alipays://platformapi/startapp?appId=200011235"
            )
        },
        { ActionStep.OpenApp(id = uid(), appName = "微信", packageName = "com.tencent.mm") },
        { ActionStep.UiGesture(id = uid(), gestureLabel = "下拉打开微信小程序栏", 0.5f, 0.28f, 0.5f, 0.78f) },
        { ActionStep.UiWaitAndClick(id = uid(), targetText = "羊城通", timeoutMs = 4000L) },
        { ActionStep.SetBrightness(id = uid(), percent = 95) },
        { ActionStep.SetVolume(id = uid(), streamLabel = "媒体", percent = 0) },
        { ActionStep.SetDnd(id = uid(), enabled = true) },
        { ActionStep.ToggleFlashlight(id = uid()) },
        { ActionStep.Delay(id = uid(), millis = 500L) },
        {
            ActionStep.HttpRequest(
                id = uid(),
                label = "调用 Webhook / AI API",
                method = "POST",
                url = "https://api.example.com/v1/hook",
                saveToVar = "result"
            )
        },
        { ActionStep.ShowMessage(id = uid(), title = "执行结果", messageTemplate = "{{result}}") }
    )
}
