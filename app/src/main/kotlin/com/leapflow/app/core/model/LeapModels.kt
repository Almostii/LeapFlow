package com.leapflow.app.core.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DirectionsTransit
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Http
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.Work
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class SideKeyMode(val title: String, val shortLabel: String, val description: String) {
    QUICK_SHEET(
        title = "呼出捷跃液态面板",
        shortLabel = "呼出面板",
        description = "不切走当前前台应用，在画面底部浮出半透明毛玻璃指令面板，适合一键选多项。"
    ),
    DIRECT_WORKFLOW(
        title = "静默直达指定指令",
        shortLabel = "静默直达",
        description = "按下侧键零界面盲操执行下方绑定的单条快捷指令（含交互步骤时仅弹出轻量输入框）。"
    ),
    OPEN_MAIN(
        title = "打开 LeapFlow 主界面",
        shortLabel = "打开主页",
        description = "与点击桌面图标一致，直接进入完整快捷指令管理页。"
    )
}

enum class AppMode(val title: String, val badge: String, val description: String) {
    MANUAL_ONLY(
        title = "轻量手动形态",
        badge = "零后台 · 极省电",
        description = "仅响应物理侧键、直达槽位与桌面快捷方式，彻底关闭后台监听服务。"
    ),
    AUTO_GUARD(
        title = "全自动守护形态",
        badge = "守护运行中",
        description = "开启轻量前台守护服务，按启用规则自动响应蓝牙、Wi-Fi、定时与通知触发。"
    )
}

enum class WorkflowIcon(val key: String, val label: String, val vector: ImageVector) {
    BOLT("bolt", "闪电", Icons.Rounded.Bolt),
    NAVIGATION("navigation", "导航", Icons.Rounded.Navigation),
    TRANSIT("transit", "乘车", Icons.Rounded.DirectionsTransit),
    SCAN("scan", "扫码", Icons.Rounded.QrCodeScanner),
    SPARKLES("sparkles", "AI", Icons.Rounded.AutoAwesome),
    FLASHLIGHT("flashlight", "手电筒", Icons.Rounded.FlashlightOn),
    BLUETOOTH("bluetooth", "蓝牙", Icons.Rounded.Bluetooth),
    WIFI("wifi", "Wi-Fi", Icons.Rounded.Wifi),
    NOTIFY("notify", "通知", Icons.Rounded.NotificationsActive),
    SCHEDULE("schedule", "定时", Icons.Rounded.Schedule),
    HOME("home", "回家", Icons.Rounded.Home),
    WORK("work", "办公", Icons.Rounded.Work),
    NIGHT("night", "免打扰", Icons.Rounded.DarkMode),
    MUTE("mute", "静音", Icons.AutoMirrored.Rounded.VolumeOff),
    BRIGHTNESS("brightness", "亮度", Icons.Rounded.BrightnessHigh),
    BOT("bot", "智能体", Icons.Rounded.SmartToy),
    TAP("tap", "触控", Icons.Rounded.TouchApp),
    HTTP("http", "接口", Icons.Rounded.Http),
    ROCKET("rocket", "极速", Icons.Rounded.RocketLaunch);

    companion object {
        fun fromKey(key: String): WorkflowIcon = entries.firstOrNull { it.key == key } ?: BOLT
    }
}

@Serializable
data class Workflow(
    val id: String,
    val name: String,
    val subtitle: String = "",
    val category: String = "出行",
    val iconKey: String = "bolt",
    val colorKey: String = "cobalt",
    val enabled: Boolean = true,
    val showInQuickSheet: Boolean = true,
    val sortOrder: Int = 0,
    val triggers: List<TriggerConfig> = emptyList(),
    val constraints: List<ConstraintConfig> = emptyList(),
    val actions: List<ActionStep> = emptyList(),
    val lastRunSummary: String = "尚未运行"
) {
    val isAutomation: Boolean get() = triggers.isNotEmpty()
}

@Serializable
sealed interface TriggerConfig {
    fun summary(): String

    @Serializable
    @SerialName("bluetooth")
    data class Bluetooth(
        val deviceName: String,
        val onConnect: Boolean = true
    ) : TriggerConfig {
        override fun summary(): String =
            if (onConnect) "连上蓝牙「$deviceName」" else "断开蓝牙「$deviceName」"
    }

