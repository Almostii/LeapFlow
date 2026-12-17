package com.leapflow.app.feature.automation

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.leapflow.app.core.designsystem.components.LightCard
import com.leapflow.app.core.designsystem.components.SectionHeader
import com.leapflow.app.core.designsystem.theme.CardPalette
import com.leapflow.app.core.designsystem.theme.LocalLeapTokens
import com.leapflow.app.core.model.AppMode
import com.leapflow.app.core.model.Workflow
import com.leapflow.app.core.model.WorkflowIcon
import com.leapflow.app.service.AutomationGuardService

@Composable
fun AutomationScreen(
    appMode: AppMode,
    workflows: List<Workflow>,
    onSelectMode: (AppMode) -> Unit,
    onToggleRule: (String) -> Unit,
    onEditRule: (Workflow) -> Unit,
    onRunRule: (Workflow) -> Unit,
    onCreateAutomation: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalLeapTokens.current
    val automations = remember(workflows) { workflows.filter { it.isAutomation } }
    val activeCount = automations.count { it.enabled }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "LeapFlow · 自动化",
                        style = MaterialTheme.typography.displaySmall,
                        color = tokens.textPrimary
                    )
                    Text(
                        text = "手动极简与后台守护按需切换",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary
                    )
                }

                Surface(
                    onClick = onCreateAutomation,
                    shape = CircleShape,
                    color = tokens.card,
                    border = BorderStroke(0.5.dp, tokens.border),
                    shadowElevation = 0.5.dp
                ) {
                    Box(
                        modifier = Modifier.size(36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "新建自动化",
                            tint = tokens.accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        // Apple 原生 SegmentedControl 风格双形态卡片
        item {
            AppleDualModeCard(
                currentMode = appMode,
                activeRuleCount = activeCount,
                onSelectMode = onSelectMode
            )
        }

        item {
            SectionHeader(
                title = "个人自动化",
                subtitle = if (appMode == AppMode.AUTO_GUARD) {
                    "已启用 $activeCount / ${automations.size} 条规则"
                } else {
                    "当前为轻量手动形态，自动监听已暂停"
                }
            )
        }

        items(automations, key = { it.id }) { rule ->
            AppleAutomationCard(
                workflow = rule,
                globalAutoEnabled = appMode == AppMode.AUTO_GUARD,
                onToggle = { onToggleRule(rule.id) },
                onClick = { onEditRule(rule) },
                onTestRun = { onRunRule(rule) }
            )
        }
    }
}

@Composable
private fun AppleDualModeCard(
    currentMode: AppMode,
    activeRuleCount: Int,
    onSelectMode: (AppMode) -> Unit
) {
    val tokens = LocalLeapTokens.current
    val isAuto = currentMode == AppMode.AUTO_GUARD
    val guardRunning by AutomationGuardService.isRunning.collectAsState()
    val statusDot = if (isAuto) tokens.accent else tokens.success

    LightCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(tokens.surfaceMuted),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isAuto) Icons.Rounded.AutoMode else Icons.Rounded.TouchApp,
                        contentDescription = null,
                        tint = tokens.textPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = currentMode.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = tokens.textPrimary
                        )
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(statusDot)
                        )
                    }
                    Text(
                        text = when {
                            isAuto && guardRunning -> "守护服务运行中 · 正在监听 $activeRuleCount 条规则"
                            isAuto -> "已开启全自动 · 等待系统启动守护服务"
                            else -> "零后台 · 守护服务已停止"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary
                    )
                }
            }

            // 经典 iOS UISegmentedControl 白色滑块
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(11.dp))
                    .background(tokens.controlFill)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                AppleSegmentItem(
                    selected = !isAuto,
                    title = "轻量手动",
                    onClick = { onSelectMode(AppMode.MANUAL_ONLY) },
                    modifier = Modifier.weight(1f)
                )
                AppleSegmentItem(
                    selected = isAuto,
                    title = "全自动守护",
                    onClick = { onSelectMode(AppMode.AUTO_GUARD) },
                    modifier = Modifier.weight(1f)
                )
            }

            Text(
                text = currentMode.description,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textSecondary
            )
        }
    }
}

@Composable
private fun AppleSegmentItem(
    selected: Boolean,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalLeapTokens.current
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(8.5.dp),
        color = if (selected) tokens.card else Color.Transparent,
        shadowElevation = if (selected) 1.5.dp else 0.dp
    ) {
        Box(
            modifier = Modifier.padding(vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) tokens.textPrimary else tokens.textSecondary
            )
        }
    }
}

@Composable
private fun AppleAutomationCard(
    workflow: Workflow,
    globalAutoEnabled: Boolean,
    onToggle: () -> Unit,
    onClick: () -> Unit,
    onTestRun: () -> Unit
) {
    val tokens = LocalLeapTokens.current
    val palette = CardPalette.fromKey(workflow.colorKey)
    val icon = WorkflowIcon.fromKey(workflow.iconKey)
    val effectiveAlpha = if (globalAutoEnabled && workflow.enabled) 1f else 0.62f

    LightCard(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .alpha(effectiveAlpha),
        cornerRadius = 18.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(palette.badgeBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon.vector,
                        contentDescription = null,
                        tint = palette.tint,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = workflow.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.textPrimary
                    )
                    Text(
                        text = workflow.lastRunSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary
                    )
                }
                Switch(
                    checked = workflow.enabled,
                    onCheckedChange = { onToggle() },
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = tokens.success,
                        checkedThumbColor = Color.White,
                        uncheckedTrackColor = tokens.controlFill,
                        uncheckedBorderColor = Color.Transparent,
                        uncheckedThumbColor = Color.White
                    )
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(tokens.surfaceMuted)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                workflow.triggers.forEach { trigger ->
                    RuleLine(prefix = "当", text = trigger.summary())
                }
                workflow.constraints.forEach { constraint ->
                    RuleLine(prefix = "且", text = constraint.summary())
                }
                RuleLine(
                    prefix = "则",
                    text = workflow.actions.joinToString(" → ") { it.title() }
                )
            }

            HorizontalDivider(thickness = 0.5.dp, color = tokens.border)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Surface(
                    onClick = onTestRun,
                    shape = CircleShape,
                    color = Color.Transparent
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = tokens.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "试运行",
                            style = MaterialTheme.typography.labelLarge,
                            color = tokens.accent
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RuleLine(
    prefix: String,
    text: String
) {
    val tokens = LocalLeapTokens.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = prefix,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = tokens.textSecondary
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = tokens.textPrimary,
            maxLines = 2
        )
    }
}
