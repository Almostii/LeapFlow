package com.leapflow.app.feature.editor

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.leapflow.app.core.data.LeapFlowStore
import com.leapflow.app.core.designsystem.components.CategoryPillRow
import com.leapflow.app.core.designsystem.components.LightCard
import com.leapflow.app.core.designsystem.theme.CardPalette
import com.leapflow.app.core.designsystem.theme.LocalLeapTokens
import com.leapflow.app.core.engine.OfficialShortcutHelper
import com.leapflow.app.core.engine.OfficialShortcutProvider
import com.leapflow.app.core.model.ActionStep
import com.leapflow.app.core.model.ConstraintConfig
import com.leapflow.app.core.model.TriggerConfig
import com.leapflow.app.core.model.Workflow
import com.leapflow.app.core.model.WorkflowIcon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
    var triggers by remember(initialWorkflow.id) { mutableStateOf(initialWorkflow.triggers) }
    var constraints by remember(initialWorkflow.id) { mutableStateOf(initialWorkflow.constraints) }
    var actions by remember(initialWorkflow.id) { mutableStateOf(initialWorkflow.actions) }
    var showActionPicker by remember { mutableStateOf(false) }
    var showAppPicker by remember { mutableStateOf(false) }
    var showDeepScanner by remember { mutableStateOf(false) }
    var showOfficialShortcutPicker by remember { mutableStateOf(false) }
    var showTriggerPicker by remember { mutableStateOf(false) }
    var editingStep by remember { mutableStateOf<ActionStep?>(null) }
    var runningStepIndex by remember { mutableIntStateOf(-1) }

    // 复用 KeyMapper (GPL-3.0) 官方 ACTION_CREATE_SHORTCUT 结果回调
    val shortcutResultLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            val targetIntent = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    data.getParcelableExtra(Intent.EXTRA_SHORTCUT_INTENT, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    val legacyIntent = data.getParcelableExtra<Intent>(Intent.EXTRA_SHORTCUT_INTENT)
                    legacyIntent
                }
            }.getOrNull()
            val label = data.getStringExtra(Intent.EXTRA_SHORTCUT_NAME)
                ?.takeIf { it.isNotBlank() } ?: "官方快捷方式"
            if (targetIntent != null) {
                actions = actions + ActionStep.AppShortcut(
                    id = "step_${UUID.randomUUID().toString().take(8)}",
                    label = label,
                    intentUri = targetIntent.toUri(Intent.URI_INTENT_SCHEME)
                )
                Toast.makeText(context, "已添加官方快捷方式「$label」", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "未获取到该应用返回的快捷方式", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val palette = CardPalette.fromKey(colorKey)
    val icon = WorkflowIcon.fromKey(iconKey)

    fun buildCurrent(): Workflow = initialWorkflow.copy(
        name = name.ifBlank { "未命名指令" },
        subtitle = subtitle,
        category = category,
        iconKey = iconKey,
        colorKey = colorKey,
        showInQuickSheet = showInQuickSheet,
        triggers = triggers,
        constraints = constraints,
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
                            placeholder = "例如：百度地图导航",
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

            // 自动触发条件区（为空则为纯手动侧键指令；添加触发器后即归入「自动化」）
            item {
                LightCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "自动触发条件（${triggers.size}）",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = tokens.textPrimary
                                )
                                Text(
                                    text = if (triggers.isEmpty()) "未配置触发器 · 仅手动/侧键运行" else "开启「全自动守护形态」后自动生效",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary
                                )
                            }
                            Surface(
                                onClick = { showTriggerPicker = true },
                                shape = CircleShape,
                                color = tokens.accentSoft
                            ) {
                                Text(
                                    text = "+ 添加触发",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.accent,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }

                        triggers.forEachIndexed { idx, trig ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(tokens.surfaceMuted)
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "当 ${trig.summary()}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { triggers = triggers.filterIndexed { i, _ -> i != idx } },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = "删除触发器",
                                        tint = tokens.textMuted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        constraints.forEachIndexed { idx, c ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(tokens.surfaceMuted)
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "且 ${c.summary()}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { constraints = constraints.filterIndexed { i, _ -> i != idx } },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = "删除条件",
                                        tint = tokens.textMuted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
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
            val pickerCategories = remember {
                listOf("全部", "应用导航", "微信支付", "无障碍", "系统硬件", "剪贴板网络", "流程提示")
            }
            var selectedPickerCat by remember { mutableStateOf("全部") }
            val visibleCatalog = remember(catalog, selectedPickerCat) {
                if (selectedPickerCat == "全部") catalog else catalog.filter { it.category == selectedPickerCat }
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                    Text(
                        text = "动作积木库",
                        style = MaterialTheme.typography.titleLarge,
                        color = tokens.textPrimary
                    )
                    Text(
                        text = "按分类挑选，添加后点击步骤可自由修改参数",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                CategoryPillRow(
                    categories = pickerCategories,
                    selected = selectedPickerCat,
                    onSelect = { selectedPickerCat = it },
                    contentPadding = PaddingValues(horizontal = 20.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (selectedPickerCat == "全部" || selectedPickerCat == "应用导航") {
                        item {
                            Surface(
                                onClick = {
                                    showActionPicker = false
                                    showOfficialShortcutPicker = true
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = tokens.accentSoft,
                                border = BorderStroke(0.8.dp, tokens.accent.copy(alpha = 0.34f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Bolt,
                                        contentDescription = null,
                                        tint = tokens.accent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = "应用官方快捷方式（原生中文选择器）",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = tokens.accent
                                        )
                                        Text(
                                            text = "直接调用系统设置/联系人/文档扫描等官方快捷方式",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = tokens.textSecondary
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            Surface(
                                onClick = {
                                    showActionPicker = false
                                    showDeepScanner = true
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
                                    Icon(
                                        imageVector = Icons.Rounded.Explore,
                                        contentDescription = null,
                                        tint = tokens.textPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = "应用直达扫描（0 模拟点击）",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = tokens.textPrimary
                                        )
                                        Text(
                                            text = "自动过滤垃圾接口，中文识别并当场试跳",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = tokens.textSecondary
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            Surface(
                                onClick = {
                                    showActionPicker = false
                                    showAppPicker = true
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
                                    Icon(
                                        imageVector = Icons.Rounded.Apps,
                                        contentDescription = null,
                                        tint = tokens.textPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = "打开任意已安装应用（从手机列表选择）",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = tokens.textPrimary
                                        )
                                        Text(
                                            text = "搜索并点选本机已装 App，无需手输包名",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = tokens.textSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    items(visibleCatalog, key = { it.id }) { item ->
                        val preview = item.factory()
                        Surface(
                            onClick = {
                                actions = actions + item.factory()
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
                                    modifier = Modifier.width(48.dp)
                                )
                                Column {
                                    Text(
                                        text = item.displayTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = tokens.textPrimary
                                    )
                                    Text(
                                        text = item.displayDesc,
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

    // 手机已安装应用搜索选择器
    if (showAppPicker) {
        InstalledAppPickerSheet(
            onDismiss = { showAppPicker = false },
            onSelectApp = { appLabel, pkg ->
                actions = actions + ActionStep.OpenApp(
                    id = "step_${UUID.randomUUID().toString().take(8)}",
                    appName = appLabel,
                    packageName = pkg
                )
                showAppPicker = false
            }
        )
    }

    // 已装 App 深层入口扫描器（自动中文翻译 + 官方精选协议）
    if (showDeepScanner) {
        DeepEntryScannerSheet(
            onDismiss = { showDeepScanner = false },
            onSelectAction = { _, step ->
                actions = actions + step
                showDeepScanner = false
            }
        )
    }

    // 官方应用快捷方式列表选择器（ACTION_CREATE_SHORTCUT）
    if (showOfficialShortcutPicker) {
        val providers by produceState<List<OfficialShortcutProvider>?>(initialValue = null) {
            value = withContext(Dispatchers.IO) {
                OfficialShortcutHelper.listShortcutProviders(context)
            }
        }
        ModalBottomSheet(
            onDismissRequest = { showOfficialShortcutPicker = false },
            containerColor = tokens.card,
            shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
        ) {
            val list = providers
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 30.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Text("应用官方快捷方式（${list?.size ?: 0}）", style = MaterialTheme.typography.titleLarge, color = tokens.textPrimary)
                    Text("点选后直接进入该应用自己的官方界面挑选快捷功能", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                    Spacer(modifier = Modifier.height(6.dp))
                }
                when {
                    list == null -> item {
                        Text(
                            text = "正在扫描已安装应用…",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary
                        )
                    }

                    list.isEmpty() -> item {
                        Text(
                            text = "未发现提供官方快捷方式的应用",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary
                        )
                    }

                    else -> items(list, key = { "${it.packageName}/${it.activityName}" }) { provider ->
                        Surface(
                            onClick = {
                                showOfficialShortcutPicker = false
                                runCatching {
                                    shortcutResultLauncher.launch(OfficialShortcutHelper.buildPickerIntent(provider))
                                }.onFailure {
                                    Toast.makeText(context, "无法拉起该快捷方式选择器", Toast.LENGTH_SHORT).show()
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = tokens.surfaceMuted,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)) {
                                Text(
                                    text = "${provider.appLabel} · ${provider.label}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = tokens.textPrimary
                                )
                                Text(
                                    text = provider.packageName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // 触发器快速添加 BottomSheet
    if (showTriggerPicker) {
        TriggerPickerBottomSheet(
            onDismiss = { showTriggerPicker = false },
            onAddTrigger = { trig ->
                triggers = triggers + trig
                showTriggerPicker = false
            },
            onAddConstraint = { c ->
                constraints = constraints + c
                showTriggerPicker = false
            }
        )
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
private fun TriggerPickerBottomSheet(
    onDismiss: () -> Unit,
    onAddTrigger: (TriggerConfig) -> Unit,
    onAddConstraint: (ConstraintConfig) -> Unit
) {
    val tokens = LocalLeapTokens.current
    var btName by remember { mutableStateOf("My Car Audio") }
    var wifiSsid by remember { mutableStateOf("Office-WiFi") }
    var scheduleTime by remember { mutableStateOf("08:30") }
    var notifyKeyword by remember { mutableStateOf("取件码") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = tokens.card,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Text("添加自动触发条件", style = MaterialTheme.typography.titleLarge, color = tokens.textPrimary)
                Text("支持蓝牙、Wi-Fi、定时、充电、通知关键词与时间段约束", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
            }
            item {
                TriggerQuickRow("蓝牙连接", "设备名", btName, { btName = it }) {
                    onAddTrigger(TriggerConfig.Bluetooth(btName.ifBlank { "*" }, onConnect = true))
                }
            }
            item {
                TriggerQuickRow("Wi-Fi 连接", "SSID", wifiSsid, { wifiSsid = it }) {
                    onAddTrigger(TriggerConfig.Wifi(wifiSsid.ifBlank { "*" }, onConnect = true))
                }
            }
            item {
                TriggerQuickRow("每日定时", "HH:mm", scheduleTime, { scheduleTime = it }) {
                    onAddTrigger(TriggerConfig.Schedule(scheduleTime.ifBlank { "08:30" }, "每天"))
                }
            }
            item {
                TriggerQuickRow("通知关键词", "关键词", notifyKeyword, { notifyKeyword = it }) {
                    onAddTrigger(TriggerConfig.Notification("任意", notifyKeyword.ifBlank { "取件码" }))
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = { onAddTrigger(TriggerConfig.Battery("开始充电时")) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        color = tokens.surfaceMuted
                    ) {
                        Box(Modifier.padding(vertical = 11.dp), contentAlignment = Alignment.Center) {
                            Text("+ 开始充电", style = MaterialTheme.typography.labelLarge, color = tokens.textPrimary)
                        }
                    }
                    Surface(
                        onClick = { onAddConstraint(ConstraintConfig.TimeRange("08:30", "22:00")) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        color = tokens.surfaceMuted
                    ) {
                        Box(Modifier.padding(vertical = 11.dp), contentAlignment = Alignment.Center) {
                            Text("+ 限 08:30–22:00", style = MaterialTheme.typography.labelLarge, color = tokens.textPrimary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TriggerQuickRow(
    title: String,
    placeholder: String,
    value: String,
    onValueChange: (String) -> Unit,
    onAdd: () -> Unit
) {
    val tokens = LocalLeapTokens.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = tokens.surfaceMuted,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
                Spacer(modifier = Modifier.height(3.dp))
                Box {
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
            Spacer(modifier = Modifier.width(8.dp))
            Surface(onClick = onAdd, shape = CircleShape, color = tokens.accent) {
                Text(
                    text = "添加",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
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
                is ActionStep.OpenActivity -> step.label
                is ActionStep.AppShortcut -> step.label
                is ActionStep.MediaControl -> step.command
                is ActionStep.DisplayControl -> step.mode
                is ActionStep.SendNotification -> step.notifyTitle
                is ActionStep.PromptInput -> step.title
                is ActionStep.ChooseOption -> step.title
                is ActionStep.OpenUri -> step.label
                is ActionStep.Delay -> step.millis.toString()
                is ActionStep.UiWaitAndClick -> step.targetText
                is ActionStep.UiGesture -> step.gestureLabel
                is ActionStep.UiGlobalAction -> step.actionType
                is ActionStep.UiInputText -> step.textTemplate
                is ActionStep.SetRingerMode -> step.mode
                is ActionStep.Vibrate -> step.durationMs.toString()
                is ActionStep.WriteClipboard -> step.textTemplate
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
                else -> ""
            }
        )
    }
    var field3 by remember(step.id) {
        mutableStateOf(
            when (step) {
                is ActionStep.OpenActivity -> step.activityName
                is ActionStep.PromptInput -> step.saveToVar
                is ActionStep.ChooseOption -> step.saveToVar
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

                is ActionStep.OpenActivity -> {
                    AppleFormInputRow("名称", field1, "例如：扫一扫") { field1 = it }
                    HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                    AppleFormInputRow("包名", field2, "com.xxx.app") { field2 = it }
                    HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                    AppleFormInputRow("页面", field3, "完整 Activity 类名") { field3 = it }
                }

                is ActionStep.AppShortcut -> {
                    AppleFormInputRow("名称", field1, "快捷方式名称") { field1 = it }
                    HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                    AppleFormInputRow("Intent", field2, "intent:#Intent;...") { field2 = it }
                }

                is ActionStep.MediaControl -> {
                    val mediaOptions = remember {
                        listOf(
                            "播放 / 暂停" to "PLAY_PAUSE",
                            "下一曲" to "NEXT",
                            "上一曲" to "PREVIOUS",
                            "停止播放" to "STOP"
                        )
                    }
                    AppleFormInputRow("指令", field1, "PLAY_PAUSE / NEXT / PREVIOUS / STOP") { field1 = it }
                    CategoryPillRow(
                        categories = mediaOptions.map { it.first },
                        selected = mediaOptions.firstOrNull { it.second == field1.trim().uppercase() }?.first ?: "",
                        onSelect = { picked -> field1 = mediaOptions.first { it.first == picked }.second },
                        contentPadding = PaddingValues(horizontal = 0.dp)
                    )
                }

                is ActionStep.DisplayControl -> {
                    val displayOptions = remember {
                        listOf(
                            "自动亮度开" to "AUTO_BRIGHTNESS_ON",
                            "自动亮度关" to "AUTO_BRIGHTNESS_OFF",
                            "切换自动旋转" to "AUTO_ROTATE_TOGGLE",
                            "锁定竖屏" to "LOCK_PORTRAIT",
                            "锁定横屏" to "LOCK_LANDSCAPE"
                        )
                    }
                    AppleFormInputRow("模式", field1, "AUTO_BRIGHTNESS_ON / OFF / AUTO_ROTATE_TOGGLE / LOCK_PORTRAIT / LOCK_LANDSCAPE") { field1 = it }
                    CategoryPillRow(
                        categories = displayOptions.map { it.first },
                        selected = displayOptions.firstOrNull { it.second == field1.trim().uppercase() }?.first ?: "",
                        onSelect = { picked -> field1 = displayOptions.first { it.first == picked }.second },
                        contentPadding = PaddingValues(horizontal = 0.dp)
                    )
                }

                is ActionStep.SendNotification -> {
                    AppleFormInputRow("标题", field1, "通知标题") { field1 = it }
                    HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                    AppleFormInputRow("内容", field2, "支持 {{last_output}}") { field2 = it }
                }

                is ActionStep.PromptInput -> {
                    AppleFormInputRow("标题", field1, "例如：想去哪里？") { field1 = it }
                    HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                    AppleFormInputRow("提示", field2, "输入框占位提示") { field2 = it }
                    HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                    AppleFormInputRow("变量名", field3, "仅英文/数字/_，如 dest") {
                        field3 = sanitizeVarName(it)
                    }
                }

                is ActionStep.ChooseOption -> {
                    AppleFormInputRow("标题", field1, "例如：选择目的地") { field1 = it }
                    HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                    AppleFormInputRow("选项", field2, "用逗号分隔，如 故宫,天安门,北京南站") { field2 = it }
                    HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                    AppleFormInputRow("变量名", field3, "仅英文/数字/_，如 choice") {
                        field3 = sanitizeVarName(it)
                    }
                }

                is ActionStep.OpenUri -> {
                    AppleFormInputRow("名称", field1, "例如：百度地图导航") { field1 = it }
                    HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                    AppleFormInputRow("URI", field2, "baidumap:// 或 androidamap:// 深链") { field2 = it }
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

                is ActionStep.UiGlobalAction -> {
                    AppleFormInputRow("动作", field1, "BACK / HOME / RECENTS / LOCK_SCREEN / TAKE_SCREENSHOT") { field1 = it }
                }

                is ActionStep.UiInputText -> {
                    AppleFormInputRow("内容", field1, "支持 {{clipboard}} 或自定义文本") { field1 = it }
                }

                is ActionStep.SetRingerMode -> {
                    AppleFormInputRow("模式", field1, "NORMAL / VIBRATE / SILENT") { field1 = it }
                }

                is ActionStep.Vibrate -> {
                    AppleFormInputRow("时长ms", field1, "例如 60") { field1 = it }
                }

                is ActionStep.WriteClipboard -> {
                    AppleFormInputRow("文本", field1, "支持 {{last_output}}") { field1 = it }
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
                            is ActionStep.OpenActivity -> step.copy(
                                label = field1.ifBlank { step.label },
                                packageName = field2.ifBlank { step.packageName },
                                activityName = field3.ifBlank { step.activityName },
                                continueOnError = continueOnError
                            )
                            is ActionStep.AppShortcut -> step.copy(
                                label = field1.ifBlank { step.label },
                                intentUri = field2.ifBlank { step.intentUri },
                                continueOnError = continueOnError
                            )
                            is ActionStep.MediaControl -> step.copy(
                                command = field1.trim().uppercase().ifBlank { step.command },
                                continueOnError = continueOnError
                            )
                            is ActionStep.DisplayControl -> step.copy(
                                mode = field1.trim().uppercase().ifBlank { step.mode },
                                continueOnError = continueOnError
                            )
                            is ActionStep.SendNotification -> step.copy(
                                notifyTitle = field1.ifBlank { step.notifyTitle },
                                contentTemplate = field2,
                                continueOnError = continueOnError
                            )
                            is ActionStep.PromptInput -> step.copy(
                                title = field1.ifBlank { step.title },
                                hint = field2.ifBlank { step.hint },
                                saveToVar = sanitizeVarName(field3).ifBlank { step.saveToVar },
                                continueOnError = continueOnError
                            )
                            is ActionStep.ChooseOption -> step.copy(
                                title = field1.ifBlank { step.title },
                                optionsCsv = field2.ifBlank { step.optionsCsv },
                                saveToVar = sanitizeVarName(field3).ifBlank { step.saveToVar },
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
                            is ActionStep.UiGlobalAction -> step.copy(
                                actionType = field1.trim().uppercase().ifBlank { step.actionType },
                                continueOnError = continueOnError
                            )
                            is ActionStep.UiInputText -> step.copy(
                                textTemplate = field1,
                                continueOnError = continueOnError
                            )
                            is ActionStep.SetRingerMode -> step.copy(
                                mode = field1.trim().uppercase().ifBlank { step.mode },
                                continueOnError = continueOnError
                            )
                            is ActionStep.Vibrate -> step.copy(
                                durationMs = field1.toLongOrNull()?.coerceIn(15L, 1000L) ?: step.durationMs,
                                continueOnError = continueOnError
                            )
                            is ActionStep.WriteClipboard -> step.copy(
                                textTemplate = field1,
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

private data class ActionCatalogItem(
    val id: String,
    val category: String,
    val displayTitle: String,
    val displayDesc: String,
    val factory: () -> ActionStep
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InstalledAppPickerSheet(
    onDismiss: () -> Unit,
    onSelectApp: (String, String) -> Unit
) {
    val tokens = LocalLeapTokens.current
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }

    val installedApps = remember {
        runCatching {
            val pm = context.packageManager
            val intent = Intent(Intent.ACTION_MAIN, null).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            pm.queryIntentActivities(intent, 0)
                .map { info ->
                    val label = info.loadLabel(pm).toString().ifBlank { info.activityInfo.packageName }
                    label to info.activityInfo.packageName
                }
                .distinctBy { it.second }
                .sortedBy { it.first.lowercase() }
        }.getOrDefault(emptyList())
    }

    val filtered = remember(installedApps, query) {
        if (query.isBlank()) installedApps
        else installedApps.filter {
            it.first.contains(query, ignoreCase = true) || it.second.contains(query, ignoreCase = true)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = tokens.card,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            Text(
                text = "选择已安装应用（${installedApps.size}）",
                style = MaterialTheme.typography.titleLarge,
                color = tokens.textPrimary
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(tokens.controlFill)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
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
                    if (query.isEmpty()) {
                        Text("搜索应用名或包名", style = MaterialTheme.typography.bodyMedium, color = tokens.textMuted)
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = tokens.textPrimary),
                        cursorBrush = SolidColor(tokens.accent),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                contentPadding = PaddingValues(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(filtered, key = { it.second }) { (label, pkg) ->
                    Surface(
                        onClick = { onSelectApp(label, pkg) },
                        shape = RoundedCornerShape(12.dp),
                        color = tokens.surfaceMuted,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(label, style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                            Text(pkg, style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                        }
                    }
                }
            }
        }
    }
}

private fun buildActionCatalog(): List<ActionCatalogItem> {
    fun uid() = "step_${UUID.randomUUID().toString().take(8)}"
    return listOf(
        // 应用导航
        ActionCatalogItem("baidu_dir", "应用导航", "百度地图 · 路线规划", "示例：从当前位置驾车到故宫，可修改终点") {
            ActionStep.OpenUri(uid(), "百度地图驾车导航（示例）", "baidumap://map/direction?origin=我的位置&destination=故宫&mode=driving&coord_type=bd09ll&src=andr.leapflow.app")
        },
        ActionCatalogItem("baidu_navi", "应用导航", "百度地图 · 关键词导航", "按关键词直接开启驾车导航，已补全 coord_type") {
            ActionStep.OpenUri(uid(), "百度地图关键词导航（示例）", "baidumap://map/navi?query=故宫&coord_type=bd09ll&src=andr.leapflow.app")
        },
        ActionCatalogItem("amap_navi", "应用导航", "高德地图 · 关键词导航", "按关键词一键拉起高德导航，中文自动编码") {
            ActionStep.OpenUri(uid(), "高德地图关键词导航（示例）", "androidamap://keywordNavi?sourceApplication=LeapFlow&keyword=故宫&style=2")
        },
        ActionCatalogItem("open_url", "应用导航", "打开指定网页 URL", "用默认浏览器打开网址（示例为百度首页，可改为任意链接）") {
            ActionStep.OpenUri(uid(), "打开网页", "https://www.baidu.com")
        },
        ActionCatalogItem("dial_tel", "应用导航", "快捷拨号", "直接调起拨号盘呼叫指定号码") {
            ActionStep.OpenUri(uid(), "拨打电话", "tel:10086")
        },

        // 微信支付
        ActionCatalogItem("open_wechat", "微信支付", "打开微信", "拉起微信主界面") {
            ActionStep.OpenApp(uid(), "微信", "com.tencent.mm")
        },
        ActionCatalogItem("wechat_pull", "微信支付", "微信下拉小程序栏", "在微信首页下拉呼出最近/星标小程序") {
            ActionStep.UiGesture(uid(), "下拉打开微信小程序栏", 0.5f, 0.28f, 0.5f, 0.78f)
        },
        ActionCatalogItem("wechat_mini", "微信支付", "点击指定小程序（如羊城通）", "等待并点击目标小程序名称") {
            ActionStep.UiWaitAndClick(uid(), "羊城通", 4500L)
        },
        ActionCatalogItem("alipay_scan", "微信支付", "支付宝 · 扫一扫", "0 延迟直达支付宝扫一扫") {
            ActionStep.OpenUri(uid(), "支付宝扫一扫", "alipays://platformapi/startapp?saId=10000007")
        },
        ActionCatalogItem("alipay_pay", "微信支付", "支付宝 · 付款码", "0 延迟直达支付宝付款码") {
            ActionStep.OpenUri(uid(), "支付宝付款码", "alipays://platformapi/startapp?appId=20000056")
        },
        ActionCatalogItem("alipay_transit", "微信支付", "支付宝 · 乘车码", "0 延迟直达支付宝公交/地铁乘车码") {
            ActionStep.OpenUri(uid(), "支付宝乘车码", "alipays://platformapi/startapp?appId=200011235")
        },

        // 无障碍
        ActionCatalogItem("ui_click", "无障碍", "等待并点击界面文字", "按控件文字/描述匹配点击，支持中心点降级") {
            ActionStep.UiWaitAndClick(uid(), "确定", 4000L)
        },
        ActionCatalogItem("ui_swipe_up", "无障碍", "向上滑动屏幕", "从屏幕下方滑向上方（刷信息流/翻页）") {
            ActionStep.UiGesture(uid(), "向上滑动", 0.5f, 0.78f, 0.5f, 0.25f)
        },
        ActionCatalogItem("ui_swipe_down", "无障碍", "向下滑动屏幕", "从屏幕上方滑向下方（下拉刷新/呼出小程序）") {
            ActionStep.UiGesture(uid(), "向下滑动", 0.5f, 0.28f, 0.5f, 0.78f)
        },
        ActionCatalogItem("ui_input", "无障碍", "向输入框自动填字", "向当前聚焦输入框填入文本或 {{clipboard}}") {
            ActionStep.UiInputText(uid(), "{{clipboard}}")
        },
        ActionCatalogItem("ui_back", "无障碍", "系统返回键", "模拟按下全局返回键") {
            ActionStep.UiGlobalAction(uid(), "BACK")
        },
        ActionCatalogItem("ui_home", "无障碍", "回到桌面", "一键返回手机主屏幕") {
            ActionStep.UiGlobalAction(uid(), "HOME")
        },
        ActionCatalogItem("ui_lock", "无障碍", "一键锁屏", "立即锁定屏幕（免按电源键）") {
            ActionStep.UiGlobalAction(uid(), "LOCK_SCREEN")
        },
        ActionCatalogItem("ui_shot", "无障碍", "一键截屏", "触发系统截屏") {
            ActionStep.UiGlobalAction(uid(), "TAKE_SCREENSHOT")
        },

        // 系统硬件
        ActionCatalogItem("brightness", "系统硬件", "调节屏幕亮度", "设置精确屏幕亮度百分比（1-100%）") {
            ActionStep.SetBrightness(uid(), 95)
        },
        ActionCatalogItem("vol_media", "系统硬件", "调节媒体 / 铃声音量", "支持媒体、铃声、闹钟三通道百分比调节") {
            ActionStep.SetVolume(uid(), "媒体", 50)
        },
        ActionCatalogItem("ringer_silent", "系统硬件", "切换静音 / 震动 / 响铃", "一键切换系统声音模式") {
            ActionStep.SetRingerMode(uid(), "VIBRATE")
        },
        ActionCatalogItem("dnd", "系统硬件", "开启 / 关闭勿扰模式", "控制免打扰拦截状态") {
            ActionStep.SetDnd(uid(), true)
        },
        ActionCatalogItem("torch", "系统硬件", "手电筒开关", "一键切换后置闪光灯") {
            ActionStep.ToggleFlashlight(uid())
        },
        ActionCatalogItem("vibrate", "系统硬件", "机身震动反馈", "自定义毫秒触觉马达反馈") {
            ActionStep.Vibrate(uid(), 60L)
        },

        // 剪贴板网络
        ActionCatalogItem("clip_write", "剪贴板网络", "写入剪贴板", "将指定文本或 {{last_output}} 复制到剪贴板") {
            ActionStep.WriteClipboard(uid(), "{{last_output}}")
        },
        ActionCatalogItem("http_get", "剪贴板网络", "HTTP GET 请求", "请求公开接口并按 JSONPath 提取字段（示例 httpbin）") {
            ActionStep.HttpRequest(uid(), "GET 请求", "GET", "https://httpbin.org/json", "", "slideshow.title", "result")
        },
        ActionCatalogItem("http_post", "剪贴板网络", "HTTP POST / AI Webhook", "携带 {{clipboard}} 调用接口并提取返回（示例 httpbin）") {
            ActionStep.HttpRequest(uid(), "调用 AI / Webhook", "POST", "https://httpbin.org/post", "{\"text\":\"{{clipboard}}\"}", "json.text", "result")
        },

        // 流程提示
        ActionCatalogItem("prompt_input", "流程提示", "弹窗要求输入（存入变量）", "运行时弹输入框，结果通过 {{input}} 传给下一步") {
            ActionStep.PromptInput(uid(), "请输入内容", "例如目的地、金额或关键词", "input")
        },
        ActionCatalogItem("choose_option", "流程提示", "从菜单中选择（单选分支）", "类似 iOS 快捷指令菜单，选中项存入 {{choice}}") {
            ActionStep.ChooseOption(uid(), "请选择一项", "故宫,天安门,北京南站", "choice")
        },
        ActionCatalogItem("send_notify", "流程提示", "发送系统通知", "在通知栏展示标题与 {{last_output}}") {
            ActionStep.SendNotification(uid(), "LeapFlow 提醒", "{{last_output}}")
        },
        ActionCatalogItem("delay", "流程提示", "延迟等待", "等待指定毫秒后再执行下一步") {
            ActionStep.Delay(uid(), 600L)
        },
        ActionCatalogItem("toast", "流程提示", "弹窗提示 / 输出结果", "弹出 Toast 展示自定义文案或 {{last_output}}") {
            ActionStep.ShowMessage(uid(), "执行完成", "{{last_output}}")
        },

        // 移植自 KeyMapper 的媒体、显示与系统动作
        ActionCatalogItem("media_toggle", "系统硬件", "音乐 · 播放 / 暂停", "盲操控制当前正在播放的音乐或播客") {
            ActionStep.MediaControl(uid(), "PLAY_PAUSE")
        },
        ActionCatalogItem("media_next", "系统硬件", "音乐 · 下一曲", "切到下一首音乐") {
            ActionStep.MediaControl(uid(), "NEXT")
        },
        ActionCatalogItem("media_prev", "系统硬件", "音乐 · 上一曲", "切回上一首音乐") {
            ActionStep.MediaControl(uid(), "PREVIOUS")
        },
        ActionCatalogItem("auto_bright_on", "系统硬件", "开启自动亮度", "恢复系统自动亮度调节") {
            ActionStep.DisplayControl(uid(), "AUTO_BRIGHTNESS_ON")
        },
        ActionCatalogItem("auto_rotate", "系统硬件", "切换自动旋转", "一键开关屏幕自动旋转") {
            ActionStep.DisplayControl(uid(), "AUTO_ROTATE_TOGGLE")
        },
        ActionCatalogItem("ui_qs", "无障碍", "展开控制中心", "单手一键下拉系统快捷设置面板") {
            ActionStep.UiGlobalAction(uid(), "QUICK_SETTINGS")
        },
        ActionCatalogItem("ui_split", "无障碍", "切换分屏模式", "一键触发系统分屏") {
            ActionStep.UiGlobalAction(uid(), "SPLIT_SCREEN")
        }
    )
}

private fun sanitizeVarName(raw: String): String =
    raw.filter { ch ->
        ch in 'a'..'z' || ch in 'A'..'Z' || ch in '0'..'9' || ch == '_' || ch == '.' || ch == '-'
    }