    @Serializable
    @SerialName("wifi")
    data class Wifi(
        val ssid: String,
        val onConnect: Boolean = true
    ) : TriggerConfig {
        override fun summary(): String =
            if (onConnect) "连上 Wi-Fi「$ssid」" else "离开 Wi-Fi「$ssid」"
    }

    @Serializable
    @SerialName("schedule")
    data class Schedule(
        val timeText: String,
        val repeatLabel: String = "工作日"
    ) : TriggerConfig {
        override fun summary(): String = "$repeatLabel $timeText"
    }

    @Serializable
    @SerialName("battery")
    data class Battery(val description: String) : TriggerConfig {
        override fun summary(): String = description
    }

    @Serializable
    @SerialName("notification")
    data class Notification(
        val appName: String,
        val keyword: String
    ) : TriggerConfig {
        override fun summary(): String = "收到 $appName 含「$keyword」通知"
    }
}

@Serializable
sealed interface ConstraintConfig {
    fun summary(): String

    @Serializable
    @SerialName("time_range")
    data class TimeRange(val start: String, val end: String) : ConstraintConfig {
        override fun summary(): String = "时间在 $start–$end"
    }

    @Serializable
    @SerialName("screen_state")
    data class ScreenState(val mustBeUnlocked: Boolean) : ConstraintConfig {
        override fun summary(): String = if (mustBeUnlocked) "仅屏幕解锁时" else "仅锁屏时"
    }
}

@Serializable
sealed interface ActionStep {
    val id: String
    val continueOnError: Boolean

    fun title(): String
    fun detail(): String
    fun tag(): String

    /** 是否需要在有 UI 宿主（弹窗）的界面中执行 */
    val requiresRuntimeUi: Boolean get() = false

    /** 是否会拉起外部应用 / 深链，用于透明面板延迟收起判断 */
    val launchesExternalUi: Boolean get() = false

    @Serializable
    @SerialName("open_app")
    data class OpenApp(
        override val id: String,
        val appName: String,
        val packageName: String,
        override val continueOnError: Boolean = false
    ) : ActionStep {
        override val launchesExternalUi: Boolean get() = true
        override fun title() = "打开应用 · $appName"
        override fun detail() = packageName
        override fun tag() = "应用"
    }

    @Serializable
    @SerialName("open_activity")
    data class OpenActivity(
        override val id: String,
        val label: String,
        val packageName: String,
        val activityName: String,
        override val continueOnError: Boolean = false
    ) : ActionStep {
        override val launchesExternalUi: Boolean get() = true
        override fun title() = "深层直达 · $label"
        override fun detail() = "$packageName / ${activityName.substringAfterLast('.')}"
        override fun tag() = "深层直达"
    }

    @Serializable
    @SerialName("app_shortcut")
    data class AppShortcut(
        override val id: String,
        val label: String,
        val intentUri: String,
        override val continueOnError: Boolean = false
    ) : ActionStep {
        override val launchesExternalUi: Boolean get() = true
        override fun title() = "官方快捷方式 · $label"
        override fun detail() = "原生 ACTION_CREATE_SHORTCUT 0 延迟直达"
        override fun tag() = "快捷方式"
    }

    @Serializable
    @SerialName("media_control")
    data class MediaControl(
        override val id: String,
        val command: String, // PLAY_PAUSE, NEXT, PREVIOUS, STOP
        override val continueOnError: Boolean = false
    ) : ActionStep {
        override fun title() = when (command) {
            "NEXT" -> "媒体控制 · 下一曲"
            "PREVIOUS" -> "媒体控制 · 上一曲"
            "STOP" -> "媒体控制 · 停止播放"
            else -> "媒体控制 · 播放 / 暂停"
        }
        override fun detail() = "适配当前正在播放的音乐或播客应用"
        override fun tag() = "媒体"
    }

