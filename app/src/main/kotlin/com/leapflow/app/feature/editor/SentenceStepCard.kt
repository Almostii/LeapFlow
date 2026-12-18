package com.leapflow.app.feature.editor

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.AltRoute
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.Http
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.leapflow.app.core.designsystem.components.AppIconImage
import com.leapflow.app.core.designsystem.components.LiquidGlassBox
import com.leapflow.app.core.designsystem.components.inferPackageFromUri
import com.leapflow.app.core.designsystem.theme.LocalLeapTokens
import com.leapflow.app.core.engine.ExternalIntentLauncher
import com.leapflow.app.core.model.ActionStep

/**
 * Apple Shortcuts 风格自然语言内联胶囊步骤卡片（Pure Light #F9F9F9 Liquid Glass）：
 * - 每一步呈现为一句顺口中文 + 可直接点击的浅蓝内联参数胶囊
 * - 隐藏原始 URI / 变量名 / 失败继续 / 上下排序等进阶项在展开箭头 (>) 内部
 * - 左侧自动展示真实 App 图标或彩色微圆角图标
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SentenceStepCard(
    step: ActionStep,
    index: Int,
    totalCount: Int,
    indentLevel: Int,
    isRunning: Boolean,
    onQuickEdit: (ActionStep) -> Unit,
    onUpdateStep: (ActionStep) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit
) {
    val tokens = LocalLeapTokens.current
    var expanded by remember(step.id) { mutableStateOf(false) }
    val isBlockMarker = step is ActionStep.ElseBranch ||
        step is ActionStep.EndIf ||
        step is ActionStep.EndRepeat

    val cardModifier = Modifier
        .fillMaxWidth()
        .padding(start = (indentLevel * 18).dp)

    LiquidGlassBox(
        modifier = cardModifier,
        cornerRadius = 16.dp,
        elevation = if (isRunning) 9.dp else 4.dp,
        topAlpha = if (isBlockMarker) 0.76f else 0.93f,
        bottomAlpha = if (isBlockMarker) 0.56f else 0.74f
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (isRunning) {
                        Modifier.background(tokens.accentSoft.copy(alpha = 0.22f))
                    } else {
                        Modifier
                    }
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onQuickEdit(step) }
                    .padding(horizontal = 12.dp, vertical = if (isBlockMarker) 8.dp else 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StepLeadingBadge(step = step)
                Spacer(modifier = Modifier.width(10.dp))

                // 严格垂直居中基线的自然语言主句子 + 紧凑内联蓝胶囊（无 48dp 隐形撑高）
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    NaturalLanguageSentence(
                        step = step,
                        onPillClick = { onQuickEdit(step) },
                        onToggleDnd = { enabled ->
                            if (step is ActionStep.SetDnd) onUpdateStep(step.copy(enabled = enabled))
                        }
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                // 右侧对齐操作组：展开/收起 + 删除，统一水平居中
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!isBlockMarker) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color(0xFFF4F7FC), Color(0xFFE6ECF6))
                                    )
                                )
                                .border(0.8.dp, Color(0xFFCCD7E6), CircleShape)
                                .clickable { expanded = !expanded },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (expanded) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.ChevronRight,
                                contentDescription = "展开高级选项",
                                tint = tokens.accent,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(tokens.controlFill)
                            .clickable(onClick = onDelete),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "删除步骤",
                            tint = tokens.textMuted,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }

            // 紧凑展开区：点击右侧箭头才展示技术摘要、编辑按钮与失败继续开关（排序改由长按卡片拖动完成）
            AnimatedVisibility(visible = expanded && !isBlockMarker) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(tokens.surfaceMuted.copy(alpha = 0.65f))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                    Text(
                        text = stepTechnicalSummary(step),
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            MiniPillAction(
                                icon = Icons.Rounded.Edit,
                                label = "编辑参数",
                                onClick = { onQuickEdit(step) }
                            )
                            if (index > 0) {
                                MiniPillAction(
                                    icon = Icons.Rounded.ArrowUpward,
                                    label = "上移",
                                    onClick = onMoveUp
                                )
                            }
                            if (index < totalCount - 1) {
                                MiniPillAction(
                                    icon = Icons.Rounded.ArrowDownward,
                                    label = "下移",
                                    onClick = onMoveDown
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "失败继续",
                                style = MaterialTheme.typography.labelMedium,
                                color = tokens.textSecondary
                            )
                            Switch(
                                checked = step.continueOnError,
                                onCheckedChange = { checked ->
                                    onUpdateStep(withContinueOnError(step, checked))
                                },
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
        }
    }
}

/**
 * 居中带箭头小短线（↓）：连接相邻两张步骤卡片，直观标示执行顺序与数据流向。
 */
