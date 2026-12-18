package com.leapflow.app.feature

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.leapflow.app.core.data.LeapFlowStore
import com.leapflow.app.core.designsystem.components.LiquidAmbientCanvas
import com.leapflow.app.core.designsystem.components.LiquidGlassBox
import com.leapflow.app.core.designsystem.components.RuntimeDialogHost
import com.leapflow.app.core.designsystem.theme.CardPalette
import com.leapflow.app.core.designsystem.theme.LeapFlowTheme
import com.leapflow.app.core.designsystem.theme.LocalLeapTokens
import com.leapflow.app.core.model.ActionStep
import com.leapflow.app.core.model.AppMode
import com.leapflow.app.core.model.SideKeyMode
import com.leapflow.app.core.model.TriggerConfig
import com.leapflow.app.core.model.Workflow
import com.leapflow.app.core.model.WorkflowIcon
import com.leapflow.app.feature.automation.AutomationScreen
import com.leapflow.app.feature.editor.WorkflowEditorScreen
import com.leapflow.app.feature.hub.EngineHubScreen
import com.leapflow.app.feature.quicksheet.QuickSheetOverlay
import com.leapflow.app.feature.settings.SettingsScreen
import com.leapflow.app.feature.shortcuts.ShortcutsScreen
import kotlinx.coroutines.delay
import java.util.UUID

private enum class MainTab(val label: String, val icon: ImageVector) {
    SHORTCUTS("快捷指令", Icons.Rounded.Bolt),
    AUTOMATION("自动化", Icons.Rounded.AutoMode),
    HUB("中枢", Icons.Rounded.Tune)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeapFlowRoot() {
    val context = LocalContext.current
    val tokens = LocalLeapTokens.current

    val workflows by LeapFlowStore.workflows.collectAsState()
    val appMode by LeapFlowStore.appMode.collectAsState()
    val sideKeyMode by LeapFlowStore.sideKeyMode.collectAsState()
    val slot1Id by LeapFlowStore.slot1WorkflowId.collectAsState()
    val logs by LeapFlowStore.logs.collectAsState()
    val bannerMessage by LeapFlowStore.lastBannerMessage.collectAsState()

    var currentTab by remember { mutableStateOf(MainTab.SHORTCUTS) }
    var editingWorkflow by remember { mutableStateOf<Workflow?>(null) }
    var showSettings by remember { mutableStateOf(false) }
    var showQuickSheetPreview by remember { mutableStateOf(false) }
    var showTemplates by remember { mutableStateOf(false) }
    var permRefreshTick by remember { mutableIntStateOf(0) }

    // 从系统设置页授权返回 App 时自动刷新全部权限体检状态
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        permRefreshTick++
    }

    val permissions = remember(permRefreshTick) {
        LeapFlowStore.inspectPermissions(context)
    }

    LaunchedEffect(bannerMessage) {
        if (bannerMessage != null) {
            delay(2600L)
            LeapFlowStore.clearBanner()
        }
    }

    // 完整接管系统侧滑返回手势：优先关弹层 -> 退出二级页 -> 回到指令首页
    BackHandler(enabled = showQuickSheetPreview) {
        showQuickSheetPreview = false
    }
    BackHandler(
        enabled = !showQuickSheetPreview &&
            editingWorkflow == null &&
            !showSettings &&
            currentTab != MainTab.SHORTCUTS
    ) {
        currentTab = MainTab.SHORTCUTS
    }

