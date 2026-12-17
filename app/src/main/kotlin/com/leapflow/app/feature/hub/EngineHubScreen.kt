package com.leapflow.app.feature.hub

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.leapflow.app.core.data.LeapFlowStore
import com.leapflow.app.core.designsystem.components.LightCard
import com.leapflow.app.core.designsystem.components.SectionHeader
import com.leapflow.app.core.designsystem.theme.LocalLeapTokens
import com.leapflow.app.core.engine.HyperOsPermissionHelper
import com.leapflow.app.core.model.ExecutionLog
import com.leapflow.app.core.model.PermissionCheckItem
import com.leapflow.app.core.model.Workflow
import com.leapflow.app.service.LeapAccessibilityService
import com.leapflow.app.service.LeapNotificationListener

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EngineHubScreen(
    workflows: List<Workflow>,
    slot1WorkflowId: String,
    slot2WorkflowId: String,
    permissions: List<PermissionCheckItem>,
    logs: List<ExecutionLog>,
    onBindSlot: (Int, String) -> Unit,
    onPreviewQuickSheet: () -> Unit,
    onOpenTemplates: () -> Unit = {},
    onRefreshPermissions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalLeapTokens.current
    val context = LocalContext.current
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onRefreshPermissions()
        if (!granted) {
            openPermissionSetting(context, "notifications")
        }
    }
    var pickingSlot by remember { mutableStateOf<Int?>(null) }
    var showImportDialog by remember { mutableStateOf(false) }
    var importJsonText by remember { mutableStateOf("") }
    var slot1AliasEnabled by remember { mutableStateOf(isAliasEnabled(context, "com.leapflow.app.QuickSlot1Alias")) }
    var slot2AliasEnabled by remember { mutableStateOf(isAliasEnabled(context, "com.leapflow.app.QuickSlot2Alias")) }
    val accessibilityLive by LeapAccessibilityService.instance.collectAsState()
    val notifyListenerLive by LeapNotificationListener.isConnected.collectAsState()

    val livePermissions = remember(permissions, accessibilityLive, notifyListenerLive) {
        permissions.map {
            when {
                it.id == "accessibility" && accessibilityLive != null -> it.copy(granted = true)
                it.id == "notification_listener" && notifyListenerLive -> it.copy(granted = true)
                else -> it
            }
        }
    }

    val slot1Name = workflows.firstOrNull { it.id == slot1WorkflowId }?.name ?: "未绑定"
    val slot2Name = workflows.firstOrNull { it.id == slot2WorkflowId }?.name ?: "未绑定"

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = "LeapFlow · 中枢",
                    style = MaterialTheme.typography.displaySmall,
                    color = tokens.textPrimary
                )
                Text(
                    text = "侧键槽位映射 · 权限体检 · 执行日志",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary
                )
            }
        }

        item {
            SectionHeader(
                title = "物理侧键入口配置",
                subtitle = "在系统「设置 → AI键 → 打开应用」中选择对应入口"
            )
        }

        item {
            LightCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SlotBindingRow(
                        badge = "预设模板",
                        entryName = "入门场景模板库",
                        boundTitle = "输入即导航、出行菜单、定时静音等常用组合一键导入",
                        onClick = onOpenTemplates
                    )
                    HorizontalDivider(
                        color = tokens.border,
                        modifier = Modifier.padding(vertical = 10.dp)
                    )
                    SlotBindingRow(
                        badge = "推荐绑定",
                        entryName = "LeapFlow",
                        boundTitle = "点击桌面图标或侧键直接打开主页面，点此可预览快捷浮层",
                        onClick = onPreviewQuickSheet
                    )
                    HorizontalDivider(
                        color = tokens.border,
                        modifier = Modifier.padding(vertical = 10.dp)
                    )
                    SlotBindingRow(
                        badge = "双击直达",
                        entryName = "捷跃·直达1",
                        boundTitle = if (slot1AliasEnabled) slot1Name else "已隐藏桌面入口（开启开关后可在侧键中选择）",
                        onClick = { pickingSlot = 1 },
                        trailingToggle = slot1AliasEnabled,
                        onToggleChanged = { enabled ->
                            setAliasEnabled(context, "com.leapflow.app.QuickSlot1Alias", enabled)
                            slot1AliasEnabled = enabled
                            LeapFlowStore.showBanner(if (enabled) "已开启「捷跃·直达1」入口" else "已隐藏「捷跃·直达1」桌面入口")
                        }
                    )
                    HorizontalDivider(
                        color = tokens.border,
                        modifier = Modifier.padding(vertical = 10.dp)
                    )
                    SlotBindingRow(
                        badge = "长按直达",
                        entryName = "捷跃·直达2",
                        boundTitle = if (slot2AliasEnabled) slot2Name else "已隐藏桌面入口（开启开关后可在侧键中选择）",
                        onClick = { pickingSlot = 2 },
                        trailingToggle = slot2AliasEnabled,
                        onToggleChanged = { enabled ->
                            setAliasEnabled(context, "com.leapflow.app.QuickSlot2Alias", enabled)
                            slot2AliasEnabled = enabled
                            LeapFlowStore.showBanner(if (enabled) "已开启「捷跃·直达2」入口" else "已隐藏「捷跃·直达2」桌面入口")
                        }
                    )
                }
            }
        }

        item {
            SectionHeader(
                title = "引擎权限体检",
                subtitle = "按需授权，点击条目即可直达系统设置",
                trailing = {
                    Surface(
                        onClick = onRefreshPermissions,
                        shape = CircleShape,
                        color = tokens.card,
                        border = BorderStroke(1.dp, tokens.border)
                    ) {
                        Text(
                            text = "刷新状态",
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.textPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            )
        }

        item {
            LightCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    livePermissions.forEachIndexed { index, perm ->
                        PermissionRow(
                            item = perm,
                            onClick = {
                                if (perm.id == "notifications" &&
                                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !perm.granted
                                ) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    openPermissionSetting(context, perm.id)
                                }
                            }
                        )
                        if (index < livePermissions.lastIndex) {
                            HorizontalDivider(
                                color = tokens.border,
                                modifier = Modifier.padding(vertical = 10.dp)
                            )
                        }
                    }
                }
            }
        }

        // 数据备份与恢复（JSON）
        item {
            SectionHeader(
                title = "数据备份与迁移",
                subtitle = "指令配置已本地持久落盘，支持 JSON 一键导出/恢复"
            )
        }

        item {
            LightCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        onClick = {
                            val json = LeapFlowStore.exportBackupJson(context)
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("LeapFlow Backup", json))
                            LeapFlowStore.showBanner("已复制 JSON 备份到剪贴板")
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        color = tokens.surfaceMuted
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 11.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                tint = tokens.accent,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "复制 JSON 备份",
                                style = MaterialTheme.typography.labelLarge,
                                color = tokens.textPrimary
                            )
                        }
                    }
                    Surface(
                        onClick = {
                            importJsonText = ""
                            showImportDialog = true
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        color = tokens.surfaceMuted
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 11.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FileUpload,
                                contentDescription = null,
                                tint = tokens.textPrimary,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "导入 JSON",
                                style = MaterialTheme.typography.labelLarge,
                                color = tokens.textPrimary
                            )
                        }
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "最近执行日志",
                subtitle = "记录每次手动与自动触发的耗时与结果"
            )
        }

        items(logs.take(8), key = { it.id }) { log ->
            LightCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp, elevation = 1.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                (if (log.success) tokens.success else tokens.danger)
                                    .copy(alpha = 0.14f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = if (log.success) tokens.success else tokens.danger,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = log.workflowName,
                                style = MaterialTheme.typography.titleMedium,
                                color = tokens.textPrimary
                            )
                            Text(
                                text = "${log.timestampLabel} · ${log.durationMs}ms",
                                style = MaterialTheme.typography.labelMedium,
                                color = tokens.textMuted
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${log.triggerSource} · ${log.detail}",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary,
                            maxLines = 2
                        )
                    }
                }
            }
        }
    }

    val slot = pickingSlot
    if (slot != null) {
        ModalBottomSheet(
            onDismissRequest = { pickingSlot = null },
            containerColor = tokens.card,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "选择「捷跃·直达$slot」绑定的指令",
                    style = MaterialTheme.typography.titleLarge,
                    color = tokens.textPrimary
                )
                Spacer(modifier = Modifier.height(12.dp))
                workflows.forEach { wf ->
                    val selected = (slot == 1 && wf.id == slot1WorkflowId) ||
                        (slot == 2 && wf.id == slot2WorkflowId)
                    Surface(
                        onClick = {
                            onBindSlot(slot, wf.id)
                            pickingSlot = null
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) tokens.accentSoft else Color.Transparent,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = wf.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = tokens.textPrimary
                                )
                                Text(
                                    text = wf.subtitle.ifBlank { "${wf.actions.size} 个动作" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary
                                )
                            }
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = tokens.accent
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            containerColor = tokens.card,
            title = {
                Text(
                    text = "导入 LeapFlow JSON 备份",
                    style = MaterialTheme.typography.titleLarge,
                    color = tokens.textPrimary
                )
            },
            text = {
                OutlinedTextField(
                    value = importJsonText,
                    onValueChange = { importJsonText = it },
                    placeholder = { Text("在此粘贴导出的 JSON 内容") },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        LeapFlowStore.importBackupJson(context, importJsonText)
                        showImportDialog = false
                    }
                ) {
                    Text("确认恢复", color = tokens.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) {
                    Text("取消", color = tokens.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun SlotBindingRow(
    badge: String,
    entryName: String,
    boundTitle: String,
    onClick: () -> Unit,
    trailingToggle: Boolean? = null,
    onToggleChanged: ((Boolean) -> Unit)? = null
) {
    val tokens = LocalLeapTokens.current
    Surface(
        onClick = onClick,
        color = Color.Transparent,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(tokens.accentSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (badge == "单击推荐") Icons.Rounded.Layers else Icons.Rounded.RocketLaunch,
                    contentDescription = null,
                    tint = tokens.accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = entryName,
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.textPrimary
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(tokens.surfaceMuted)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.textSecondary
                        )
                    }
                }
                Text(
                    text = boundTitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary
                )
            }
            if (trailingToggle != null && onToggleChanged != null) {
                Switch(
                    checked = trailingToggle,
                    onCheckedChange = onToggleChanged,
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = tokens.success,
                        checkedThumbColor = Color.White,
                        uncheckedTrackColor = tokens.controlFill,
                        uncheckedBorderColor = Color.Transparent,
                        uncheckedThumbColor = Color.White
                    )
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = tokens.textMuted
                )
            }
        }
    }
}

