package com.leapflow.app.feature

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
import com.leapflow.app.core.data.LeapFlowStore
import com.leapflow.app.core.designsystem.theme.CardPalette
import com.leapflow.app.core.designsystem.theme.LeapFlowTheme
import com.leapflow.app.core.designsystem.theme.LocalLeapTokens
import com.leapflow.app.core.model.AppMode
import com.leapflow.app.core.model.TriggerConfig
import com.leapflow.app.core.model.Workflow
import com.leapflow.app.core.model.WorkflowIcon
import com.leapflow.app.feature.automation.AutomationScreen
import com.leapflow.app.feature.editor.WorkflowEditorScreen
import com.leapflow.app.feature.hub.EngineHubScreen
import com.leapflow.app.feature.quicksheet.QuickSheetOverlay
import com.leapflow.app.feature.shortcuts.ShortcutsScreen
import kotlinx.coroutines.delay
import java.util.UUID

private enum class MainTab(val label: String, val icon: ImageVector) {
    SHORTCUTS("指令", Icons.Rounded.Bolt),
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
    val slot1Id by LeapFlowStore.slot1WorkflowId.collectAsState()
    val slot2Id by LeapFlowStore.slot2WorkflowId.collectAsState()
    val logs by LeapFlowStore.logs.collectAsState()
    val bannerMessage by LeapFlowStore.lastBannerMessage.collectAsState()

    var currentTab by remember { mutableStateOf(MainTab.SHORTCUTS) }
    var editingWorkflow by remember { mutableStateOf<Workflow?>(null) }
    var showQuickSheetPreview by remember { mutableStateOf(false) }
    var showTemplates by remember { mutableStateOf(false) }
    var permRefreshTick by remember { mutableIntStateOf(0) }

    val permissions = remember(permRefreshTick) {
        LeapFlowStore.inspectPermissions(context)
    }

