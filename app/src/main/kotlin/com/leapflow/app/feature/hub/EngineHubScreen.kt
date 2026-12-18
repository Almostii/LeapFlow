package com.leapflow.app.feature.hub

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.leapflow.app.BuildConfig
import com.leapflow.app.core.designsystem.components.LightCard
import com.leapflow.app.core.designsystem.components.LiquidGlassBox
import com.leapflow.app.core.designsystem.components.SectionHeader
import com.leapflow.app.core.designsystem.theme.CardPalette
import com.leapflow.app.core.designsystem.theme.LocalLeapTokens
import com.leapflow.app.core.engine.HyperOsPermissionHelper
import com.leapflow.app.core.model.ExecutionLog
import com.leapflow.app.core.model.PermissionCheckItem
import com.leapflow.app.core.model.SideKeyMode
import com.leapflow.app.core.model.Workflow
import com.leapflow.app.core.model.WorkflowIcon
import com.leapflow.app.service.LeapAccessibilityService
import com.leapflow.app.service.LeapNotificationListener

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EngineHubScreen(
    workflows: List<Workflow>,
    sideKeyMode: SideKeyMode,
    directWorkflowId: String,
    permissions: List<PermissionCheckItem>,
    logs: List<ExecutionLog>,
    onSelectSideKeyMode: (SideKeyMode) -> Unit,
    onBindDirectWorkflow: (String) -> Unit,
    onPreviewQuickSheet: () -> Unit,
    onOpenTemplates: () -> Unit,
    onClearLogs: () -> Unit,
    onOpenSettings: () -> Unit,
    onRefreshPermissions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalLeapTokens.current
    val context = LocalContext.current

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onRefreshPermissions()
        if (!granted) openPermissionSetting(context, "notifications")
    }
    val bluetoothPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onRefreshPermissions()
        if (!granted) openPermissionSetting(context, "bluetooth")
    }
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onRefreshPermissions()
        if (!granted) openPermissionSetting(context, "wifi_location")
    }

    var pickingDirectWorkflow by remember { mutableStateOf(false) }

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
    val grantedCount = remember(livePermissions) { livePermissions.count { it.granted } }
    val pinnedCount = remember(workflows) { workflows.count { it.showInQuickSheet } }
    val directWorkflow = remember(workflows, directWorkflowId) {
        workflows.firstOrNull { it.id == directWorkflowId }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 124.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 顶栏：与首页/自动化视觉对称，右侧提供 36.dp 液态玻璃设置按钮
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "LeapFlow · 中枢",
                        style = MaterialTheme.typography.displaySmall,
                        color = tokens.textPrimary
                    )
                    Text(
                        text = "侧键呼出 · 权限体检 · 执行日志",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary
                    )
                }

                LiquidGlassBox(
                    cornerRadius = 18.dp,
                    elevation = 4.dp,
                    topAlpha = 0.94f,
                    bottomAlpha = 0.78f,
                    onClick = onOpenSettings
                ) {
                    Box(
                        modifier = Modifier.size(36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "设置与关于",
                            tint = tokens.textPrimary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }

        // 模块 1：物理侧键与快捷呼出（解决系统按包名去重找不到多入口的问题）
        item {
            LightCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(tokens.accentSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (sideKeyMode == SideKeyMode.DIRECT_WORKFLOW) {
                                        Icons.Rounded.RocketLaunch
                                    } else {
                                        Icons.Rounded.Layers
                                    },
                                    contentDescription = null,
                                    tint = tokens.accent,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "物理侧键按下时",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = tokens.textPrimary
                                )
                                Text(
                                    text = "系统 AI 键只需绑定 LeapFlow 一次",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary
                                )
                            }
                        }

                        Surface(
                            onClick = {
                                runCatching {
                                    context.startActivity(HyperOsPermissionHelper.buildAiKeySettingsIntent(context))
                                }
                            },
                            shape = CircleShape,
                            color = tokens.accentSoft
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "AI 键设置",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = tokens.accent
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = null,
                                    tint = tokens.accent,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }

                    // 三段响应行为选择器：呼出面板 / 静默直达 / 打开主页
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(11.dp))
                            .background(tokens.controlFill)
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        SideKeyMode.entries.forEach { mode ->
                            val selected = mode == sideKeyMode
                            Surface(
                                onClick = { onSelectSideKeyMode(mode) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(8.5.dp),
                                color = if (selected) tokens.card else Color.Transparent,
                                shadowElevation = if (selected) 1.5.dp else 0.dp
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = mode.shortLabel,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (selected) tokens.textPrimary else tokens.textSecondary
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = sideKeyMode.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary
                    )

                    when (sideKeyMode) {
                        SideKeyMode.QUICK_SHEET -> {
                            Surface(
                                onClick = onPreviewQuickSheet,
                                shape = RoundedCornerShape(14.dp),
                                color = tokens.surfaceMuted,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 11.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "当前已固定 $pinnedCount 项指令到捷跃面板",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = tokens.textPrimary
                                        )
                                        Text(
                                            text = "也可从下拉控制中心添加「捷跃面板」快捷磁贴呼出",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = tokens.textSecondary
                                        )
                                    }
                                    Text(
                                        text = "预览浮层",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = tokens.accent
                                    )
                                }
                            }
                        }

                        SideKeyMode.DIRECT_WORKFLOW -> {
                            Surface(
                                onClick = { pickingDirectWorkflow = true },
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
                                    val wf = directWorkflow
                                    if (wf != null) {
                                        val icon = WorkflowIcon.fromKey(wf.iconKey)
                                        val palette = CardPalette.fromKey(wf.colorKey)
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(RoundedCornerShape(9.dp))
                                                .background(tokens.card),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = icon.vector,
                                                contentDescription = null,
                                                tint = palette.tint,
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = directWorkflow?.name ?: "点击选择直达指令",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = tokens.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = directWorkflow?.subtitle?.ifBlank {
                                                "${directWorkflow.actions.size} 个步骤"
                                            } ?: "按下侧键将直接运行此指令",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = tokens.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = "更换",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = tokens.accent
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = tokens.accent,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }

                        SideKeyMode.OPEN_MAIN -> Unit
                    }

                    Text(
                        text = "提示：点击手机桌面上的 LeapFlow 图标始终正常打开主管理页；如需在桌面摆放单条直达图标，可在首页指令卡片「…」菜单中选择「添加到桌面快捷方式」。",
                        style = MaterialTheme.typography.labelMedium,
                        color = tokens.textMuted
                    )
                }
            }
        }

        // 模块 2：独立预设模板库入口卡
        item {
            LightCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = onOpenTemplates
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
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
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = tokens.accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "入门场景模板库",
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.textPrimary
                        )
                        Text(
                            text = "输入即导航、出行菜单、乘车码、盲操切歌等一键导入",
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

        // 模块 3：引擎权限体检
        item {
            SectionHeader(
                title = "引擎权限体检",
                subtitle = "已就绪 $grantedCount / ${livePermissions.size} 项 · 按需授权即可",
                trailing = {
                    Surface(
                        onClick = onRefreshPermissions,
                        shape = CircleShape,
                        color = tokens.card,
                        border = BorderStroke(1.dp, tokens.border)
                    ) {
                        Text(
                            text = "刷新",
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.textPrimary,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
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
                                when {
                                    perm.id == "notifications" &&
                                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        !perm.granted -> {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                    perm.id == "bluetooth" &&
                                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                                        !perm.granted -> {
                                        bluetoothPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                                    }
                                    perm.id == "wifi_location" && !perm.granted -> {
                                        locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                                    }
                                    else -> openPermissionSetting(context, perm.id)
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

        // 模块 4：最近执行日志（含清空按钮）
        item {
            SectionHeader(
                title = "最近执行日志",
                subtitle = "记录每次手动与自动触发的耗时与结果",
                trailing = if (logs.isNotEmpty()) {
                    {
                        Surface(
                            onClick = onClearLogs,
                            shape = CircleShape,
                            color = tokens.card,
                            border = BorderStroke(1.dp, tokens.border)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteSweep,
                                    contentDescription = "清空日志",
                                    tint = tokens.textSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "清空",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.textSecondary
                                )
                            }
                        }
                    }
                } else null
            )
        }

        if (logs.isEmpty()) {
            item {
                LightCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp, elevation = 1.dp) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 22.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "暂无执行日志 · 运行快捷指令后将在此展示记录",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textMuted
                        )
                    }
                }
            }
        } else {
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

        // 底部轻量版本与声明入口页脚
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpenSettings)
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "LeapFlow v${BuildConfig.VERSION_NAME} · 数据备份、版本检查与软件声明",
                    style = MaterialTheme.typography.labelMedium,
                    color = tokens.textMuted
                )
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = tokens.textMuted,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }

    if (pickingDirectWorkflow) {
        ModalBottomSheet(
            onDismissRequest = { pickingDirectWorkflow = false },
            containerColor = tokens.card,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                item {
                    Text(
                        text = "选择侧键直达指令",
                        style = MaterialTheme.typography.titleLarge,
                        color = tokens.textPrimary
                    )
                    Text(
                        text = "按下物理侧键时将零界面直接运行所选指令",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
                items(workflows, key = { it.id }) { wf ->
                    val selected = wf.id == directWorkflowId
                    Surface(
                        onClick = {
                            onBindDirectWorkflow(wf.id)
                            pickingDirectWorkflow = false
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) tokens.accentSoft else tokens.surfaceMuted,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = wf.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = tokens.textPrimary
                                )
                                Text(
                                    text = wf.subtitle.ifBlank { "${wf.actions.size} 个动作" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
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
            }
        }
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