@Composable
fun StepArrowConnector(
    isDataConnected: Boolean = false
) {
    val tokens = LocalLeapTokens.current
    val arrowColor = if (isDataConnected) {
        tokens.accent.copy(alpha = 0.72f)
    } else {
        tokens.textMuted.copy(alpha = 0.48f)
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(22.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(width = 14.dp, height = 18.dp)) {
            val cx = size.width / 2f
            val topY = 1.dp.toPx()
            val tipY = size.height - 2.dp.toPx()
            val strokePx = 1.5.dp.toPx()
            val headHalf = 3.5.dp.toPx()
            drawLine(
                color = arrowColor,
                start = Offset(cx, topY),
                end = Offset(cx, tipY - 1.dp.toPx()),
                strokeWidth = strokePx,
                cap = StrokeCap.Round
            )
            val head = Path().apply {
                moveTo(cx - headHalf, tipY - headHalf)
                lineTo(cx, tipY)
                lineTo(cx + headHalf, tipY - headHalf)
            }
            drawPath(
                path = head,
                color = arrowColor,
                style = Stroke(
                    width = strokePx,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }
    }
}

/** 判断相邻两张卡片是否存在上一步 → 下一步的数据流动。 */
fun stepsAreDataConnected(prev: ActionStep, next: ActionStep): Boolean {
    val prevProducesOutput = prev is ActionStep.PromptInput ||
        prev is ActionStep.ChooseOption ||
        prev is ActionStep.GetDeviceInfo ||
        prev is ActionStep.TextTransform ||
        prev is ActionStep.MathEval ||
        prev is ActionStep.ReadValue ||
        prev is ActionStep.HttpRequest
    if (!prevProducesOutput) return false
    val rawNextText = when (next) {
        is ActionStep.OpenUri -> next.uri
        is ActionStep.SendNotification -> "${next.notifyTitle} ${next.contentTemplate}"
        is ActionStep.ShowMessage -> "${next.title} ${next.messageTemplate}"
        is ActionStep.WriteClipboard -> next.textTemplate
        is ActionStep.SystemShare -> next.textTemplate
        is ActionStep.SpeakText -> next.textTemplate
        is ActionStep.UiInputText -> next.textTemplate
        is ActionStep.IfStart -> "${next.leftTemplate} ${next.rightTemplate}"
        is ActionStep.RepeatStart -> next.countTemplate
        is ActionStep.TextTransform -> "${next.sourceTemplate} ${next.arg1} ${next.arg2}"
        is ActionStep.MathEval -> next.expressionTemplate
        is ActionStep.StoreValue -> "${next.key} ${next.valueTemplate}"
        is ActionStep.HttpRequest -> "${next.url} ${next.bodyTemplate}"
        else -> ""
    }
    return rawNextText.contains("{{")
}

@Composable
private fun StepLeadingBadge(step: ActionStep) {
    val appPkg = when (step) {
        is ActionStep.OpenApp -> step.packageName
        is ActionStep.OpenActivity -> step.packageName
        is ActionStep.OpenUri -> inferPackageFromUri(step.uri)
        else -> null
    }
    if (!appPkg.isNullOrBlank()) {
        AppIconImage(
            packageName = appPkg,
            fallbackLabel = step.title(),
            size = 26.dp,
            cornerRadius = 7.dp
        )
        return
    }
    val (icon, bgColor) = stepBadgeVisual(step)
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(bgColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(15.dp)
        )
    }
}

private fun stepBadgeVisual(step: ActionStep): Pair<ImageVector, Color> = when (step) {
    is ActionStep.OpenApp, is ActionStep.OpenActivity, is ActionStep.AppShortcut -> Icons.Rounded.Bolt to Color(0xFF007AFF)
    is ActionStep.OpenUri -> when {
        step.uri.startsWith("tel:", true) -> Icons.Rounded.Phone to Color(0xFF34C759)
        step.uri.startsWith("http", true) -> Icons.Rounded.Public to Color(0xFF0A84FF)
        else -> Icons.Rounded.Navigation to Color(0xFF007AFF)
    }
    is ActionStep.PromptInput -> Icons.Rounded.TextFields to Color(0xFF5856D6)
    is ActionStep.ChooseOption -> Icons.AutoMirrored.Rounded.List to Color(0xFF5856D6)
    is ActionStep.SetBrightness -> Icons.Rounded.Brightness6 to Color(0xFFFF9500)
    is ActionStep.SetVolume -> Icons.AutoMirrored.Rounded.VolumeUp to Color(0xFFAF52DE)
    is ActionStep.SetDnd -> Icons.Rounded.DoNotDisturbOn to Color(0xFF5856D6)
    is ActionStep.SetRingerMode -> Icons.AutoMirrored.Rounded.VolumeUp to Color(0xFFFF3B30)
    is ActionStep.ToggleFlashlight -> Icons.Rounded.FlashlightOn to Color(0xFFFF9500)
    is ActionStep.MediaControl -> Icons.Rounded.MusicNote to Color(0xFFFF2D55)
    is ActionStep.DisplayControl -> Icons.Rounded.ScreenRotation to Color(0xFF32ADE6)
    is ActionStep.Vibrate -> Icons.Rounded.Vibration to Color(0xFF8E8E93)
    is ActionStep.Delay -> Icons.Rounded.HourglassBottom to Color(0xFF8E8E93)
    is ActionStep.SendNotification -> Icons.Rounded.Notifications to Color(0xFFFF3B30)
    is ActionStep.ShowMessage -> Icons.Rounded.Info to Color(0xFF007AFF)
    is ActionStep.WriteClipboard -> Icons.Rounded.ContentPaste to Color(0xFF34C759)
    is ActionStep.SystemShare -> Icons.Rounded.Share to Color(0xFF007AFF)
    is ActionStep.SetAlarmTimer -> Icons.Rounded.Alarm to Color(0xFFFF9500)
    is ActionStep.SpeakText -> Icons.Rounded.RecordVoiceOver to Color(0xFF30B0C7)
    is ActionStep.GetDeviceInfo -> Icons.Rounded.Smartphone to Color(0xFF636366)
    is ActionStep.HttpRequest -> Icons.Rounded.Http to Color(0xFF007AFF)
    is ActionStep.UiWaitAndClick, is ActionStep.UiGesture, is ActionStep.UiGlobalAction, is ActionStep.UiInputText ->
        Icons.Rounded.TouchApp to Color(0xFF007AFF)
    is ActionStep.IfStart, is ActionStep.ElseBranch, is ActionStep.EndIf -> Icons.AutoMirrored.Rounded.AltRoute to Color(0xFF636366)
    is ActionStep.RepeatStart, is ActionStep.EndRepeat -> Icons.Rounded.Repeat to Color(0xFF636366)
    is ActionStep.StopWorkflow -> Icons.Rounded.StopCircle to Color(0xFF8E8E93)
    is ActionStep.RunWorkflow -> Icons.Rounded.Bolt to Color(0xFF007AFF)
    is ActionStep.TextTransform -> Icons.Rounded.TextFields to Color(0xFFFF9500)
    is ActionStep.MathEval -> Icons.Rounded.Calculate to Color(0xFF34C759)
    is ActionStep.StoreValue, is ActionStep.ReadValue -> Icons.Rounded.Save to Color(0xFF5856D6)
}

@Composable
private fun NaturalLanguageSentence(
    step: ActionStep,
    onPillClick: () -> Unit,
    onToggleDnd: (Boolean) -> Unit
) {
    when (step) {
        is ActionStep.OpenApp -> {
            SentenceText("打开")
            InlineParamPill(step.appName, onPillClick)
        }

        is ActionStep.OpenActivity -> {
            SentenceText("直达页面")
            InlineParamPill(step.label, onPillClick)
        }

        is ActionStep.AppShortcut -> {
            SentenceText("运行快捷方式")
            InlineParamPill(step.label, onPillClick)
        }

        is ActionStep.OpenUri -> {
            val lower = step.uri.trim().lowercase()
            when {
                lower.startsWith("baidumap://map/direction") -> {
                    val dest = extractFriendlyUriParam(step.uri, "destination") ?: step.label
                    SentenceText("百度驾车导航到")
                    InlineParamPill(prettyTemplateToken(dest), onPillClick)
                }
                lower.startsWith("baidumap://map/navi") -> {
                    val q = extractFriendlyUriParam(step.uri, "query") ?: step.label
                    SentenceText("百度直接导航到")
                    InlineParamPill(prettyTemplateToken(q), onPillClick)
                }
                lower.startsWith("androidamap://keywordnavi") -> {
                    val kw = extractFriendlyUriParam(step.uri, "keyword") ?: step.label
                    SentenceText("高德导航到")
                    InlineParamPill(prettyTemplateToken(kw), onPillClick)
                }
                lower.startsWith("tel:") -> {
                    SentenceText("拨打电话")
                    InlineParamPill(step.uri.removePrefix("tel:"), onPillClick)
                }
                lower.startsWith("http://") || lower.startsWith("https://") -> {
                    val host = runCatching { Uri.parse(step.uri).host }.getOrNull().orEmpty().ifBlank { step.uri }
                    SentenceText("打开网页")
                    InlineParamPill(host, onPillClick)
                }
                else -> {
                    SentenceText("打开")
                    InlineParamPill(step.label, onPillClick)
                }
            }
        }

        is ActionStep.PromptInput -> {
            SentenceText("询问")
            InlineParamPill(step.title, onPillClick)
        }

        is ActionStep.ChooseOption -> {
            SentenceText("从菜单")
            InlineParamPill(step.optionsCsv.replace(",", " / "), onPillClick)
            SentenceText("中选择")
        }

        is ActionStep.SetBrightness -> {
            SentenceText("将屏幕亮度设为")
            InlineParamPill("${step.percent}%", onPillClick)
        }

        is ActionStep.SetVolume -> {
            SentenceText("将")
            InlineParamPill(step.streamLabel, onPillClick)
            SentenceText("音量设为")
            InlineParamPill("${step.percent}%", onPillClick)
        }

        is ActionStep.SetDnd -> {
            InlineParamPill(if (step.enabled) "开启" else "关闭") {
                onToggleDnd(!step.enabled)
            }
            SentenceText("勿扰模式")
        }

        is ActionStep.SetRingerMode -> {
            val label = when (step.mode.uppercase()) {
                "SILENT" -> "静音"
                "VIBRATE" -> "震动"
                else -> "响铃"
            }
            SentenceText("将铃声设为")
            InlineParamPill(label, onPillClick)
        }

        is ActionStep.ToggleFlashlight -> {
            SentenceText("切换手电筒开关")
        }

        is ActionStep.MediaControl -> {
            val label = when (step.command.uppercase()) {
                "NEXT" -> "下一曲"
                "PREVIOUS" -> "上一曲"
                "STOP" -> "停止播放"
                else -> "播放 / 暂停"
            }
            SentenceText("音乐控制")
            InlineParamPill(label, onPillClick)
        }

        is ActionStep.DisplayControl -> {
            val label = when (step.mode.uppercase()) {
                "AUTO_BRIGHTNESS_ON" -> "开启自动亮度"
                "AUTO_BRIGHTNESS_OFF" -> "关闭自动亮度"
                "LOCK_PORTRAIT" -> "锁定竖屏"
                "LOCK_LANDSCAPE" -> "锁定横屏"
                else -> "切换自动旋转"
            }
            SentenceText("显示控制")
            InlineParamPill(label, onPillClick)
        }

        is ActionStep.Delay -> {
            val secLabel = if (step.millis >= 1000L && step.millis % 1000L == 0L) {
                "${step.millis / 1000L} 秒"
            } else {
                "${step.millis / 1000.0} 秒"
            }
            SentenceText("等待")
            InlineParamPill(secLabel, onPillClick)
        }

        is ActionStep.Vibrate -> {
            SentenceText("震动")
            InlineParamPill("${step.durationMs} 毫秒", onPillClick)
        }

        is ActionStep.SendNotification -> {
            SentenceText("显示")
            InlineParamPill(prettyTemplateToken(step.notifyTitle), onPillClick)
            SentenceText("通知")
        }

        is ActionStep.ShowMessage -> {
            SentenceText("弹窗显示")
            InlineParamPill(prettyTemplateToken(step.messageTemplate.ifBlank { step.title }), onPillClick)
        }

        is ActionStep.WriteClipboard -> {
            SentenceText("将")
            InlineParamPill(prettyTemplateToken(step.textTemplate), onPillClick)
            SentenceText("拷贝到剪贴板")
        }

        is ActionStep.SystemShare -> {
            SentenceText("分享")
            InlineParamPill(prettyTemplateToken(step.textTemplate), onPillClick)
        }

        is ActionStep.SetAlarmTimer -> {
            if (step.mode.equals("ALARM", ignoreCase = true)) {
                SentenceText("设定")
                InlineParamPill("%02d:%02d".format(step.hourOrSeconds.coerceIn(0, 23), step.minute.coerceIn(0, 59)), onPillClick)
                SentenceText("闹钟")
            } else {
                val timeStr = if (step.hourOrSeconds >= 60 && step.hourOrSeconds % 60 == 0) {
                    "${step.hourOrSeconds / 60} 分钟"
                } else {
                    "${step.hourOrSeconds} 秒"
                }
                SentenceText("开启")
                InlineParamPill(timeStr, onPillClick)
                SentenceText("倒计时")
            }
        }

        is ActionStep.SpeakText -> {
            SentenceText("朗读")
            InlineParamPill(prettyTemplateToken(step.textTemplate), onPillClick)
        }

        is ActionStep.GetDeviceInfo -> {
            val metricLabel = when (step.metric.uppercase()) {
                "BATTERY_LEVEL" -> "当前电量"
                "IS_CHARGING" -> "充电状态"
                "DATE_TIME" -> "当前时间"
                "TIMESTAMP" -> "时间戳"
                "CLIPBOARD" -> "剪贴板文本"
                "CURRENT_APP" -> "当前应用"
                else -> step.metric
            }
            SentenceText("获取设备")
            InlineParamPill(metricLabel, onPillClick)
        }

        is ActionStep.IfStart -> {
            val opLabel = when (step.operator.uppercase()) {
                "EQUALS", "==" -> "等于"
                "NOT_EQUALS", "!=" -> "不等于"
                "CONTAINS" -> "包含"
                "NOT_CONTAINS" -> "不包含"
                "STARTS_WITH" -> "开头是"
                "ENDS_WITH" -> "结尾是"
                "REGEX" -> "匹配正则"
                "GT", ">" -> "大于"
                "GTE", ">=" -> "大于等于"
                "LT", "<" -> "小于"
                "LTE", "<=" -> "小于等于"
                "IS_EMPTY" -> "为空"
                "NOT_EMPTY" -> "不为空"
                else -> step.operator
            }
            SentenceText("如果")
            InlineParamPill(prettyTemplateToken(step.leftTemplate), onPillClick)
            InlineParamPill(opLabel, onPillClick)
            if (step.operator.uppercase() !in listOf("IS_EMPTY", "NOT_EMPTY")) {
                InlineParamPill(step.rightTemplate.ifBlank { "目标值" }, onPillClick)
            }
        }

        is ActionStep.ElseBranch -> SentenceText("否则")
        is ActionStep.EndIf -> SentenceText("结束如果")

        is ActionStep.RepeatStart -> {
            SentenceText("重复")
            InlineParamPill("${step.countTemplate} 次", onPillClick)
        }

        is ActionStep.EndRepeat -> SentenceText("结束重复")

        is ActionStep.StopWorkflow -> {
            SentenceText("停止此快捷指令")
        }

        is ActionStep.RunWorkflow -> {
            SentenceText("运行快捷指令")
            InlineParamPill(step.targetWorkflowName, onPillClick)
        }

        is ActionStep.TextTransform -> {
            val opLabel = when (step.operation.uppercase()) {
                "TRIM" -> "去首尾空格"
                "REPLACE" -> "文本替换"
                "REGEX_REPLACE" -> "正则替换"
                "REGEX_EXTRACT" -> "正则提取"
                "URL_ENCODE" -> "URL 编码"
                "URL_DECODE" -> "URL 解码"
                "BASE64_ENCODE" -> "Base64 编码"
                "BASE64_DECODE" -> "Base64 解码"
                "SHA256" -> "SHA-256"
                "UPPER" -> "转大写"
                "LOWER" -> "转小写"
                "LENGTH" -> "统计字数"
                "SPLIT_FIRST" -> "取分隔首段"
                "SPLIT_LINE" -> "取指定行"
                else -> step.operation
            }
            SentenceText("对")
            InlineParamPill(prettyTemplateToken(step.sourceTemplate), onPillClick)
            SentenceText("执行")
            InlineParamPill(opLabel, onPillClick)
        }

        is ActionStep.MathEval -> {
            SentenceText("计算")
            InlineParamPill(prettyTemplateToken(step.expressionTemplate), onPillClick)
        }

        is ActionStep.StoreValue -> {
            SentenceText("保存")
            InlineParamPill(prettyTemplateToken(step.valueTemplate), onPillClick)
            SentenceText("到本地")
            InlineParamPill(step.key, onPillClick)
        }

        is ActionStep.ReadValue -> {
            SentenceText("读取本地存储")
            InlineParamPill(step.key, onPillClick)
        }

        is ActionStep.HttpRequest -> {
            SentenceText("请求接口")
            InlineParamPill(step.label.ifBlank { step.url }, onPillClick)
        }

        is ActionStep.UiWaitAndClick -> {
            SentenceText("等待并点击")
            InlineParamPill(step.targetText, onPillClick)
        }

        is ActionStep.UiGesture -> {
            SentenceText("手势滑动")
            InlineParamPill(step.gestureLabel, onPillClick)
        }

        is ActionStep.UiGlobalAction -> {
            val label = when (step.actionType.uppercase()) {
                "BACK" -> "返回"
                "HOME" -> "回到桌面"
                "RECENTS" -> "最近任务"
                "NOTIFICATIONS" -> "下拉通知栏"
                "QUICK_SETTINGS" -> "控制中心"
                "SPLIT_SCREEN" -> "分屏"
                "LOCK_SCREEN" -> "锁屏"
                "TAKE_SCREENSHOT" -> "截屏"
                else -> step.actionType
            }
            SentenceText("执行系统动作")
            InlineParamPill(label, onPillClick)
        }

        is ActionStep.UiInputText -> {
            SentenceText("输入文字")
            InlineParamPill(prettyTemplateToken(step.textTemplate), onPillClick)
        }
    }
}

@Composable
private fun SentenceText(text: String) {
    val tokens = LocalLeapTokens.current
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = tokens.textPrimary
    )
}

