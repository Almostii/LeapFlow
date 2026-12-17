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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.leapflow.app.core.designsystem.components.LightCard
import com.leapflow.app.core.designsystem.theme.CardPalette
import com.leapflow.app.core.designsystem.theme.LocalLeapTokens
import com.leapflow.app.core.model.ActionStep
import com.leapflow.app.core.model.Workflow
import com.leapflow.app.core.model.WorkflowIcon
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
    val scope = rememberCoroutineScope()

    var name by remember(initialWorkflow.id) { mutableStateOf(initialWorkflow.name) }
    var subtitle by remember(initialWorkflow.id) { mutableStateOf(initialWorkflow.subtitle) }
    var category by remember(initialWorkflow.id) { mutableStateOf(initialWorkflow.category) }
    var iconKey by remember(initialWorkflow.id) { mutableStateOf(initialWorkflow.iconKey) }
    var colorKey by remember(initialWorkflow.id) { mutableStateOf(initialWorkflow.colorKey) }
    var showInQuickSheet by remember(initialWorkflow.id) { mutableStateOf(initialWorkflow.showInQuickSheet) }
    var actions by remember(initialWorkflow.id) { mutableStateOf(initialWorkflow.actions) }
    var showActionPicker by remember { mutableStateOf(false) }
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
            .background(tokens.canvas)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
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
                    tint = tokens.textPrimary
                )
            }
            Text(
                text = "动作流编排器",
                style = MaterialTheme.typography.titleLarge,
                color = tokens.textPrimary
            )
            Surface(
                onClick = { onSave(buildCurrent()) },
                shape = CircleShape,
                color = tokens.accent,
                shadowElevation = 3.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "保存",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 实时渐变头卡预览
            item {
                val shape = RoundedCornerShape(24.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(10.dp, shape, ambientColor = palette.end.copy(alpha = 0.22f))
                        .clip(shape)
                        .background(Brush.linearGradient(listOf(palette.start, palette.end)))
                        .border(1.dp, Color.White.copy(alpha = 0.28f), shape)
                        .padding(18.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White.copy(alpha = 0.24f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon.vector,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = name.ifBlank { "未命名指令" },
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White
                            )
                            Text(
                                text = subtitle.ifBlank { "$category · ${actions.size} 个积木步骤" },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.88f)
                            )
                        }
                    }
                }
            }

            // 基础信息配置卡片
            item {
                LightCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text("指令名称") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = tokens.accent,
                                unfocusedBorderColor = tokens.border
                            )
                        )
                        OutlinedTextField(
                            value = subtitle,
                            onValueChange = { subtitle = it },
                            label = { Text("副标题说明（可选）") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = tokens.accent,
                                unfocusedBorderColor = tokens.border
                            )
                        )

                        Text(
                            text = "卡片配色",
                            style = MaterialTheme.typography.labelLarge,
                            color = tokens.textSecondary
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(CardPalette.entries) { item ->
                                val selected = item.key == colorKey
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Brush.linearGradient(listOf(item.start, item.end)))
                                        .border(
                                            width = if (selected) 2.5.dp else 1.dp,
                                            color = if (selected) tokens.textPrimary else Color.White,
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
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            text = "图标",
                            style = MaterialTheme.typography.labelLarge,
                            color = tokens.textSecondary
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(WorkflowIcon.entries) { item ->
                                val selected = item.key == iconKey
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (selected) tokens.accent else tokens.surfaceMuted
                                        )
                                        .clickable { iconKey = item.key },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = item.vector,
                                        contentDescription = item.label,
                                        tint = if (selected) Color.White else tokens.textSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "显示在侧键白色面板",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = tokens.textPrimary
                                )
                                Text(
                                    text = "按下物理侧键时可直接点选触发",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary
                                )
                            }
                            Switch(
                                checked = showInQuickSheet,
                                onCheckedChange = { showInQuickSheet = it },
                                colors = SwitchDefaults.colors(
                                    checkedTrackColor = tokens.accent,
                                    checkedThumbColor = Color.White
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
                        text = "动作积木流（${actions.size} 步）",
                        style = MaterialTheme.typography.titleLarge,
                        color = tokens.textPrimary
                    )
                    Text(
                        text = "自上而下顺序执行",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textMuted
                    )
                }
            }

            itemsIndexed(actions, key = { _, step -> step.id }) { index, step ->
                val isRunning = index == runningStepIndex
                val borderColor by animateColorAsState(
                    targetValue = if (isRunning) tokens.success else tokens.border,
                    label = "stepBorder"
                )

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = tokens.card,
                        border = BorderStroke(if (isRunning) 1.8.dp else 1.dp, borderColor),
                        shadowElevation = if (isRunning) 4.dp else 1.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isRunning) tokens.success else palette.tint.copy(alpha = 0.14f)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${index + 1}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isRunning) Color.White else palette.tint
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(tokens.accentSoft)
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = step.tag(),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = tokens.accent
                                        )
                                    }
                                    Text(
                                        text = step.title(),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = tokens.textPrimary
                                    )
                                }
                                Spacer(modifier = Modifier.height(3.dp))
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
                                    modifier = Modifier.size(28.dp)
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
                                    modifier = Modifier.size(28.dp)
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
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = "删除步骤",
                                        tint = tokens.danger.copy(alpha = 0.85f),
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (index < actions.lastIndex) {
                        Box(
                            modifier = Modifier
                                .padding(vertical = 2.dp)
                                .width(2.dp)
                                .height(12.dp)
                                .background(tokens.border)
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }

        Surface(
            color = tokens.card,
            border = BorderStroke(1.dp, tokens.border),
            shadowElevation = 6.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    onClick = { showActionPicker = true },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    color = tokens.surfaceMuted,
                    border = BorderStroke(1.dp, tokens.border)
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
                            text = "添加动作积木",
                            style = MaterialTheme.typography.labelLarge,
                            color = tokens.textPrimary
                        )
                    }
                }

                Surface(
                    onClick = {
                        val wf = buildCurrent()
                        scope.launch {
                            for (i in wf.actions.indices) {
                                runningStepIndex = i
                                delay(240L)
                            }
                            runningStepIndex = -1
                            onRun(wf)
                        }
                    },
                    modifier = Modifier.weight(0.85f),
                    shape = RoundedCornerShape(16.dp),
                    color = tokens.accent,
                    shadowElevation = 3.dp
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
                        Spacer(modifier = Modifier.width(6.dp))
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
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            val catalog = remember { buildActionCatalog() }
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Text(
                        text = "选择动作积木",
                        style = MaterialTheme.typography.titleLarge,
                        color = tokens.textPrimary
                    )
                    Text(
                        text = "涵盖深链直达、无障碍自动化、系统控制与网络接口",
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
                        shape = RoundedCornerShape(16.dp),
                        color = tokens.surfaceMuted,
                        border = BorderStroke(1.dp, tokens.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(tokens.accentSoft)
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = preview.tag(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.accent,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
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