    @Serializable
    @SerialName("display_control")
    data class DisplayControl(
        override val id: String,
        val mode: String, // AUTO_BRIGHTNESS_ON, AUTO_BRIGHTNESS_OFF, AUTO_ROTATE_TOGGLE, LOCK_PORTRAIT, LOCK_LANDSCAPE
        override val continueOnError: Boolean = false
    ) : ActionStep {
        override fun title() = when (mode) {
            "AUTO_BRIGHTNESS_ON" -> "显示 · 开启自动亮度"
            "AUTO_BRIGHTNESS_OFF" -> "显示 · 关闭自动亮度"
            "LOCK_PORTRAIT" -> "显示 · 锁定竖屏"
            "LOCK_LANDSCAPE" -> "显示 · 锁定横屏"
            else -> "显示 · 切换自动旋转"
        }
        override fun detail() = "系统显示与方向控制"
        override fun tag() = "显示"
    }

    @Serializable
    @SerialName("send_notification")
    data class SendNotification(
        override val id: String,
        @SerialName("title") val notifyTitle: String,
        val contentTemplate: String,
        override val continueOnError: Boolean = false
    ) : ActionStep {
        override fun title() = "发送本地通知 · $notifyTitle"
        override fun detail() = contentTemplate
        override fun tag() = "通知"
    }

    @Serializable
    @SerialName("prompt_input")
    data class PromptInput(
        override val id: String,
        val title: String,
        val hint: String = "请输入内容",
        val saveToVar: String = "input",
        override val continueOnError: Boolean = false
    ) : ActionStep {
        override val requiresRuntimeUi: Boolean get() = true
        override fun title() = "弹窗输入 · $title"
        override fun detail() = "输入内容存入 {{$saveToVar}} 供后续步骤使用"
        override fun tag() = "交互"
    }

    @Serializable
    @SerialName("choose_option")
    data class ChooseOption(
        override val id: String,
        val title: String,
        val optionsCsv: String = "故宫,天安门,北京南站",
        val saveToVar: String = "choice",
        override val continueOnError: Boolean = false
    ) : ActionStep {
        override val requiresRuntimeUi: Boolean get() = true
        override fun title() = "菜单选择 · $title"
        override fun detail() = "选项 [$optionsCsv] → {{$saveToVar}}"
        override fun tag() = "交互"
    }

    @Serializable
    @SerialName("open_uri")
    data class OpenUri(
        override val id: String,
        val label: String,
        val uri: String,
        override val continueOnError: Boolean = false
    ) : ActionStep {
        override val launchesExternalUi: Boolean get() = true
        override fun title() = "深链直达 · $label"
        override fun detail() = uri
        override fun tag() = "直达"
    }

    @Serializable
    @SerialName("delay")
    data class Delay(
        override val id: String,
        val millis: Long,
        override val continueOnError: Boolean = false
    ) : ActionStep {
        override fun title() = "等待 ${millis}ms"
        override fun detail() = "等待界面稳定后继续下一步"
        override fun tag() = "流程"
    }

    @Serializable
    @SerialName("ui_wait_and_click")
    data class UiWaitAndClick(
        override val id: String,
        val targetText: String,
        val timeoutMs: Long = 4000L,
        override val continueOnError: Boolean = false
    ) : ActionStep {
        override fun title() = "等待并点击「$targetText」"
        override fun detail() = "无障碍控件匹配 · 超时 ${timeoutMs}ms"
        override fun tag() = "无障碍"
    }

    @Serializable
    @SerialName("ui_gesture")
    data class UiGesture(
        override val id: String,
        val gestureLabel: String,
        val startXPercent: Float,
        val startYPercent: Float,
        val endXPercent: Float,
        val endYPercent: Float,
        override val continueOnError: Boolean = false
    ) : ActionStep {
        override fun title() = "手势滑动 · $gestureLabel"
        override fun detail() =
            "(${(startXPercent * 100).toInt()}%, ${(startYPercent * 100).toInt()}%) → (${(endXPercent * 100).toInt()}%, ${(endYPercent * 100).toInt()}%)"
        override fun tag() = "无障碍"
    }

    @Serializable
    @SerialName("ui_global_action")
    data class UiGlobalAction(
        override val id: String,
        val actionType: String, // BACK, HOME, RECENTS, NOTIFICATIONS, LOCK_SCREEN, TAKE_SCREENSHOT
        override val continueOnError: Boolean = false
    ) : ActionStep {
        override fun title() = when (actionType) {
            "BACK" -> "系统按键 · 返回"
            "HOME" -> "系统按键 · 回到桌面"
            "RECENTS" -> "系统按键 · 最近任务"
            "NOTIFICATIONS" -> "系统动作 · 下拉通知栏"
            "QUICK_SETTINGS" -> "系统动作 · 展开控制中心"
            "SPLIT_SCREEN" -> "系统动作 · 切换分屏"
            "LOCK_SCREEN" -> "系统动作 · 一键锁屏"
            "TAKE_SCREENSHOT" -> "系统动作 · 一键截屏"
            else -> "系统全局动作 · $actionType"
        }
        override fun detail() = "通过无障碍执行全局系统操作"
        override fun tag() = "无障碍"
    }