@Composable
private fun InlineParamPill(
    label: String,
    onClick: () -> Unit
) {
    val tokens = LocalLeapTokens.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(tokens.accentSoft)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = label.ifBlank { "点击填写" },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium,
            color = tokens.accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MiniPillAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val tokens = LocalLeapTokens.current
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(tokens.card)
            .border(0.6.dp, tokens.border, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tokens.textPrimary,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = tokens.textPrimary
        )
    }
}

fun prettyTemplateToken(raw: String): String {
    val trimmed = raw.trim()
    return when (trimmed) {
        "{{last_output}}" -> "上一步结果"
        "{{clipboard}}" -> "剪贴板"
        "{{shared_text}}" -> "分享文本"
        "{{input}}", "{{input|urlencode}}" -> "输入内容"
        "{{dest}}", "{{dest|urlencode}}" -> "输入的目的地"
        "{{place}}", "{{place|urlencode}}" -> "选择的地点"
        "{{choice}}", "{{choice|urlencode}}" -> "菜单选择项"
        "{{battery}}" -> "当前电量"
        else -> trimmed
            .replace("{{last_output}}", "上一步结果")
            .replace("{{clipboard}}", "剪贴板")
            .replace("{{shared_text}}", "分享文本")
            .replace("|urlencode", "")
    }
}