    LiquidAmbientCanvas(
        modifier = Modifier.fillMaxSize()
    ) {
        val editing = editingWorkflow
        when {
            editing != null -> {
                WorkflowEditorScreen(
                    initialWorkflow = editing,
                    onBack = { editingWorkflow = null },
                    onSave = { updated ->
                        LeapFlowStore.upsertWorkflow(updated)
                        editingWorkflow = null
                    }
                )
            }

            showSettings -> {
                SettingsScreen(
                    logCount = logs.size,
                    onClearLogs = { LeapFlowStore.clearLogs() },
                    onBack = { showSettings = false }
                )
            }

            else -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                ) {
                    when (currentTab) {
                        MainTab.SHORTCUTS -> ShortcutsScreen(
                            workflows = workflows,
                            onRunWorkflow = { wf -> LeapFlowStore.launchWorkflow(context, wf, "主界面点击") },
                            onEditWorkflow = { editingWorkflow = it },
                            onCreateNew = {
                                editingWorkflow = Workflow(
                                    id = "wf_${UUID.randomUUID().toString().take(8)}",
                                    name = "新建快捷指令",
                                    subtitle = "",
                                    category = "效率",
                                    iconKey = "bolt",
                                    colorKey = "graphite"
                                )
                            },
                            onRunQuickAction = { title, step ->
                                val ephemeral = Workflow(
                                    id = "quick_${UUID.randomUUID().toString().take(6)}",
                                    name = title,
                                    subtitle = "",
                                    category = "快捷",
                                    iconKey = "bolt",
                                    colorKey = "cobalt",
                                    actions = listOf(step)
                                )
                                LeapFlowStore.launchWorkflow(context, ephemeral, "App 快捷卡片")
                            },
                            onCreateFromQuickAction = { title, step ->
                                editingWorkflow = Workflow(
                                    id = "wf_${UUID.randomUUID().toString().take(8)}",
                                    name = title,
                                    subtitle = "",
                                    category = "效率",
                                    iconKey = "bolt",
                                    colorKey = "cobalt",
                                    showInQuickSheet = true,
                                    actions = listOf(step)
                                )
                            },
                            onToggleQuickSheetPin = { LeapFlowStore.toggleQuickSheetPin(it) },
                            onSetSideKeyDirect = { wfId ->
                                LeapFlowStore.bindSlot(1, wfId)
                                LeapFlowStore.setSideKeyMode(SideKeyMode.DIRECT_WORKFLOW)
                            },
                            onPinToDesktop = { wf ->
                                com.leapflow.app.feature.shortcuts.pinWorkflowToDesktop(context, wf)
                            },
                            onDeleteWorkflow = { LeapFlowStore.deleteWorkflow(it) },
                            onReorderWorkflows = { fromId, toId ->
                                LeapFlowStore.reorderWorkflows(fromId, toId, persist = false)
                            },
                            onReorderFinished = { LeapFlowStore.persistWorkflowOrder() }
                        )

                        MainTab.AUTOMATION -> AutomationScreen(
                            appMode = appMode,
                            workflows = workflows,
                            onSelectMode = { LeapFlowStore.setAppMode(it) },
                            onToggleRule = { LeapFlowStore.toggleWorkflowEnabled(it) },
                            onEditRule = { editingWorkflow = it },
                            onRunRule = { wf -> LeapFlowStore.launchWorkflow(context, wf, "自动化试运行") },
                            onCreateAutomation = {
                                editingWorkflow = Workflow(
                                    id = "auto_${UUID.randomUUID().toString().take(8)}",
                                    name = "新建自动规则",
                                    subtitle = "满足条件自动运行",
                                    category = "效率",
                                    iconKey = "bluetooth",
                                    colorKey = "cobalt",
                                    showInQuickSheet = false,
                                    triggers = listOf(TriggerConfig.Bluetooth("My Car Audio"))
                                )
                            }
                        )

                        MainTab.HUB -> EngineHubScreen(
                            workflows = workflows,
                            sideKeyMode = sideKeyMode,
                            directWorkflowId = slot1Id,
                            permissions = permissions,
                            logs = logs,
                            onSelectSideKeyMode = { LeapFlowStore.setSideKeyMode(it) },
                            onBindDirectWorkflow = { id -> LeapFlowStore.bindSlot(1, id) },
                            onPreviewQuickSheet = { showQuickSheetPreview = true },
                            onOpenTemplates = { showTemplates = true },
                            onClearLogs = { LeapFlowStore.clearLogs() },
                            onOpenSettings = { showSettings = true },
                            onRefreshPermissions = { permRefreshTick++ }
                        )
                    }

                // 底部柔焦雾化羽化垫层：让滑到导航栏背后的内容平滑隐退，彻底避免文字重叠发花
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(126.dp)
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to Color.Transparent,
                                    0.28f to tokens.canvas.copy(alpha = 0.72f),
                                    0.58f to tokens.canvas.copy(alpha = 0.94f),
                                    1.0f to tokens.canvas.copy(alpha = 0.99f)
                                )
                            )
                        )
                )

                    AppleFloatingTabBar(
                        currentTab = currentTab,
                        onSelect = { currentTab = it },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(horizontal = 24.dp, vertical = 12.dp)
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = bannerMessage != null,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 10.dp, start = 20.dp, end = 20.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = tokens.card,
                border = BorderStroke(0.5.dp, tokens.border),
                shadowElevation = 8.dp
            ) {
                Text(
                    text = bannerMessage.orEmpty(),
                    style = MaterialTheme.typography.labelLarge,
                    color = tokens.textPrimary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
        }

        AnimatedVisibility(
            visible = showQuickSheetPreview,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            QuickSheetOverlay(
                workflows = workflows,
                appMode = appMode,
                onRunWorkflow = { wf ->
                    showQuickSheetPreview = false
                    LeapFlowStore.launchWorkflow(context, wf, "侧键面板预览", showToastOnResult = true)
                },
                onToggleMode = { LeapFlowStore.toggleAppMode() },
                onOpenMainApp = { showQuickSheetPreview = false },
                onDismiss = { showQuickSheetPreview = false }
            )
        }

        RuntimeDialogHost()
    }

    if (showTemplates) {
        ModalBottomSheet(
            onDismissRequest = { showTemplates = false },
            containerColor = tokens.card,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            val templates = remember { LeapFlowStore.templateGallery() }
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Text(
                        text = "预设模板",
                        style = MaterialTheme.typography.titleLarge,
                        color = tokens.textPrimary
                    )
                    Text(
                        text = "点选模板即可快速导入并编辑",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }
                items(templates, key = { it.id }) { tpl ->
                    val palette = CardPalette.fromKey(tpl.colorKey)
                    val icon = WorkflowIcon.fromKey(tpl.iconKey)
                    Surface(
                        onClick = {
                            val created = LeapFlowStore.addFromTemplate(tpl)
                            showTemplates = false
                            editingWorkflow = created
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = tokens.surfaceMuted,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(tokens.card),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = icon.vector,
                                    contentDescription = null,
                                    tint = palette.tint,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tpl.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = tokens.textPrimary
                                )
                                Text(
                                    text = "${tpl.subtitle} · ${tpl.actions.size} 步",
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
}

/**
 * Apple iOS 26 Liquid Glass 液态玻璃悬浮底栏：
 * 半透明镜面折射玻璃胶囊 + 晶莹白色透镜选中滑块。
 */
@Composable
private fun AppleFloatingTabBar(
    currentTab: MainTab,
    onSelect: (MainTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalLeapTokens.current
    LiquidGlassBox(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 30.dp,
        elevation = 16.dp,
        topAlpha = 0.96f,
        bottomAlpha = 0.90f
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            MainTab.entries.forEach { tab ->
                val selected = tab == currentTab
                if (selected) {
                    LiquidGlassBox(
                        modifier = Modifier.weight(1f),
                        cornerRadius = 24.dp,
                        elevation = 4.dp,
                        topAlpha = 0.98f,
                        bottomAlpha = 0.86f,
                        onClick = { onSelect(tab) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                tint = tokens.accent,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = tokens.accent
                            )
                        }
                    }
                } else {
                    Surface(
                        onClick = { onSelect(tab) },
                        shape = RoundedCornerShape(24.dp),
                        color = Color.Transparent,
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                tint = tokens.textSecondary,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = tokens.textSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFE8ECF3, widthDp = 412, heightDp = 915)
@Composable
fun ShortcutsHomePreview() {
    LeapFlowTheme {
        LeapFlowRoot()
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFE8ECF3, widthDp = 412, heightDp = 915)
@Composable
fun AutomationModePreview() {
    LeapFlowTheme {
        LiquidAmbientCanvas {
            AutomationScreen(
                appMode = AppMode.AUTO_GUARD,
                workflows = LeapFlowStore.workflows.value,
                onSelectMode = {},
                onToggleRule = {},
                onEditRule = {},
                onRunRule = {},
                onCreateAutomation = {}
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFDCE5F2, widthDp = 412, heightDp = 915)
@Composable
fun QuickSheetLightPreview() {
    LeapFlowTheme {
        LiquidAmbientCanvas {
            QuickSheetOverlay(
                workflows = LeapFlowStore.workflows.value,
                appMode = AppMode.MANUAL_ONLY,
                onRunWorkflow = {},
                onToggleMode = {},
                onOpenMainApp = {},
                onDismiss = {}
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFE8ECF3, widthDp = 412, heightDp = 915)
@Composable
fun WorkflowEditorPreview() {
    LeapFlowTheme {
        LiquidAmbientCanvas {
            WorkflowEditorScreen(
                initialWorkflow = LeapFlowStore.workflows.value.first(),
                onBack = {},
                onSave = {}
            )
        }
    }
}