    @Serializable
    @SerialName("ui_input_text")
    data class UiInputText(
        override val id: String,
        val textTemplate: String,
        override val continueOnError: Boolean = false
    ) : ActionStep {
        override fun title() = "自动输入文字"
        override fun detail() = textTemplate.ifBlank { "向当前焦点输入框填入内容" }
        override fun tag() = "无障碍"
    }

    @Serializable
    @SerialName("set_ringer_mode")
    data class SetRingerMode(
        override val id: String,
        val mode: String, // NORMAL, VIBRATE, SILENT
        override val continueOnError: Boolean = false
    ) : ActionStep {
        override fun title() = when (mode) {
            "SILENT" -> "声音模式 · 静音"
            "VIBRATE" -> "声音模式 · 震动"
            else -> "声音模式 · 响铃"
        }
        override fun detail() = "切换系统铃声与震动状态"
        override fun tag() = "系统"
    }

    @Serializable
    @SerialName("vibrate")
    data class Vibrate(
        override val id: String,
        val durationMs: Long = 60L,
        override val continueOnError: Boolean = false
    ) : ActionStep {
        override fun title() = "触觉震动 · ${durationMs}ms"
        override fun detail() = "触发机身马达反馈"
        override fun tag() = "硬件"
    }

    @Serializable
    @SerialName("write_clipboard")
    data class WriteClipboard(
        override val id: String,
        val textTemplate: String,
        override val continueOnError: Boolean = false
    ) : ActionStep {
        override fun title() = "写入剪贴板"
        override fun detail() = textTemplate.ifBlank { "将文本或 {{last_output}} 复制到剪贴板" }
        override fun tag() = "剪贴板"
    }

    @Serializable
    @SerialName("set_brightness")
    data class SetBrightness(
        override val id: String,
        val percent: Int,
        override val continueOnError: Boolean = false
    ) : ActionStep {
        override fun title() = "屏幕亮度设为 $percent%"
        override fun detail() = "刷码或户外强光时自动提亮"
        override fun tag() = "系统"
    }

    @Serializable
    @SerialName("set_volume")
    data class SetVolume(
        override val id: String,
        val streamLabel: String,
        val percent: Int,
        override val continueOnError: Boolean = false
    ) : ActionStep {
        override fun title() = "$streamLabel 音量设为 $percent%"
        override fun detail() = "系统音频流调节"
        override fun tag() = "系统"
    }

    @Serializable
    @SerialName("set_dnd")
    data class SetDnd(
        override val id: String,
        val enabled: Boolean,
        override val continueOnError: Boolean = false
    ) : ActionStep {
        override fun title() = if (enabled) "开启勿扰模式" else "关闭勿扰模式"
        override fun detail() = "静音通知与来电打扰"
        override fun tag() = "系统"
    }

    @Serializable
    @SerialName("toggle_flashlight")
    data class ToggleFlashlight(
        override val id: String,
        override val continueOnError: Boolean = false
    ) : ActionStep {
        override fun title() = "切换手电筒开关"
        override fun detail() = "调用系统闪光灯"
        override fun tag() = "硬件"
    }

    @Serializable
    @SerialName("http_request")
    data class HttpRequest(
        override val id: String,
        val label: String,
        val method: String = "POST",
        val url: String,
        val bodyTemplate: String = "",
        val jsonExtractPath: String = "",
        val saveToVar: String = "response",
        override val continueOnError: Boolean = false
    ) : ActionStep {
        override fun title() = "$method · $label"
        override fun detail() = "$url → {{$saveToVar}}"
        override fun tag() = "网络"
    }

    @Serializable
    @SerialName("show_message")
    data class ShowMessage(
        override val id: String,
        val title: String,
        val messageTemplate: String,
        override val continueOnError: Boolean = false
    ) : ActionStep {
        override fun title() = "弹窗展示 · $title"
        override fun detail() = messageTemplate
        override fun tag() = "交互"
    }