fun extractFriendlyUriParam(uri: String, key: String): String? {
    val match = Regex("[?&]${Regex.escape(key)}=([^&#]+)").find(uri) ?: return null
    val rawVal = match.groupValues[1]
    val androidDecoded = runCatching { Uri.decode(rawVal) }.getOrNull()
    if (androidDecoded != null) return androidDecoded
    return runCatching {
        java.net.URLDecoder.decode(rawVal.replace("+", "%2B"), Charsets.UTF_8.name())
    }.getOrDefault(rawVal)
}

fun replaceFriendlyUriParam(uri: String, key: String, newValue: String): String {
    val encodedValue = encodeUriParamPreservingTemplates(newValue)
    val regex = Regex("([?&])${Regex.escape(key)}=[^&#]*")
    return if (regex.containsMatchIn(uri)) {
        val safeVal = Regex.escapeReplacement(encodedValue)
        regex.replaceFirst(uri, "${'$'}1$key=$safeVal")
    } else {
        val fragmentIdx = uri.indexOf('#')
        val base = if (fragmentIdx >= 0) uri.substring(0, fragmentIdx) else uri
        val fragment = if (fragmentIdx >= 0) uri.substring(fragmentIdx) else ""
        val sep = if (base.contains("?")) "&" else "?"
        "$base$sep$key=$encodedValue$fragment"
    }
}

