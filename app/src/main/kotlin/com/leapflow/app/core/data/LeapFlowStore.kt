package com.leapflow.app.core.data

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.leapflow.app.core.engine.HyperOsPermissionHelper
import com.leapflow.app.core.engine.ModeController
import com.leapflow.app.core.engine.WorkflowExecutionResult
import com.leapflow.app.core.engine.WorkflowExecutor
import com.leapflow.app.core.model.ActionStep
import com.leapflow.app.core.model.AppMode
import com.leapflow.app.core.model.ConstraintConfig
import com.leapflow.app.core.model.ExecutionLog
import com.leapflow.app.core.model.PermissionCheckItem
import com.leapflow.app.core.model.SideKeyMode
import com.leapflow.app.core.model.TriggerConfig
import com.leapflow.app.core.model.Workflow
import com.leapflow.app.service.LeapAccessibilityService
import com.leapflow.app.service.LeapNotificationListener
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * 核心状态仓库 + 持久化与执行总控：
 * - M2：通过 LeapFlowStorage 实时落盘到 DataStore + 原子 JSON 文件，支持 JSON 备份导出/导入
 * - M3：通过应用级 engineScope 驱动 WorkflowExecutor，确保透明侧键弹窗关闭后多步流程不中断
 */
object LeapFlowStore {

    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val initDeferred = CompletableDeferred<Unit>()

    @Volatile
    private var storage: LeapFlowStorage? = null

    @Volatile
    private var appContextRef: Context? = null

    @Volatile
    private var initialized = false

    private val _appMode = MutableStateFlow(AppMode.MANUAL_ONLY)
    val appMode: StateFlow<AppMode> = _appMode.asStateFlow()

    private val _sideKeyMode = MutableStateFlow(SideKeyMode.QUICK_SHEET)
    val sideKeyMode: StateFlow<SideKeyMode> = _sideKeyMode.asStateFlow()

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

