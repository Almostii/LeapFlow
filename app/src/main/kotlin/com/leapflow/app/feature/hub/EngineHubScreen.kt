package com.leapflow.app.feature.hub

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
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
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Shield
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.leapflow.app.core.designsystem.components.LightCard
import com.leapflow.app.core.designsystem.components.SectionHeader
import com.leapflow.app.core.designsystem.theme.LocalLeapTokens
import com.leapflow.app.core.model.ExecutionLog
import com.leapflow.app.core.model.PermissionCheckItem
import com.leapflow.app.core.model.Workflow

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
    onRefreshPermissions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalLeapTokens.current
    val context = LocalContext.current
    var pickingSlot by remember { mutableStateOf<Int?>(null) }

    val slot1Name = workflows.firstOrNull { it.id == slot1WorkflowId }?.name ?: "未绑定"
    val slot2Name = workflows.firstOrNull { it.id == slot2WorkflowId }?.name ?: "未绑定"

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(tokens.canvas),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 114.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = "中枢与权限",
                    style = MaterialTheme.typography.displaySmall,
                    color = tokens.textPrimary
                )
                Text(
                    text = "物理侧键入口映射 · 系统权限体检 · 运行日志",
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
                        badge = "单击推荐",
                        entryName = "捷跃面板",
                        boundTitle = "白色毛玻璃多功能指令菜单",
                        onClick = onPreviewQuickSheet
                    )
                    HorizontalDivider(
                        color = tokens.border,
                        modifier = Modifier.padding(vertical = 10.dp)
                    )
                    SlotBindingRow(
                        badge = "双击直达",
                        entryName = "捷跃·直达1",
                        boundTitle = slot1Name,
                        onClick = { pickingSlot = 1 }
                    )
                    HorizontalDivider(
                        color = tokens.border,
                        modifier = Modifier.padding(vertical = 10.dp)
                    )
                    SlotBindingRow(
                        badge = "长按直达",
                        entryName = "捷跃·直达2",
                        boundTitle = slot2Name,
                        onClick = { pickingSlot = 2 }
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
                    permissions.forEachIndexed { index, perm ->
                        PermissionRow(
                            item = perm,
                            onClick = { openPermissionSetting(context, perm.id) }
                        )
                        if (index < permissions.lastIndex) {
                            HorizontalDivider(
                                color = tokens.border,
                                modifier = Modifier.padding(vertical = 10.dp)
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
}

@Composable
private fun SlotBindingRow(
    badge: String,
    entryName: String,
    boundTitle: String,
    onClick: () -> Unit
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
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = tokens.textMuted
            )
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
        "overlay" -> Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        )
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