private val templateTokenRegex =
    Regex("\\{\\{\\s*([a-zA-Z0-9_.-]+)\\s*(?:\\|\\s*([a-zA-Z]+)\\s*)?\\}\\}")

/**
 * 编码查询参数值中的静态字面量（防止 &、#、+、=、空格等破坏深链查询结构），
 * 同时保留 `{{var}}` 占位符，并自动为裸占位符补上 `|urlencode` 过滤器。
 */
internal fun encodeUriParamPreservingTemplates(raw: String): String {
    if (raw.isEmpty()) return ""
    val out = StringBuilder(raw.length + 16)
    var cursor = 0
    for (match in templateTokenRegex.findAll(raw)) {
        if (match.range.first > cursor) {
            out.append(ExternalIntentLauncher.percentEncodeUtf8(raw.substring(cursor, match.range.first)))
        }
        val varName = match.groupValues[1]
        val filter = match.groupValues[2]
        if (filter.isBlank()) {
            out.append("{{").append(varName).append("|urlencode}}")
        } else {
            out.append("{{").append(varName).append("|").append(filter).append("}}")
        }
        cursor = match.range.last + 1
    }
    if (cursor < raw.length) {
        out.append(ExternalIntentLauncher.percentEncodeUtf8(raw.substring(cursor)))
    }
    return out.toString()
}

