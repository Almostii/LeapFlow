package com.leapflow.app.core.data

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import com.leapflow.app.core.model.ActionStep
import com.leapflow.app.core.model.AppMode
import com.leapflow.app.core.model.ConstraintConfig
import com.leapflow.app.core.model.ExecutionLog
import com.leapflow.app.core.model.PermissionCheckItem
import com.leapflow.app.core.model.TriggerConfig
import com.leapflow.app.core.model.Workflow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * 核心响应式状态仓库（M1 阶段提供完整交互与脱敏预置模板；M2 阶段平滑接入 Room + DataStore 持久化）。
 */
object LeapFlowStore {

    private val _appMode = MutableStateFlow(AppMode.MANUAL_ONLY)
    val appMode: StateFlow<AppMode> = _appMode.asStateFlow()

    private val _workflows = MutableStateFlow(defaultWorkflows())
    val workflows: StateFlow<List<Workflow>> = _workflows.asStateFlow()

    private val _slot1WorkflowId = MutableStateFlow("wf_transit_miniapp")
    val slot1WorkflowId: StateFlow<String> = _slot1WorkflowId.asStateFlow()

    private val _slot2WorkflowId = MutableStateFlow("wf_baidu_home")
    val slot2WorkflowId: StateFlow<String> = _slot2WorkflowId.asStateFlow()

    private val _logs = MutableStateFlow(defaultLogs())
    val logs: StateFlow<List<ExecutionLog>> = _logs.asStateFlow()

    private val _lastBannerMessage = MutableStateFlow<String?>(null)
    val lastBannerMessage: StateFlow<String?> = _lastBannerMessage.asStateFlow()

    fun setAppMode(mode: AppMode) {
        _appMode.value = mode
        _lastBannerMessage.value = when (mode) {
            AppMode.MANUAL_ONLY -> "已切至「轻量手动形态」· 后台监听已关闭"
            AppMode.AUTO_GUARD -> "已切至「全自动守护形态」· 活跃规则就绪"
        }
    }

    fun toggleAppMode() {
        val next = if (_appMode.value == AppMode.MANUAL_ONLY) AppMode.AUTO_GUARD else AppMode.MANUAL_ONLY
        setAppMode(next)
    }

    fun clearBanner() {
        _lastBannerMessage.value = null
    }

    fun bindSlot(slotIndex: Int, workflowId: String) {
        if (slotIndex == 1) _slot1WorkflowId.value = workflowId
        if (slotIndex == 2) _slot2WorkflowId.value = workflowId
        val name = _workflows.value.firstOrNull { it.id == workflowId }?.name ?: "未命名"
        _lastBannerMessage.value = "侧键直达槽位 $slotIndex 已绑定「$name」"
    }

    fun toggleWorkflowEnabled(workflowId: String) {
        _workflows.update { list ->
            list.map { if (it.id == workflowId) it.copy(enabled = !it.enabled) else it }
        }
    }

    fun toggleQuickSheetPin(workflowId: String) {
        _workflows.update { list ->
            list.map {
                if (it.id == workflowId) it.copy(showInQuickSheet = !it.showInQuickSheet) else it
            }
        }
    }

    fun upsertWorkflow(workflow: Workflow) {
        _workflows.update { list ->
            val index = list.indexOfFirst { it.id == workflow.id }
            if (index >= 0) {
                list.toMutableList().apply { this[index] = workflow }
            } else {
                list + workflow.copy(sortOrder = list.size)
            }
        }
        _lastBannerMessage.value = "已保存「${workflow.name}」"
    }

    fun deleteWorkflow(workflowId: String) {
        _workflows.update { list -> list.filterNot { it.id == workflowId } }
    }

    fun addFromTemplate(template: Workflow): Workflow {
        val copy = template.copy(
            id = "wf_${UUID.randomUUID().toString().take(8)}",
            sortOrder = _workflows.value.size,
            lastRunSummary = "刚刚从模板创建"
        )
        upsertWorkflow(copy)
        return copy
    }