    // ---- 纯本地流程控制块（借鉴 vFlow BlockNavigator / ConditionEvaluator） ----

    @Serializable
    @SerialName("if_start")
    data class IfStart(
        override val id: String,
        val leftTemplate: String = "{{last_output}}",
        val operator: String = "CONTAINS", // EQUALS, NOT_EQUALS, CONTAINS, NOT_CONTAINS, STARTS_WITH, ENDS_WITH, REGEX, GT, GTE, LT, LTE, IS_EMPTY, NOT_EMPTY
        val rightTemplate: String = "",
        override val continueOnError: Boolean = false
    ) : ActionStep {
        override fun title() = "如果 · $leftTemplate $operator $rightTemplate".trim()
        override fun detail() = "满足条件执行下方分支，否则跳至「否则 / 结束如果」"
        override fun tag() = "逻辑"
    }

    @Serializable
    @SerialName("else_branch")
    data class ElseBranch(
        override val id: String,
        override val continueOnError: Boolean = false
    ) : ActionStep {
        override fun title() = "否则（Else）"
        override fun detail() = "上方「如果」不满足时执行此分支"
        override fun tag() = "逻辑"
    }

    @Serializable
    @SerialName("end_if")
    data class EndIf(
        override val id: String,
        override val continueOnError: Boolean = false
    ) : ActionStep {
        override fun title() = "结束如果（End If）"
        override fun detail() = "条件分支结束标记"
        override fun tag() = "逻辑"
    }

    @Serializable
    @SerialName("repeat_start")
    data class RepeatStart(
        override val id: String,
        val countTemplate: String = "3",
        val indexVar: String = "loop_index",
        override val continueOnError: Boolean = false
    ) : ActionStep {
        override fun title() = "重复循环 · $countTemplate 次"
        override fun detail() = "当前轮次写入 {{$indexVar}}（上限 200 次）"
        override fun tag() = "逻辑"
    }

    @Serializable
    @SerialName("end_repeat")
    data class EndRepeat(
        override val id: String,
        override val continueOnError: Boolean = false
    ) : ActionStep {
        override fun title() = "结束重复（End Repeat）"
        override fun detail() = "循环体结束标记"
        override fun tag() = "逻辑"
    }

    @Serializable
    @SerialName("stop_workflow")
    data class StopWorkflow(
        override val id: String,
        val messageTemplate: String = "已结束指令",
        override val continueOnError: Boolean = false
    ) : ActionStep {
        override fun title() = "停止当前指令"
        override fun detail() = messageTemplate.ifBlank { "立即结束后续步骤" }
        override fun tag() = "逻辑"
    }

    @Serializable
    @SerialName("run_workflow")
    data class RunWorkflow(
        override val id: String,
        val targetWorkflowId: String,
        val targetWorkflowName: String,
        override val continueOnError: Boolean = false
    ) : ActionStep {
        override fun title() = "调用子指令 · $targetWorkflowName"
        override fun detail() = "复用已有指令并继承当前变量上下文"
        override fun tag() = "逻辑"
    }

    // ---- 纯本地文本、数学、持久化与系统工具（借鉴 AVMLOVER/Shortcuts & vFlow） ----

    @Serializable
    @SerialName("text_transform")
    data class TextTransform(
        override val id: String,
        val sourceTemplate: String = "{{last_output}}",
        val operation: String = "TRIM", // TRIM, UPPER, LOWER, REPLACE, REGEX_REPLACE, REGEX_EXTRACT, URL_ENCODE, URL_DECODE, BASE64_ENCODE, BASE64_DECODE, SHA256, LENGTH, SPLIT_FIRST, SPLIT_LINE
        val arg1: String = "",
        val arg2: String = "",
        val saveToVar: String = "text_out",
        override val continueOnError: Boolean = false
    ) : ActionStep {
        override fun title() = "文本处理 · $operation"
        override fun detail() = "$sourceTemplate → {{$saveToVar}}"
        override fun tag() = "文本"
    }