private fun stepTechnicalSummary(step: ActionStep): String = when (step) {
    is ActionStep.OpenUri -> "底层链接：${step.uri}"
    is ActionStep.OpenApp -> "应用包名：${step.packageName}"
    is ActionStep.OpenActivity -> "页面组件：${step.packageName}/${step.activityName.substringAfterLast('.')}"
    is ActionStep.PromptInput -> "输入结果存入变量 {{${step.saveToVar}}}"
    is ActionStep.ChooseOption -> "选中项存入变量 {{${step.saveToVar}}}"
    is ActionStep.TextTransform -> "输出存入 {{${step.saveToVar}}} · 参数：${step.arg1.ifBlank { "无" }}"
    is ActionStep.MathEval -> "结果存入 {{${step.saveToVar}}}"
    is ActionStep.ReadValue -> "读取键「${step.key}」存入 {{${step.saveToVar}}}"
    is ActionStep.GetDeviceInfo -> "读取结果存入 {{${step.saveToVar}}}"
    is ActionStep.SendNotification -> "通知正文：${step.contentTemplate}"
    else -> step.detail()
}

private fun withContinueOnError(step: ActionStep, value: Boolean): ActionStep = when (step) {
    is ActionStep.OpenApp -> step.copy(continueOnError = value)
    is ActionStep.OpenActivity -> step.copy(continueOnError = value)
    is ActionStep.AppShortcut -> step.copy(continueOnError = value)
    is ActionStep.MediaControl -> step.copy(continueOnError = value)
    is ActionStep.DisplayControl -> step.copy(continueOnError = value)
    is ActionStep.SendNotification -> step.copy(continueOnError = value)
    is ActionStep.PromptInput -> step.copy(continueOnError = value)
    is ActionStep.ChooseOption -> step.copy(continueOnError = value)
    is ActionStep.OpenUri -> step.copy(continueOnError = value)
    is ActionStep.Delay -> step.copy(continueOnError = value)
    is ActionStep.UiWaitAndClick -> step.copy(continueOnError = value)
    is ActionStep.UiGesture -> step.copy(continueOnError = value)
    is ActionStep.UiGlobalAction -> step.copy(continueOnError = value)
    is ActionStep.UiInputText -> step.copy(continueOnError = value)
    is ActionStep.SetRingerMode -> step.copy(continueOnError = value)
    is ActionStep.Vibrate -> step.copy(continueOnError = value)
    is ActionStep.WriteClipboard -> step.copy(continueOnError = value)
    is ActionStep.SetBrightness -> step.copy(continueOnError = value)
    is ActionStep.SetVolume -> step.copy(continueOnError = value)
    is ActionStep.SetDnd -> step.copy(continueOnError = value)
    is ActionStep.ToggleFlashlight -> step.copy(continueOnError = value)
    is ActionStep.HttpRequest -> step.copy(continueOnError = value)
    is ActionStep.ShowMessage -> step.copy(continueOnError = value)
    is ActionStep.IfStart -> step.copy(continueOnError = value)
    is ActionStep.ElseBranch -> step.copy(continueOnError = value)
    is ActionStep.EndIf -> step.copy(continueOnError = value)
    is ActionStep.RepeatStart -> step.copy(continueOnError = value)
    is ActionStep.EndRepeat -> step.copy(continueOnError = value)
    is ActionStep.StopWorkflow -> step.copy(continueOnError = value)
    is ActionStep.RunWorkflow -> step.copy(continueOnError = value)
    is ActionStep.TextTransform -> step.copy(continueOnError = value)
    is ActionStep.MathEval -> step.copy(continueOnError = value)
    is ActionStep.StoreValue -> step.copy(continueOnError = value)
    is ActionStep.ReadValue -> step.copy(continueOnError = value)
    is ActionStep.SystemShare -> step.copy(continueOnError = value)
    is ActionStep.SetAlarmTimer -> step.copy(continueOnError = value)
    is ActionStep.SpeakText -> step.copy(continueOnError = value)
    is ActionStep.GetDeviceInfo -> step.copy(continueOnError = value)
}