    fun initialize(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            initialized = true
        }
        val appCtx = context.applicationContext
        appContextRef = appCtx
        val repo = LeapFlowStorage(appCtx)
        storage = repo
        engineScope.launch {
            try {
                val snapshot = repo.loadSnapshot()
                _appMode.value = snapshot.appMode
                _sideKeyMode.value = snapshot.sideKeyMode
                _slot1WorkflowId.value = snapshot.slot1WorkflowId
                _slot2WorkflowId.value = snapshot.slot2WorkflowId
                if (!snapshot.workflows.isNullOrEmpty()) {
                    _workflows.value = snapshot.workflows
                } else {
                    repo.saveWorkflows(_workflows.value)
                }
                if (snapshot.logs != null) {
                    _logs.value = snapshot.logs
                }
                ModeController.applyMode(appCtx, snapshot.appMode)
            } finally {
                initDeferred.complete(Unit)
            }
        }
    }

    /** 等待冷启动持久化快照加载完毕，避免侧键直达、守护服务与通知监听读到默认占位状态。 */
    suspend fun awaitInitialized(context: Context) {
        initialize(context)
        initDeferred.await()
    }

    /** 冷启动安全地解析侧键直达槽位绑定的真实指令。 */
    suspend fun resolveSlotWorkflow(context: Context, slotIndex: Int): Workflow? {
        awaitInitialized(context)
        val targetId = if (slotIndex == 2) _slot2WorkflowId.value else _slot1WorkflowId.value
        return _workflows.value.firstOrNull { it.id == targetId }
    }

    /** 冷启动安全地按 ID 解析指定指令（供桌面固定快捷方式使用）。 */
    suspend fun resolveWorkflowById(context: Context, workflowId: String): Workflow? {
        awaitInitialized(context)
        return _workflows.value.firstOrNull { it.id == workflowId }
    }

    fun setSideKeyMode(mode: SideKeyMode) {
        _sideKeyMode.value = mode
        persistPrefs()
        _lastBannerMessage.value = "侧键按下行为已设为「${mode.title}」"
    }

    fun clearLogs() {
        _logs.value = emptyList()
        persistLogs()
        _lastBannerMessage.value = "已清空最近执行日志"
    }

    fun setAppMode(mode: AppMode) {
        _appMode.value = mode
        persistPrefs()
        appContextRef?.let { ModeController.applyMode(it, mode) }
        _lastBannerMessage.value = when (mode) {
            AppMode.MANUAL_ONLY -> "已切至「轻量手动形态」· 后台守护已彻底停止"
            AppMode.AUTO_GUARD -> "已切至「全自动守护形态」· 后台监听器已启动"
        }
    }

    fun toggleAppMode() {
        val next = if (_appMode.value == AppMode.MANUAL_ONLY) AppMode.AUTO_GUARD else AppMode.MANUAL_ONLY
        setAppMode(next)
    }

    fun clearBanner() {
        _lastBannerMessage.value = null
    }

    fun showBanner(message: String) {
        _lastBannerMessage.value = message
    }

    fun bindSlot(slotIndex: Int, workflowId: String) {
        if (slotIndex == 1) _slot1WorkflowId.value = workflowId
        if (slotIndex == 2) _slot2WorkflowId.value = workflowId
        persistPrefs()
        val name = _workflows.value.firstOrNull { it.id == workflowId }?.name ?: "未命名"
        _lastBannerMessage.value = "侧键直达指令已设为「$name」"
    }

    fun toggleWorkflowEnabled(workflowId: String) {
        _workflows.update { list ->
            list.map { if (it.id == workflowId) it.copy(enabled = !it.enabled) else it }
        }
        persistWorkflows()
    }

    fun toggleQuickSheetPin(workflowId: String) {
        _workflows.update { list ->
            list.map {
                if (it.id == workflowId) it.copy(showInQuickSheet = !it.showInQuickSheet) else it
            }
        }
        persistWorkflows()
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
        persistWorkflows()
        _lastBannerMessage.value = "已保存「${workflow.name}」"
    }

    fun deleteWorkflow(workflowId: String) {
        _workflows.update { list -> list.filterNot { it.id == workflowId } }
        persistWorkflows()
    }

    fun reorderWorkflows(fromId: String, toId: String, persist: Boolean = true) {
        if (fromId == toId) return
        _workflows.update { list ->
            val mutable = list.toMutableList()
            val fromIdx = mutable.indexOfFirst { it.id == fromId }
            val toIdx = mutable.indexOfFirst { it.id == toId }
            if (fromIdx < 0 || toIdx < 0) return@update list
            val moved = mutable.removeAt(fromIdx)
            mutable.add(toIdx, moved)
            mutable.mapIndexed { idx, wf -> wf.copy(sortOrder = idx) }
        }
        if (persist) persistWorkflows()
    }

    fun persistWorkflowOrder() {
        persistWorkflows()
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

    fun exportBackupJson(context: Context): String {
        initialize(context)
        return requireNotNull(storage).exportBackupJson(
            mode = _appMode.value,
            sideKeyMode = _sideKeyMode.value,
            slot1 = _slot1WorkflowId.value,
            slot2 = _slot2WorkflowId.value,
            workflows = _workflows.value
        )
    }

    fun importBackupJson(context: Context, rawJson: String): Result<Int> {
        initialize(context)
        val parsed = requireNotNull(storage).parseBackupJson(rawJson)
        return parsed.map { payload ->
            _appMode.value = payload.appMode
            _sideKeyMode.value = payload.sideKeyMode
            if (payload.slot1WorkflowId.isNotBlank()) _slot1WorkflowId.value = payload.slot1WorkflowId
            if (payload.slot2WorkflowId.isNotBlank()) _slot2WorkflowId.value = payload.slot2WorkflowId
            if (payload.workflows.isNotEmpty()) _workflows.value = payload.workflows
            persistPrefs()
            persistWorkflows()
            ModeController.applyMode(context.applicationContext, payload.appMode)
            _lastBannerMessage.value = "已恢复 ${payload.workflows.size} 条指令备份"
            payload.workflows.size
        }.onFailure { err ->
            _lastBannerMessage.value = "导入失败：${err.message ?: "JSON 格式无效"}"
        }
    }

    /**
     * 在应用级 engineScope 中执行真实 Workflow：
     * 即使 QuickSheetActivity / QuickLaunchActivity 已立刻 finish()，多步流程仍完整跑完。
     */
    fun launchWorkflow(
        context: Context,
        workflow: Workflow,
        source: String,
        initialVariables: Map<String, String> = emptyMap(),
        showToastOnResult: Boolean = false,
        onStepStart: ((Int, ActionStep) -> Unit)? = null,
        onComplete: ((WorkflowExecutionResult) -> Unit)? = null
    ): Job {
        initialize(context)
        val appContext = context.applicationContext
        return engineScope.launch {
            awaitInitialized(appContext)
            val result = WorkflowExecutor.execute(
                context = context,
                workflow = workflow,
                initialVariables = initialVariables,
                onStepStart = onStepStart
            )
            recordExecution(workflow, source, result)
            _lastBannerMessage.value = result.summary
            if (!result.cancelled && (showToastOnResult || !result.success)) {
                Toast.makeText(appContext, result.summary, Toast.LENGTH_SHORT).show()
            }
            onComplete?.invoke(result)
        }
    }

    private fun recordExecution(
        workflow: Workflow,
        source: String,
        result: WorkflowExecutionResult
    ) {
        val now = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        _workflows.update { list ->
            list.map {
                val status = when {
                    result.cancelled -> "已取消"
                    result.success -> "今天"
                    else -> "失败"
                }
                if (it.id == workflow.id) {
                    it.copy(lastRunSummary = "$status $now")
                } else {
                    it
                }
            }
        }
        _logs.update { current ->
            listOf(
                ExecutionLog(
                    id = UUID.randomUUID().toString(),
                    workflowName = workflow.name,
                    triggerSource = source,
                    timestampLabel = now,
                    durationMs = result.durationMs,
                    success = result.success,
                    detail = result.summary
                )
            ) + current.take(49)
        }
        persistWorkflows()
        persistLogs()
    }

    private fun persistPrefs() {
        val repo = storage ?: return
        val mode = _appMode.value
        val sideKey = _sideKeyMode.value
        val s1 = _slot1WorkflowId.value
        val s2 = _slot2WorkflowId.value
        engineScope.launch { repo.savePreferences(mode, sideKey, s1, s2) }
    }

    private fun persistWorkflows() {
        val repo = storage ?: return
        val snapshot = _workflows.value
        engineScope.launch { repo.saveWorkflows(snapshot) }
    }

    private fun persistLogs() {
        val repo = storage ?: return
        val snapshot = _logs.value
        engineScope.launch { repo.saveLogs(snapshot) }
    }

    fun inspectPermissions(context: Context): List<PermissionCheckItem> {
        val canWriteSettings = runCatching { Settings.System.canWrite(context) }.getOrDefault(false)
        val canDrawOverlays = runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val dndGranted = runCatching { nm?.isNotificationPolicyAccessGranted == true }.getOrDefault(false)
        val accessibilityConnected = LeapAccessibilityService.isConnectedNow()
        val notificationListenerGranted = LeapNotificationListener.isConnected.value || runCatching {
            val listeners = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ).orEmpty()
            listeners.contains(context.packageName, ignoreCase = true)
        }.getOrDefault(false)
        val bluetoothGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val wifiLocationGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val notificationsGranted = NotificationManagerCompat.from(context).areNotificationsEnabled() &&
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }

        val items = mutableListOf(
            PermissionCheckItem(
                id = "accessibility",
                title = "无障碍自动化服务",
                description = "可选：用于跨应用模拟点击、手势滑动与全局返回/锁屏/截屏",
                granted = accessibilityConnected,
                requiredFor = "UI 自动化"
            ),
            PermissionCheckItem(
                id = "write_settings",
                title = "修改系统设置",
                description = "用于刷乘车码前自动提亮屏幕、调节亮度百分比",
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
                id = "notification_listener",
                title = "通知使用权（全自动形态）",
                description = "用于匹配取件码/验证码等通知关键词自动触发动作流",
                granted = notificationListenerGranted,
                requiredFor = "通知触发"
            ),
            PermissionCheckItem(
                id = "notifications",
                title = "通知展示权限",
                description = "用于「发送本地通知」动作在通知栏弹出提醒",
                granted = notificationsGranted,
                requiredFor = "发送通知"
            ),
            PermissionCheckItem(
                id = "bluetooth",
                title = "附近设备 / 蓝牙权限",
                description = "用于全自动形态下识别已连接车载/耳机蓝牙名称",
                granted = bluetoothGranted,
                requiredFor = "蓝牙触发"
            ),
            PermissionCheckItem(
                id = "wifi_location",
                title = "精确位置权限（可选）",
                description = "仅全自动形态按指定 Wi-Fi 名称（SSID）匹配时需要；匹配任意 Wi-Fi 无需授权",
                granted = wifiLocationGranted,
                requiredFor = "Wi-Fi 名称"
            ),
            PermissionCheckItem(
                id = "overlay",
                title = "悬浮窗权限",
                description = "用于全自动形态在后台直接拉起导航或目标应用",
                granted = canDrawOverlays,
                requiredFor = "后台拉起"
            )
        )
        if (HyperOsPermissionHelper.isXiaomiOrHyperOs()) {
            items += PermissionCheckItem(
                id = "miui_bg_popup",
                title = "澎湃 OS · 后台弹出界面",
                description = "小米专属开关（AppOps 10021）：开启后后台或定时触发才能顺畅跳转应用与弹窗",
                granted = HyperOsPermissionHelper.isBackgroundStartAllowed(context),
                requiredFor = "小米防拦截"
            )
            items += PermissionCheckItem(
                id = "miui_lock_show",
                title = "澎湃 OS · 锁屏显示",
                description = "小米专属开关（AppOps 10020）：允许锁屏状态展示快捷面板与提醒",
                granted = HyperOsPermissionHelper.isShowWhenLockedAllowed(context),
                requiredFor = "锁屏直达"
            )
            items += PermissionCheckItem(
                id = "miui_autostart",
                title = "澎湃 OS · 自启动管理",
                description = "仅开启「全自动守护形态」时建议开启，防止澎湃系统回收后台守护服务",
                granted = false,
                requiredFor = "小米保活"
            )
        } else {
            items += PermissionCheckItem(
                id = "keepalive",
                title = "系统自启动与电池无限制",
                description = "仅开启「全自动守护形态」时建议配置，防止系统回收后台服务",
                granted = false,
                requiredFor = "后台保活"
            )
        }
        return items
    }

    fun templateGallery(): List<Workflow> = listOf(
        Workflow(
            id = "tpl_ask_and_navi",
            name = "去哪儿 · 输入即导航",
            subtitle = "弹窗输入目的地 → 百度地图秒规划",
            category = "出行",
            iconKey = "navigation",
            colorKey = "cobalt",
            actions = listOf(
                ActionStep.PromptInput(
                    id = "s1",
                    title = "想去哪里？",
                    hint = "输入小区、商场或地标名",
                    saveToVar = "dest"
                ),
                ActionStep.OpenUri(
                    id = "s2",
                    label = "百度地图路线规划",
                    uri = "baidumap://map/direction?origin=我的位置&destination={{dest|urlencode}}&mode=driving&coord_type=bd09ll&src=andr.leapflow.app"
                )
            )
        ),
        Workflow(
            id = "tpl_choose_commute",
            name = "出行菜单 · 选目的地导航",
            subtitle = "弹窗单选「故宫 / 天安门 / 北京南站」直达导航",
            category = "出行",
            iconKey = "home",
            colorKey = "cobalt",
            actions = listOf(
                ActionStep.ChooseOption(
                    id = "s1",
                    title = "选择目的地",
                    optionsCsv = "故宫,天安门,北京南站",
                    saveToVar = "place"
                ),
                ActionStep.OpenUri(
                    id = "s2",
                    label = "高德地图关键词导航",
                    uri = "androidamap://keywordNavi?sourceApplication=LeapFlow&keyword={{place|urlencode}}&style=2"
                )
            )
        ),
        Workflow(
            id = "tpl_media_toggle",
            name = "音乐播放 / 暂停",
            subtitle = "侧键盲操切歌或暂停当前音乐",
            category = "生活",
            iconKey = "bolt",
            colorKey = "graphite",
            actions = listOf(
                ActionStep.MediaControl("s1", command = "PLAY_PAUSE"),
                ActionStep.Vibrate("s2", durationMs = 40L)
            )
        ),
        Workflow(
            id = "tpl_baidu_home",
            name = "百度地图驾车导航示例",
            subtitle = "示例终点「故宫」，可修改 URI 中 destination",
            category = "出行",
            iconKey = "navigation",
            colorKey = "cobalt",
            actions = listOf(
                ActionStep.OpenUri(
                    id = "s1",
                    label = "百度地图驾车导航（示例）",
                    uri = "baidumap://map/direction?origin=我的位置&destination=故宫&mode=driving&coord_type=bd09ll&src=andr.leapflow.app"
                )
            )
        ),
        Workflow(
            id = "tpl_amap_work",
            name = "高德地图关键词导航示例",
            subtitle = "示例关键词「故宫」，可修改 URI 中 keyword",
            category = "出行",
            iconKey = "work",
            colorKey = "azure",
            actions = listOf(
                ActionStep.OpenUri(
                    id = "s1",
                    label = "高德地图关键词导航（示例）",
                    uri = "androidamap://keywordNavi?sourceApplication=LeapFlow&keyword=故宫&style=2"
                )
            )
        ),
        Workflow(
            id = "tpl_wechat_transit",
            name = "微信乘车码小程序",
            subtitle = "提亮屏幕 + 下拉直达指定小程序",
            category = "出行",
            iconKey = "transit",
            colorKey = "graphite",
            actions = listOf(
                ActionStep.SetBrightness("s1", percent = 95, continueOnError = true),
                ActionStep.OpenApp("s2", appName = "微信", packageName = "com.tencent.mm"),
                ActionStep.Delay("s3", millis = 600L),
                ActionStep.UiGesture("s4", "下拉呼出小程序栏", 0.50f, 0.22f, 0.50f, 0.82f),
                ActionStep.UiWaitAndClick("s5", targetText = "羊城通", timeoutMs = 4500L)
            )
        ),
        Workflow(
            id = "tpl_alipay_transit",
            name = "支付宝乘车码",
            subtitle = "拉满亮度 + 极速深链直达",
            category = "出行",
            iconKey = "scan",
            colorKey = "graphite",
            actions = listOf(
                ActionStep.SetBrightness("s1", percent = 100, continueOnError = true),
                ActionStep.OpenUri("s2", "支付宝乘车码", "alipays://platformapi/startapp?appId=20002047&chInfo=xiaomi_wallet_kjzm&scene=busMetro")
            )
        ),
        Workflow(
            id = "tpl_ai_summary",
            name = "剪贴板 HTTP 回显示例",
            subtitle = "用示例接口验证请求与 JSONPath，可替换为自己的 AI Webhook",
            category = "效率",
            iconKey = "sparkles",
            colorKey = "cobalt",
            actions = listOf(
                ActionStep.HttpRequest(
                    id = "s1",
                    label = "发送剪贴板到示例接口",
                    method = "POST",
                    url = "https://httpbin.org/post",
                    bodyTemplate = "{\"text\":\"{{clipboard}}\"}",
                    jsonExtractPath = "json.text",
                    saveToVar = "ai_summary"
                ),
                ActionStep.ShowMessage(
                    id = "s2",
                    title = "接口返回结果",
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
                ActionStep.SetBrightness("a1", percent = 95, continueOnError = true),
                ActionStep.OpenApp("a2", appName = "微信", packageName = "com.tencent.mm"),
                ActionStep.Delay("a3", millis = 600L),
                ActionStep.UiGesture("a4", "下拉打开最近小程序", 0.50f, 0.22f, 0.50f, 0.82f),
                ActionStep.UiWaitAndClick("a5", targetText = "羊城通", timeoutMs = 4500L)
            ),
            lastRunSummary = "内置场景"
        ),
        Workflow(
            id = "wf_baidu_home",
            name = "百度地图导航示例",
            subtitle = "驾车到示例终点（可修改目的地）",
            category = "出行",
            iconKey = "navigation",
            colorKey = "cobalt",
            showInQuickSheet = true,
            sortOrder = 1,
            actions = listOf(
                ActionStep.SetVolume("b1", streamLabel = "媒体", percent = 70, continueOnError = true),
                ActionStep.OpenUri(
                    id = "b2",
                    label = "百度地图驾车导航（示例）",
                    uri = "baidumap://map/direction?origin=我的位置&destination=故宫&mode=driving&coord_type=bd09ll&src=andr.leapflow.app"
                )
            ),
            lastRunSummary = "内置场景"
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
                ActionStep.SetBrightness("c1", percent = 90, continueOnError = true),
                ActionStep.OpenUri("c2", "支付宝扫一扫", "alipays://platformapi/startapp?appId=10000007")
            ),
            lastRunSummary = "内置场景"
        ),
        Workflow(
            id = "wf_ai_clip",
            name = "剪贴板 HTTP 回显",
            subtitle = "示例接口验证请求与提取，可改为 AI 接口",
            category = "效率",
            iconKey = "sparkles",
            colorKey = "cobalt",
            showInQuickSheet = true,
            sortOrder = 3,
            actions = listOf(
                ActionStep.HttpRequest(
                    id = "d1",
                    label = "发送剪贴板到示例接口",
                    method = "POST",
                    url = "https://httpbin.org/post",
                    bodyTemplate = "{\"content\":\"{{clipboard}}\"}",
                    jsonExtractPath = "json.content",
                    saveToVar = "summary"
                ),
                ActionStep.ShowMessage("d2", "接口返回结果", "{{summary}}")
            ),
            lastRunSummary = "内置场景"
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
            lastRunSummary = "内置场景"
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
                ActionStep.SetDnd("f2", enabled = true, continueOnError = true),
                ActionStep.ShowMessage("f3", "专注已开启", "已静音并切换勿扰模式")
            ),
            lastRunSummary = "内置场景"
        ),
        Workflow(
            id = "auto_car_home",
            name = "上车自动导航示例",
            subtitle = "连上示例车载蓝牙后打开百度地图路线",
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
                    label = "百度地图驾车导航（示例）",
                    uri = "baidumap://map/direction?origin=我的位置&destination=故宫&mode=driving&coord_type=bd09ll&src=andr.leapflow.app"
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
            workflowName = "LeapFlow 引擎就绪",
            triggerSource = "系统自检",
            timestampLabel = "刚刚",
            durationMs = 12L,
            success = true,
            detail = "持久化存储、执行引擎与无障碍自动化模块已就绪"
        )
    )
}