    fun triggerWorkflow(context: Context, workflow: Workflow, source: String): String {
        val now = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        val firstUri = workflow.actions.filterIsInstance<ActionStep.OpenUri>().firstOrNull()
        var launchedExternal = false

        if (firstUri != null) {
            runCatching {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(firstUri.uri)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (intent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(intent)
                    launchedExternal = true
                }
            }
        }

        val summary = if (launchedExternal) {
            "已通过深链直达执行「${workflow.name}」"
        } else {
            "已触发「${workflow.name}」（共 ${workflow.actions.size} 步 · 等待 M3 执行引擎）"
        }

        _workflows.update { list ->
            list.map {
                if (it.id == workflow.id) it.copy(lastRunSummary = "刚刚 $now") else it
            }
        }
        _logs.update { current ->
            listOf(
                ExecutionLog(
                    id = UUID.randomUUID().toString(),
                    workflowName = workflow.name,
                    triggerSource = source,
                    timestampLabel = now,
                    durationMs = if (launchedExternal) 130L else 280L,
                    success = true,
                    detail = summary
                )
            ) + current.take(29)
        }
        _lastBannerMessage.value = summary
        return summary
    }

    fun inspectPermissions(context: Context): List<PermissionCheckItem> {
        val canWriteSettings = runCatching { Settings.System.canWrite(context) }.getOrDefault(false)
        val canDrawOverlays = runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val dndGranted = runCatching { nm?.isNotificationPolicyAccessGranted == true }.getOrDefault(false)
        val accessibilityEnabled = runCatching {
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ).orEmpty()
            enabledServices.contains(context.packageName, ignoreCase = true)
        }.getOrDefault(false)