private fun isAliasEnabled(context: Context, aliasClassName: String): Boolean = runCatching {
    val state = context.packageManager.getComponentEnabledSetting(
        ComponentName(context.packageName, aliasClassName)
    )
    state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
}.getOrDefault(false)

private fun setAliasEnabled(context: Context, aliasClassName: String, enabled: Boolean) {
    runCatching {
        context.packageManager.setComponentEnabledSetting(
            ComponentName(context.packageName, aliasClassName),
            if (enabled) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            },
            PackageManager.DONT_KILL_APP
        )
    }
}

@Composable
private fun PermissionRow(
    item: PermissionCheckItem,
    onClick: () -> Unit
) {
    val tokens = LocalLeapTokens.current
    val statusColor = if (item.granted) tokens.success else tokens.warning

    Surface(
        onClick = onClick,
        color = Color.Transparent,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (item.granted) Icons.Rounded.CheckCircle else Icons.Rounded.Shield,
                contentDescription = null,
                tint = statusColor,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.textPrimary
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(statusColor.copy(alpha = 0.14f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (item.granted) "已就绪" else item.requiredFor,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = statusColor
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = tokens.textMuted
            )
        }
    }
}

private fun openPermissionSetting(context: Context, permissionId: String) {
    val intent = when (permissionId) {
        "accessibility" -> Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
        "write_settings" -> Intent(
            Settings.ACTION_MANAGE_WRITE_SETTINGS,
            Uri.parse("package:${context.packageName}")
        )
        "dnd" -> Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
        "notification_listener" -> Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        "notifications" -> Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
        "overlay" -> Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        )
        "miui_bg_popup", "miui_lock_show" -> HyperOsPermissionHelper.buildMiuiPermEditorIntent(context)
        "miui_autostart" -> HyperOsPermissionHelper.buildMiuiAutoStartIntent(context)
        else -> Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        )
    }.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }

    runCatching { context.startActivity(intent) }.onFailure {
        runCatching {
            context.startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:${context.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
}