    @Serializable
    @SerialName("math_eval")
    data class MathEval(
        override val id: String,
        val expressionTemplate: String = "1 + 1",
        val saveToVar: String = "calc",
        override val continueOnError: Boolean = false
    ) : ActionStep {
        override fun title() = "数学计算 · $expressionTemplate"
        override fun detail() = "高精度本地表达式求值 → {{$saveToVar}}"
        override fun tag() = "计算"
    }

    @Serializable
    @SerialName("store_value")
    data class StoreValue(
        override val id: String,
        val key: String = "note",
        val valueTemplate: String = "{{last_output}}",
        override val continueOnError: Boolean = false
    ) : ActionStep {
        override fun title() = "本地持久化保存 · $key"
        override fun detail() = "跨运行周期保存 $valueTemplate 到本机存储"
        override fun tag() = "存储"
    }

    @Serializable
    @SerialName("read_value")
    data class ReadValue(
        override val id: String,
        val key: String = "note",
        val defaultValue: String = "",
        val saveToVar: String = "stored",
        override val continueOnError: Boolean = false
    ) : ActionStep {
        override fun title() = "读取本地持久化 · $key"
        override fun detail() = "读取本机键值 → {{$saveToVar}}"
        override fun tag() = "存储"
    }

    @Serializable
    @SerialName("system_share")
    data class SystemShare(
        override val id: String,
        val textTemplate: String = "{{last_output}}",
        override val continueOnError: Boolean = false
    ) : ActionStep {
        override val launchesExternalUi: Boolean get() = true
        override fun title() = "调用系统分享"
        override fun detail() = textTemplate.ifBlank { "通过系统分享面板发送文本" }
        override fun tag() = "分享"
    }

    @Serializable
    @SerialName("set_alarm_timer")
    data class SetAlarmTimer(
        override val id: String,
        val mode: String = "TIMER", // TIMER | ALARM
        val hourOrSeconds: Int = 300,
        val minute: Int = 0,
        val label: String = "LeapFlow 提醒",
        override val continueOnError: Boolean = false
    ) : ActionStep {
        override val launchesExternalUi: Boolean get() = true
        override fun title() = if (mode.equals("ALARM", ignoreCase = true)) {
            "设定闹钟 · %02d:%02d".format(hourOrSeconds.coerceIn(0, 23), minute.coerceIn(0, 59))
        } else {
            "开启倒计时 · ${hourOrSeconds}秒"
        }
        override fun detail() = label.ifBlank { "调用系统时钟（零特权）" }
        override fun tag() = "时钟"
    }

    @Serializable
    @SerialName("speak_text")
    data class SpeakText(
        override val id: String,
        val textTemplate: String = "{{last_output}}",
        override val continueOnError: Boolean = false
    ) : ActionStep {
        override fun title() = "本地语音朗读"
        override fun detail() = textTemplate.ifBlank { "离线朗读指定文本或 {{last_output}}" }
        override fun tag() = "语音"
    }

    @Serializable
    @SerialName("get_device_info")
    data class GetDeviceInfo(
        override val id: String,
        val metric: String = "BATTERY_LEVEL", // BATTERY_LEVEL, IS_CHARGING, DATE_TIME, TIMESTAMP, CLIPBOARD, CURRENT_APP
        val saveToVar: String = "device_info",
        override val continueOnError: Boolean = false
    ) : ActionStep {
        override fun title() = when (metric.uppercase()) {
            "BATTERY_LEVEL" -> "读取设备状态 · 电量百分比"
            "IS_CHARGING" -> "读取设备状态 · 是否充电中"
            "DATE_TIME" -> "读取设备状态 · 当前日期时间"
            "TIMESTAMP" -> "读取设备状态 · 毫秒时间戳"
            "CLIPBOARD" -> "读取设备状态 · 剪贴板文本"
            "CURRENT_APP" -> "读取设备状态 · 当前前台应用包名"
            else -> "读取设备状态 · $metric"
        }
        override fun detail() = "结果写入 {{$saveToVar}}，可配合「如果」分支判断"
        override fun tag() = "状态"
    }
}

@Serializable
data class ExecutionLog(
    val id: String,
    val workflowName: String,
    val triggerSource: String,
    val timestampLabel: String,
    val durationMs: Long,
    val success: Boolean,
    val detail: String
)

data class PermissionCheckItem(
    val id: String,
    val title: String,
    val description: String,
    val granted: Boolean,
    val requiredFor: String
)