        return listOf(
            PermissionCheckItem(
                id = "accessibility",
                title = "无障碍自动化服务",
                description = "用于自动打开微信指定小程序、模拟点击与监听前台应用",
                granted = accessibilityEnabled,
                requiredFor = "UI 自动化"
            ),
            PermissionCheckItem(
                id = "write_settings",
                title = "修改系统设置",
                description = "用于刷乘车码前自动提亮屏幕、调节系统开关",
                granted = canWriteSettings,
                requiredFor = "亮度控制"
            ),
            PermissionCheckItem(
                id = "dnd",
                title = "勿扰模式控制权",
                description = "用于办公/会议场景一键静音或开启勿扰模式",
                granted = dndGranted,
                requiredFor = "静音勿扰"
            ),
            PermissionCheckItem(
                id = "overlay",
                title = "悬浮窗 / 后台弹出界面",
                description = "用于全自动形态后台拉起页面与悬浮控件拾取器",
                granted = canDrawOverlays,
                requiredFor = "全自动形态"
            ),
            PermissionCheckItem(
                id = "keepalive",
                title = "系统自启动与电池无限制",
                description = "仅开启「全自动守护形态」时建议配置，降低后台被回收概率",
                granted = false,
                requiredFor = "后台保活"
            )
        )
    }

    fun templateGallery(): List<Workflow> = listOf(
        Workflow(
            id = "tpl_baidu_home",
            name = "百度地图回家导航",
            subtitle = "0 延迟 URI 直达驾车路线",
            category = "出行",
            iconKey = "navigation",
            colorKey = "cobalt",
            actions = listOf(
                ActionStep.OpenUri(
                    id = "s1",
                    label = "百度地图回家导航",
                    uri = "baidumap://map/direction?destination=name:家&mode=driving&src=com.leapflow.app"
                )
            )
        ),
        Workflow(
            id = "tpl_amap_work",
            name = "高德地图通勤导航",
            subtitle = "一键拉起高德驾车路线",
            category = "出行",
            iconKey = "work",
            colorKey = "azure",
            actions = listOf(
                ActionStep.OpenUri(
                    id = "s1",
                    label = "高德地图导航",
                    uri = "androidamap://navi?sourceApplication=LeapFlow&poiname=公司&dev=0&style=2"
                )
            )
        ),
        Workflow(
            id = "tpl_wechat_transit",
            name = "微信乘车码小程序",
            subtitle = "提亮屏幕 + 下拉直达指定小程序",
            category = "出行",
            iconKey = "transit",
            colorKey = "emerald",
            actions = listOf(
                ActionStep.SetBrightness("s1", percent = 95),
                ActionStep.OpenApp("s2", appName = "微信", packageName = "com.tencent.mm"),
                ActionStep.Delay("s3", millis = 550L),
                ActionStep.UiGesture("s4", "下拉呼出小程序栏", 0.50f, 0.28f, 0.50f, 0.78f),
                ActionStep.UiWaitAndClick("s5", targetText = "羊城通", timeoutMs = 4000L)
            )
        ),
        Workflow(
            id = "tpl_alipay_transit",
            name = "支付宝乘车码",
            subtitle = "拉满亮度 + 极速深链直达",
            category = "出行",
            iconKey = "scan",
            colorKey = "azure",
            actions = listOf(
                ActionStep.SetBrightness("s1", percent = 100),
                ActionStep.OpenUri("s2", "支付宝乘车码", "alipays://platformapi/startapp?appId=200011235")
            )
        ),
        Workflow(
            id = "tpl_ai_summary",
            name = "剪贴板 AI 摘要",
            subtitle = "调用 Webhook API 并弹窗展示",
            category = "效率",
            iconKey = "sparkles",
            colorKey = "violet",
            actions = listOf(
                ActionStep.HttpRequest(
                    id = "s1",
                    label = "调用 AI 总结接口",
                    method = "POST",
                    url = "https://api.example.com/v1/summarize",
                    saveToVar = "ai_summary"
                ),
                ActionStep.ShowMessage(
                    id = "s2",
                    title = "AI 摘要结果",
                    messageTemplate = "{{ai_summary}}"
                )
            )
        )
    )

    private fun defaultWorkflows(): List<Workflow> = listOf(
        Workflow(
            id = "wf_transit_miniapp",
            name = "羊城通乘车码",
            subtitle = "提亮 + 微信小程序直达",
            category = "出行",
            iconKey = "transit",
            colorKey = "graphite",
            showInQuickSheet = true,
            sortOrder = 0,
            actions = listOf(
                ActionStep.SetBrightness("a1", percent = 95),
                ActionStep.OpenApp("a2", appName = "微信", packageName = "com.tencent.mm"),
                ActionStep.Delay("a3", millis = 550L),
                ActionStep.UiGesture("a4", "下拉打开最近小程序", 0.50f, 0.28f, 0.50f, 0.78f),
                ActionStep.UiWaitAndClick("a5", targetText = "羊城通", timeoutMs = 4000L)
            ),
            lastRunSummary = "示例模板"
        ),
        Workflow(
            id = "wf_baidu_home",
            name = "一键回家导航",
            subtitle = "百度地图驾车路线",
            category = "出行",
            iconKey = "navigation",
            colorKey = "cobalt",
            showInQuickSheet = true,
            sortOrder = 1,
            actions = listOf(
                ActionStep.SetVolume("b1", streamLabel = "媒体", percent = 70),
                ActionStep.OpenUri(
                    id = "b2",
                    label = "百度地图回家导航",
                    uri = "baidumap://map/direction?destination=name:家&mode=driving&src=com.leapflow.app"
                )
            ),
            lastRunSummary = "示例模板"
        ),
        Workflow(
            id = "wf_alipay_scan",
            name = "支付宝扫一扫",
            subtitle = "提亮屏幕 + 秒开扫码",
            category = "生活",
            iconKey = "scan",
            colorKey = "graphite",
            showInQuickSheet = true,
            sortOrder = 2,
            actions = listOf(
                ActionStep.SetBrightness("c1", percent = 90),
                ActionStep.OpenUri("c2", "支付宝扫一扫", "alipays://platformapi/startapp?saId=10000007")
            ),
            lastRunSummary = "示例模板"
        ),
        Workflow(
            id = "wf_ai_clip",
            name = "剪贴板 AI 速读",
            subtitle = "Webhook 摘要长文",
            category = "效率",
            iconKey = "sparkles",
            colorKey = "cobalt",
            showInQuickSheet = true,
            sortOrder = 3,
            actions = listOf(
                ActionStep.HttpRequest(
                    id = "d1",
                    label = "发送剪贴板到 AI",
                    method = "POST",
                    url = "https://api.example.com/v1/summarize",
                    saveToVar = "summary"
                ),
                ActionStep.ShowMessage("d2", "AI 速读", "{{summary}}")
            ),
            lastRunSummary = "示例模板"
        ),
        Workflow(
            id = "wf_flashlight",
            name = "瞬间手电筒",
            subtitle = "暗处盲操一键开关",
            category = "生活",
            iconKey = "flashlight",
            colorKey = "graphite",
            showInQuickSheet = true,
            sortOrder = 4,
            actions = listOf(ActionStep.ToggleFlashlight("e1")),
            lastRunSummary = "示例模板"
        ),
        Workflow(
            id = "wf_meeting_mute",
            name = "会议一键静音",
            subtitle = "勿扰 + 媒体音量归零",
            category = "效率",
            iconKey = "mute",
            colorKey = "graphite",
            showInQuickSheet = true,
            sortOrder = 5,
            actions = listOf(
                ActionStep.SetVolume("f1", "媒体", 0),
                ActionStep.SetDnd("f2", enabled = true),
                ActionStep.ShowMessage("f3", "专注已开启", "已静音并打开勿扰模式")
            ),
            lastRunSummary = "示例模板"
        ),
        // 脱敏自动化规则示例
        Workflow(
            id = "auto_car_home",
            name = "下班上车自动导航回家",
            subtitle = "连上车载蓝牙自动开启地图",
            category = "出行",
            iconKey = "bluetooth",
            colorKey = "cobalt",
            enabled = true,
            showInQuickSheet = false,
            sortOrder = 6,
            triggers = listOf(TriggerConfig.Bluetooth(deviceName = "My Car Audio", onConnect = true)),
            constraints = listOf(ConstraintConfig.TimeRange("17:30", "22:30")),
            actions = listOf(
                ActionStep.SetVolume("g1", "媒体", 75),
                ActionStep.OpenUri(
                    id = "g2",
                    label = "百度地图回家导航",
                    uri = "baidumap://map/direction?destination=name:家&mode=driving&src=com.leapflow.app"
                )
            ),
            lastRunSummary = "示例规则"
        ),
        Workflow(
            id = "auto_office_wifi",
            name = "到公司自动静音勿扰",
            subtitle = "连上办公 Wi-Fi 自动降噪",
            category = "效率",
            iconKey = "wifi",
            colorKey = "graphite",
            enabled = true,
            showInQuickSheet = false,
            sortOrder = 7,
            triggers = listOf(TriggerConfig.Wifi(ssid = "Office-WiFi", onConnect = true)),
            constraints = listOf(ConstraintConfig.TimeRange("08:30", "19:00")),
            actions = listOf(
                ActionStep.SetVolume("h1", "媒体", 0),
                ActionStep.SetDnd("h2", enabled = true)
            ),
            lastRunSummary = "示例规则"
        ),
        Workflow(
            id = "auto_parcel_notify",
            name = "取件码高亮提醒",
            subtitle = "匹配快递通知关键词并弹窗提示",
            category = "生活",
            iconKey = "notify",
            colorKey = "graphite",
            enabled = false,
            showInQuickSheet = false,
            sortOrder = 8,
            triggers = listOf(TriggerConfig.Notification(appName = "快递通知", keyword = "取件码")),
            actions = listOf(
                ActionStep.ShowMessage("i1", "新快递到站", "已提取取件码：{{notification_text}}")
            ),
            lastRunSummary = "未启用"
        )
    )

    private fun defaultLogs(): List<ExecutionLog> = listOf(
        ExecutionLog(
            id = "log_welcome",
            workflowName = "LeapFlow 初始化就绪",
            triggerSource = "系统自检",
            timestampLabel = "刚刚",
            durationMs = 12L,
            success = true,
            detail = "纯白浅色设计系统与侧键多入口已就绪，点击任意卡片即可体验"
        )
    )
}