    LaunchedEffect(bannerMessage) {
        if (bannerMessage != null) {
            delay(2600L)
            LeapFlowStore.clearBanner()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.canvas)
    ) {
        val editing = editingWorkflow
        if (editing != null) {
            WorkflowEditorScreen(
                initialWorkflow = editing,
                onBack = { editingWorkflow = null },
                onSave = { updated ->
                    LeapFlowStore.upsertWorkflow(updated)
                    editingWorkflow = null
                },
                onRun = { wf -> LeapFlowStore.triggerWorkflow(context, wf, "编辑器试运行") }
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                when (currentTab) {
                    MainTab.SHORTCUTS -> ShortcutsScreen(
                        workflows = workflows,
                        appMode = appMode,
                        onRunWorkflow = { wf -> LeapFlowStore.triggerWorkflow(context, wf, "主界面点击") },
                        onEditWorkflow = { editingWorkflow = it },
                        onCreateNew = {
                            editingWorkflow = Workflow(
                                id = "wf_${UUID.randomUUID().toString().take(8)}",
                                name = "新建快捷指令",
                                subtitle = "自定义多步动作流",
                                category = "效率",
                                iconKey = "bolt",
                                colorKey = "cobalt"
                            )
                        },
                        onOpenTemplates = { showTemplates = true },
                        onPreviewQuickSheet = { showQuickSheetPreview = true },
                        onToggleQuickSheetPin = { LeapFlowStore.toggleQuickSheetPin(it) },
                        onBindSlot = { slot, id -> LeapFlowStore.bindSlot(slot, id) },
                        onDeleteWorkflow = { LeapFlowStore.deleteWorkflow(it) },
                        onSwitchToAutomation = { currentTab = MainTab.AUTOMATION }
                    )

                    MainTab.AUTOMATION -> AutomationScreen(
                        appMode = appMode,
                        workflows = workflows,
                        onSelectMode = { LeapFlowStore.setAppMode(it) },
                        onToggleRule = { LeapFlowStore.toggleWorkflowEnabled(it) },
                        onEditRule = { editingWorkflow = it },
                        onRunRule = { wf -> LeapFlowStore.triggerWorkflow(context, wf, "自动化试运行") },
                        onCreateAutomation = {
                            editingWorkflow = Workflow(
                                id = "auto_${UUID.randomUUID().toString().take(8)}",
                                name = "新建自动规则",
                                subtitle = "满足条件自动运行",
                                category = "效率",
                                iconKey = "bluetooth",
                                colorKey = "violet",
                                showInQuickSheet = false,
                                triggers = listOf(TriggerConfig.Bluetooth("My Car Audio"))
                            )
                        }
                    )

                    MainTab.HUB -> EngineHubScreen(
                        workflows = workflows,
                        slot1WorkflowId = slot1Id,
                        slot2WorkflowId = slot2Id,
                        permissions = permissions,
                        logs = logs,
                        onBindSlot = { slot, id -> LeapFlowStore.bindSlot(slot, id) },
                        onPreviewQuickSheet = { showQuickSheetPreview = true },
                        onRefreshPermissions = { permRefreshTick++ }
                    )
                }

                FloatingBottomDock(
                    currentTab = currentTab,
                    onSelect = { currentTab = it },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 14.dp)
                )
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
                border = BorderStroke(1.dp, tokens.accent.copy(alpha = 0.35f)),
                shadowElevation = 10.dp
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
                    LeapFlowStore.triggerWorkflow(context, wf, "侧键面板预览")
                },
                onToggleMode = { LeapFlowStore.toggleAppMode() },
                onOpenMainApp = { showQuickSheetPreview = false },
                onDismiss = { showQuickSheetPreview = false }
            )
        }
    }

    if (showTemplates) {
        ModalBottomSheet(
            onDismissRequest = { showTemplates = false },
            containerColor = tokens.card,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            val templates = remember { LeapFlowStore.templateGallery() }
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Text(
                        text = "精选场景模板库",
                        style = MaterialTheme.typography.titleLarge,
                        color = tokens.textPrimary
                    )
                    Text(
                        text = "点击即可一键导入并自定义参数",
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
                        shape = RoundedCornerShape(18.dp),
                        color = tokens.surfaceMuted,
                        border = BorderStroke(1.dp, tokens.border),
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
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Brush.linearGradient(listOf(palette.start, palette.end))),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = icon.vector,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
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

@Composable
private fun FloatingBottomDock(
    currentTab: MainTab,
    onSelect: (MainTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalLeapTokens.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = tokens.glassPanel,
        border = BorderStroke(1.dp, tokens.border),
        shadowElevation = 14.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            MainTab.entries.forEach { tab ->
                val selected = tab == currentTab
                Surface(
                    onClick = { onSelect(tab) },
                    shape = RoundedCornerShape(22.dp),
                    color = if (selected) tokens.accent else Color.Transparent,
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
                            tint = if (selected) Color.White else tokens.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) Color.White else tokens.textSecondary
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF4F6FA, widthDp = 412, heightDp = 915)
@Composable
fun ShortcutsHomePreview() {
    LeapFlowTheme {
        LeapFlowRoot()
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF4F6FA, widthDp = 412, heightDp = 915)
@Composable
fun AutomationModePreview() {
    LeapFlowTheme {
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

@Preview(showBackground = true, backgroundColor = 0xFFE6ECF5, widthDp = 412, heightDp = 915)
@Composable
fun QuickSheetLightPreview() {
    LeapFlowTheme {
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

@Preview(showBackground = true, backgroundColor = 0xFFF4F6FA, widthDp = 412, heightDp = 915)
@Composable
fun WorkflowEditorPreview() {
    LeapFlowTheme {
        WorkflowEditorScreen(
            initialWorkflow = LeapFlowStore.workflows.value.first(),
            onBack = {},
            onSave = {},
            onRun = {}
        )
    }
}
