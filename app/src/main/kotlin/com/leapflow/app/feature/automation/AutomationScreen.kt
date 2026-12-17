package com.leapflow.app.feature.automation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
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
        modifier = modifier
            .fillMaxSize()
            .background(tokens.canvas),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 114.dp),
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
                        text = "自动化与形态",
                        style = MaterialTheme.typography.displaySmall,
                        color = tokens.textPrimary
                    )
                    Text(
                        text = "手动极简与后台守护随时无缝切换",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary
                    )
                }

                Surface(
                    onClick = onCreateAutomation,
                    shape = CircleShape,
                    color = tokens.accent,
                    shadowElevation = 4.dp
                ) {
                    Box(
                        modifier = Modifier.size(38.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "新建自动化",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        item {
            DualModeSwitchCard(
                currentMode = appMode,
                activeRuleCount = activeCount,
                onSelectMode = onSelectMode
            )
        }

        item {
            SectionHeader(
                title = "自动触发规则",
                subtitle = if (appMode == AppMode.AUTO_GUARD) {
                    "已启用 $activeCount / ${automations.size} 条规则，正在守护监听"
                } else {
                    "当前为轻量手动形态，以下规则已挂起（零耗电）"
                }
            )
        }

        items(automations, key = { it.id }) { rule ->
            AutomationRuleCard(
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
private fun DualModeSwitchCard(
    currentMode: AppMode,
    activeRuleCount: Int,
    onSelectMode: (AppMode) -> Unit
) {
    val tokens = LocalLeapTokens.current
    val isAuto = currentMode == AppMode.AUTO_GUARD
    val highlight = if (isAuto) tokens.accent else tokens.success
    val shape = RoundedCornerShape(24.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 6.dp,
                shape = shape,
                ambientColor = highlight.copy(alpha = 0.14f),
                spotColor = highlight.copy(alpha = 0.14f)
            )
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        highlight.copy(alpha = 0.10f),
                        tokens.card
                    )
                )
            )
            .border(1.dp, highlight.copy(alpha = 0.28f), shape)
            .padding(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(highlight.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isAuto) Icons.Rounded.AutoMode else Icons.Rounded.TouchApp,
                        contentDescription = null,
                        tint = highlight,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column {
                    Text(
                        text = currentMode.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = tokens.textPrimary
                    )
                    Text(
                        text = if (isAuto) "活跃规则 $activeRuleCount 条 · 前台守护就绪" else currentMode.badge,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = highlight
                    )
                }
            }

            Text(
                text = currentMode.description,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textSecondary
            )

            // 白色柔和分段切换器
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(tokens.surfaceMuted)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ModeSegmentButton(
                    selected = !isAuto,
                    title = "轻量手动",
                    subtitle = "零后台",
                    activeColor = tokens.success,
                    onClick = { onSelectMode(AppMode.MANUAL_ONLY) },
                    modifier = Modifier.weight(1f)
                )
                ModeSegmentButton(
                    selected = isAuto,
                    title = "全自动守护",
                    subtitle = "监听触发",
                    activeColor = tokens.accent,
                    onClick = { onSelectMode(AppMode.AUTO_GUARD) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ModeSegmentButton(
    selected: Boolean,
    title: String,
    subtitle: String,
    activeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalLeapTokens.current
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) activeColor else Color.Transparent,
        shadowElevation = if (selected) 3.dp else 0.dp
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) Color.White else tokens.textSecondary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) Color.White.copy(alpha = 0.88f) else tokens.textMuted
            )
        }
    }
}

@Composable
private fun AutomationRuleCard(
    workflow: Workflow,
    globalAutoEnabled: Boolean,
    onToggle: () -> Unit,
    onClick: () -> Unit,
    onTestRun: () -> Unit
) {
    val tokens = LocalLeapTokens.current
    val palette = CardPalette.fromKey(workflow.colorKey)
    val icon = WorkflowIcon.fromKey(workflow.iconKey)
    val effectiveAlpha = if (globalAutoEnabled && workflow.enabled) 1f else 0.72f

    LightCard(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .alpha(effectiveAlpha)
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
                        .size(42.dp)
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
                        text = workflow.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.textPrimary
                    )
                    Text(
                        text = "状态：${workflow.lastRunSummary}",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textMuted
                    )
                }
                Switch(
                    checked = workflow.enabled,
                    onCheckedChange = { onToggle() },
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = tokens.accent,
                        checkedThumbColor = Color.White
                    )
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(tokens.surfaceMuted)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                workflow.triggers.forEach { trigger ->
                    RuleTagRow(prefix = "当", text = trigger.summary(), accent = palette.tint)
                }
                workflow.constraints.forEach { constraint ->
                    RuleTagRow(prefix = "且", text = constraint.summary(), accent = tokens.warning)
                }
                RuleTagRow(
                    prefix = "则",
                    text = workflow.actions.joinToString(" → ") { it.title() },
                    accent = tokens.success
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Surface(
                    onClick = onTestRun,
                    shape = CircleShape,
                    color = tokens.surfaceMuted,
                    border = BorderStroke(1.dp, tokens.border)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = tokens.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "立即试运行",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = tokens.textPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RuleTagRow(
    prefix: String,
    text: String,
    accent: Color
) {
    val tokens = LocalLeapTokens.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(accent.copy(alpha = 0.14f))
                .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            Text(
                text = prefix,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = tokens.textPrimary,
            maxLines = 2
        )
    }
}
