package com.leapflow.app.core.engine

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import java.util.concurrent.ConcurrentHashMap

data class ScannedAppItem(
    val appLabel: String,
    val packageName: String,
    val readableCount: Int,
    val totalExportedCount: Int
)

enum class ScannedEntryKind {
    CURATED_URI,      // 官方精选直达协议（100% 稳定，优先置顶）
    NAMED_ACTIVITY,   // 原生中文名或语义识别出的清晰功能页
    RAW_ACTIVITY      // 未识别的底层原始页面（默认折叠隐藏）
}

data class ScannedActivityEntry(
    val id: String,
    val title: String,          // 面向普通用户的通俗中文功能名
    val subtitle: String,       // 简短说明或精简类名
    val packageName: String,
    val activityName: String = "",
    val uri: String? = null,    // 非空时走 OpenUri（精选直达），否则走 OpenActivity / OpenApp
    val kind: ScannedEntryKind = ScannedEntryKind.NAMED_ACTIVITY,
    val launchAsApp: Boolean = false // 为 true 时按「打开应用」处理（Muse 等仅公开主界面）
)

/**
 * 面向普通用户的已装应用深层入口扫描器（免 Root、免开发者模式）：
 * 1. 自动过滤第三方 SDK 回调、广告、推送、闪屏等垃圾 Activity
 * 2. 优先展示官方精选中文直达协议（支付宝/地图/常用 App）
 * 3. 自动将常见英文 Activity 名翻译为通俗中文功能名（拍照/语音/翻译/扫码/搜索/新建等）
 * 4. 需要 Intent 数据/参数才能工作的导出页自动降级到「原始入口」，避免误当作直达功能
 */
object AppDeepScanner {

    private val noisePatterns = listOf(
        "wxentry", "wxpayentry", "wxapi", "authactivity", "oauth", "callback",
        "bridge", "proxy", "stub", "empty", "translucent", "transparent",
        "splash", "welcome", "adactivity", "advert", "interstitial", "reward",
        "mipush", "getui", "jpush", "umeng", "hms.", "gms.", "androidx.",
        "grantpermissions", "permission", "thirdparty", "qqauth", "weibo",
        "alipayresult", "tencent.tauth", "assistactivity", "crash", "debug",
        "leakcanary", "fileprovider", "receiver", "dispatcher", "routeractivity",
        "deeplinkactivity", "schemehandle", "linkactivity", "internal"
    )

    /**
     * 明显属于 Intent 处理器/选择器/中转页的类名：不直接作为推荐直达，
     * 仅以原始入口形式折叠展示，避免普通用户添加后点击无反应。
     */
    private val riskyComponentPatterns = listOf(
        "handler", "deeplink", "scheme", "processtext", "share", "intent",
        "picker", "webview", "browser", "widget", "packagefinder", "finder",
        "auth", "login", "permission", "grant", "redirect", "result", "router",
        "processor", "callback", "bridge", "proxy"
    )

    private val semanticRules: List<Pair<List<String>, String>> = listOf(
        listOf("qrcode", "qr", "barcode", "scanner", "scan", "capture") to "扫一扫 / 扫码",
        listOf("paycode", "payment", "pay", "wallet", "cashier") to "付款码 / 钱包",
        listOf("transit", "metro", "subway", "buscard", "buscode", "ridecode") to "乘车码 / 出行",
        listOf("translate", "translation", "translator", "interpret") to "翻译",
        listOf("voice", "speech", "record", "recorder", "audio", "mic", "asr") to "语音 / 录音",
        listOf("camera", "photo", "shoot", "lens", "ocr") to "拍照 / 识别",
        listOf("navi", "navigation", "navigator", "direction", "route") to "路线 / 导航",
        listOf("search", "query", "lookup") to "快速搜索",
        listOf("compose", "create", "newnote", "editor", "write", "memo", "newpost") to "快速新建 / 记录",
        listOf("note", "notes", "notebook") to "笔记",
        listOf("setting", "settings", "preference", "preferences") to "应用设置",
        listOf("alarm", "timer", "clock", "countdown") to "闹钟 / 计时",
        listOf("calendar", "schedule", "todo", "task") to "日程 / 待办",
        listOf("music", "player", "song", "play") to "音乐播放",
        listOf("profile", "mine", "account", "user") to "个人主页 / 账户",
        listOf("share", "send") to "分享内容",
        listOf("main", "home", "launcher", "index") to "应用主页"
    )

    private data class CachedScan(
        val lastUpdateTime: Long,
        val entries: List<ScannedActivityEntry>,
        val labelsLoaded: Boolean,
        val deepApkInspected: Boolean
    )

    private val entriesCache = ConcurrentHashMap<String, CachedScan>()

    fun listInstalledApps(context: Context): List<ScannedAppItem> {
        val pm = context.packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveList = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(launcherIntent, 0)
        }
        val implicitHandlers = implicitPayloadHandlers(pm)
        return resolveList
            .distinctBy { it.activityInfo.packageName }
            .map { info ->
                val pkg = info.activityInfo.packageName
                val appLabel = info.loadLabel(pm).toString().ifBlank { pkg }
                // 一级应用列表跳过跨 APK 的 ActivityInfo.loadLabel 重开销，仅用精选协议与类名语义快速统计
                val allEntries = scanEntriesCached(
                    pm = pm,
                    packageName = pkg,
                    appLabel = appLabel,
                    implicitHandlers = implicitHandlers,
                    loadActivityLabels = false,
                    includeDeepApkInspect = false
                )
                val readable = allEntries.count { it.kind != ScannedEntryKind.RAW_ACTIVITY }
                ScannedAppItem(
                    appLabel = appLabel,
                    packageName = pkg,
                    readableCount = readable,
                    totalExportedCount = allEntries.size
                )
            }
            .sortedWith(
                compareByDescending<ScannedAppItem> { it.readableCount }
                    .thenBy { it.appLabel.lowercase() }
            )
    }

    fun scanEntries(context: Context, packageName: String): List<ScannedActivityEntry> {
        val pm = context.packageManager
        val appLabel = runCatching {
            val ai = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(ai).toString()
        }.getOrDefault(packageName)
        return scanEntriesCached(
            pm = pm,
            packageName = packageName,
            appLabel = appLabel,
            implicitHandlers = implicitPayloadHandlers(pm),
            loadActivityLabels = true,
            includeDeepApkInspect = true
        )
    }

    private fun scanEntriesCached(
        pm: PackageManager,
        packageName: String,
        appLabel: String,
        implicitHandlers: Set<String>,
        loadActivityLabels: Boolean,
        includeDeepApkInspect: Boolean
    ): List<ScannedActivityEntry> {
        val pkgInfo = getPackageActivities(pm, packageName, includeMetaData = includeDeepApkInspect)
        val updateTime = pkgInfo?.lastUpdateTime ?: -1L
        val cached = entriesCache[packageName]
        if (cached != null &&
            cached.lastUpdateTime == updateTime &&
            (!loadActivityLabels || cached.labelsLoaded) &&
            (!includeDeepApkInspect || cached.deepApkInspected)
        ) {
            return cached.entries
        }
        val scanned = scanEntriesInternal(
            pm = pm,
            packageName = packageName,
            appLabel = appLabel,
            pkgInfo = pkgInfo,
            implicitHandlers = implicitHandlers,
            loadActivityLabels = loadActivityLabels,
            includeDeepApkInspect = includeDeepApkInspect
        )
        entriesCache[packageName] = CachedScan(
            lastUpdateTime = updateTime,
            entries = scanned,
            labelsLoaded = loadActivityLabels,
            deepApkInspected = includeDeepApkInspect
        )
        return scanned
    }

    fun testLaunchEntry(context: Context, entry: ScannedActivityEntry): Result<Unit> = runCatching {
        val intent = when {
            entry.launchAsApp -> ExternalIntentLauncher.buildAppLaunchIntent(
                context = context,
                packageName = entry.packageName,
                appLabel = entry.title.substringBefore(" ·")
            )
            !entry.uri.isNullOrBlank() -> ExternalIntentLauncher.buildUriIntent(context, entry.uri)
            entry.activityName.isNotBlank() -> ExternalIntentLauncher.buildActivityIntent(
                context = context,
                packageName = entry.packageName,
                activityName = entry.activityName,
                label = entry.title
            )
            else -> throw IllegalStateException("该入口缺少可启动的目标页面")
        }
        ExternalIntentLauncher.launch(context, intent)
    }

    private fun scanEntriesInternal(
        pm: PackageManager,
        packageName: String,
        appLabel: String,
        pkgInfo: PackageInfo?,
        implicitHandlers: Set<String>,
        loadActivityLabels: Boolean,
        includeDeepApkInspect: Boolean
    ): List<ScannedActivityEntry> {
        val curated = curatedEntriesFor(pm, packageName)
        // Muse 的 Space 属于受签名校验保护的内部页面，无第三方外部直达通道：
        // 仅保留经过验证的主界面入口，不再扫描导出页避免误标为「空间 / 笔记」。
        if (packageName == ExternalIntentLauncher.MUSE_PACKAGE) return curated

        if (pkgInfo?.applicationInfo?.enabled == false) return curated

        val seenUris = HashSet<String>()
        val seenTitles = HashSet<String>()
        val curatedActivities = HashSet<String>()
        for (c in curated) {
            c.uri?.takeIf { it.isNotBlank() }?.let { seenUris += it }
            seenTitles += c.title.lowercase()
            if (c.activityName.isNotBlank()) {
                curatedActivities += ApkManifestInspector.normalizeClassName(packageName, c.activityName)
            }
        }

        // 1. 免 Root 自动解析 APK 官方静态长按快捷方式（shortcuts.xml）
        val staticShortcuts = if (includeDeepApkInspect) {
            ApkManifestInspector.scanStaticShortcuts(pm, packageName, pkgInfo)
                .mapNotNull { sc ->
                    val displayTitle = "$appLabel · ${sc.label}"
                    if (!seenUris.add(sc.intentUri) || displayTitle.lowercase() in seenTitles) {
                        return@mapNotNull null
                    }
                    seenTitles += displayTitle.lowercase()
                    ScannedActivityEntry(
                        id = "static_sc_${packageName}_${sc.id}_${sc.intentUri.hashCode()}",
                        title = displayTitle,
                        subtitle = "应用官方静态快捷方式（长按图标同款）",
                        packageName = packageName,
                        activityName = sc.targetActivity,
                        uri = sc.intentUri,
                        kind = ScannedEntryKind.CURATED_URI
                    )
                }
        } else {
            emptyList()
        }

        // 2. 免 Root 解析 APK Manifest 中已导出 Activity 的自定义 Action（自动拼 intent: 显式组件链接）
        val manifestActions = if (includeDeepApkInspect) {
            ApkManifestInspector.scanManifestCustomActions(packageName, pkgInfo)
                .mapNotNull { ma ->
                    val intentUri = ApkManifestInspector.buildExplicitActionIntentUri(
                        packageName = packageName,
                        activityName = ma.activityName,
                        action = ma.action
                    )
                    if (!seenUris.add(intentUri)) return@mapNotNull null
                    val actionTail = ma.action.substringAfterLast('.')
                    val actShort = ma.activityName.substringAfterLast('.')
                    val semantic = inferSemanticTitle(actionTail) ?: inferSemanticTitle(actShort)
                    val title = if (semantic != null) {
                        "$appLabel · $semantic"
                    } else {
                        humanizeCamelCase(actionTail.replace('_', ' '))
                    }
                    val kind = if (semantic != null) {
                        ScannedEntryKind.NAMED_ACTIVITY
                    } else {
                        ScannedEntryKind.RAW_ACTIVITY
                    }
                    ScannedActivityEntry(
                        id = "mf_act_${ma.activityName}_${ma.action}",
                        title = title,
                        subtitle = "接口动作：${ma.action.substringAfterLast('.')}",
                        packageName = packageName,
                        activityName = ma.activityName,
                        uri = intentUri,
                        kind = kind
                    )
                }
        } else {
            emptyList()
        }

        val activities = pkgInfo?.activities ?: emptyArray()

        val scanned = activities
            .filter { info ->
                info.exported && info.enabled && info.permission.isNullOrBlank() &&
                    ApkManifestInspector.normalizeClassName(packageName, info.name) !in curatedActivities
            }
            .distinctBy { it.name }
            .mapNotNull { info ->
                val fullLower = info.name.lowercase()
                val shortName = info.name.substringAfterLast('.')
                val shortLower = shortName.lowercase()
                val isNoise = noisePatterns.any { fullLower.contains(it) }
                if (isNoise) return@mapNotNull null

                val isRisky = riskyComponentPatterns.any { shortLower.contains(it) } ||
                    "${packageName}/${info.name}" in implicitHandlers

                val rawLabel = if (loadActivityLabels && info.labelRes != 0) {
                    runCatching { info.loadLabel(pm).toString().trim() }.getOrDefault("")
                } else if (loadActivityLabels && info.nonLocalizedLabel != null) {
                    info.nonLocalizedLabel.toString().trim()
                } else {
                    info.nonLocalizedLabel?.toString()?.trim().orEmpty()
                }
                val hasDistinctNativeLabel = rawLabel.isNotBlank() &&
                    !rawLabel.equals(appLabel, ignoreCase = true) &&
                    !rawLabel.equals(packageName, ignoreCase = true) &&
                    !rawLabel.equals(shortName, ignoreCase = true)

                val semanticChinese = if (isRisky) null else inferSemanticTitle(shortName)

                val title: String
                val kind: ScannedEntryKind
                if (isRisky) {
                    title = if (hasDistinctNativeLabel) rawLabel else humanizeCamelCase(shortName)
                    kind = ScannedEntryKind.RAW_ACTIVITY
                } else when {
                    hasDistinctNativeLabel -> {
                        title = rawLabel
                        kind = ScannedEntryKind.NAMED_ACTIVITY
                    }
                    semanticChinese != null -> {
                        title = semanticChinese
                        kind = ScannedEntryKind.NAMED_ACTIVITY
                    }
                    else -> {
                        title = humanizeCamelCase(shortName)
                        kind = ScannedEntryKind.RAW_ACTIVITY
                    }
                }

                ScannedActivityEntry(
                    id = "act_${info.name}",
                    title = title,
                    subtitle = shortName,
                    packageName = packageName,
                    activityName = info.name,
                    uri = null,
                    kind = kind
                )
            }
            .sortedWith(
                compareBy<ScannedActivityEntry> { it.kind.ordinal }
                    .thenBy { it.title }
            )

        return curated + staticShortcuts + (manifestActions + scanned)
            .sortedWith(
                compareBy<ScannedActivityEntry> { it.kind.ordinal }
                    .thenBy { it.title }
            )
    }

    private fun inferSemanticTitle(shortName: String): String? {
        val tokens = tokenizeName(shortName)
        if (tokens.isEmpty()) return null
        val joined = tokens.joinToString("")
        for ((keywords, chineseName) in semanticRules) {
            val matched = keywords.any { keyword ->
                tokens.any { token ->
                    token == keyword ||
                        (keyword.length >= 4 && token.startsWith(keyword) && token.length <= keyword.length + 4)
                } || joined == keyword
            }
            if (matched) return chineseName
        }
        return null
    }

    private fun tokenizeName(shortName: String): List<String> {
        val base = shortName
            .removeSuffix("Activity")
            .removeSuffix("Impl")
            .replace(Regex("([a-z0-9])([A-Z])"), "$1 $2")
            .replace(Regex("([A-Z]+)([A-Z][a-z])"), "$1 $2")
            .replace(Regex("[^A-Za-z0-9]+"), " ")
        return base.split(' ')
            .map { it.lowercase() }
            .filter { it.isNotBlank() }
    }

    private fun humanizeCamelCase(shortName: String): String {
        val stripped = shortName
            .removeSuffix("Activity")
            .removeSuffix("UI")
            .removeSuffix("Page")
            .ifBlank { shortName }
        return stripped.replace(Regex("([a-z])([A-Z])"), "$1 $2")
    }

    /**
     * 主流高频 App 官方直达精选协议（通俗中文、参数完整、0 模拟点击）
     */
    private fun curatedEntriesFor(
        pm: PackageManager,
        packageName: String
    ): List<ScannedActivityEntry> = when (packageName) {
        "com.eg.android.AlipayGphone" -> listOf(
            curatedUri(packageName, "支付宝 · 扫一扫", "官方协议 0 延迟直达", "alipays://platformapi/startapp?appId=10000007"),
            curatedUri(packageName, "支付宝 · 付款码", "官方协议 0 延迟直达", "alipays://platformapi/startapp?appId=20000056&source=shortcut"),
            curatedUri(packageName, "支付宝 · 收款码", "直达个人收款二维码", "alipays://platformapi/startapp?appId=20000123"),
            curatedUri(packageName, "支付宝 · 乘车码", "公交 / 地铁刷码直达（小米实测）", "alipays://platformapi/startapp?appId=20002047&chInfo=xiaomi_wallet_kjzm&scene=busMetro"),
            curatedUri(packageName, "支付宝 · 账单", "直达近期消费明细", "alipays://platformapi/startapp?appId=20000003"),
            curatedUri(packageName, "支付宝 · 蚂蚁森林", "直达收取能量", "alipays://platformapi/startapp?appId=60000002")
        )

        "com.tencent.mm" -> listOf(
            curatedUri(packageName, "微信 · 扫一扫", "官方深链直达扫码界面", "weixin://dl/scan")
        )

        "com.xiaomi.scanner" -> listOf(
            ScannedActivityEntry(
                id = "curated_xiaomi_scanner",
                title = "小米扫一扫",
                subtitle = "直达系统扫码 / 识物界面",
                packageName = packageName,
                activityName = "com.xiaomi.scanner.app.ScanActivity",
                uri = null,
                kind = ScannedEntryKind.NAMED_ACTIVITY
            )
        )

        "com.baidu.BaiduMap" -> listOf(
            curatedUri(
                packageName,
                "百度地图 · 驾车路线规划",
                "示例终点「故宫」，添加后可修改 destination",
                "baidumap://map/direction?origin=我的位置&destination=故宫&mode=driving&coord_type=bd09ll&src=andr.leapflow.app"
            ),
            curatedUri(
                packageName,
                "百度地图 · 关键词导航",
                "示例关键词「故宫」，添加后可修改 query",
                "baidumap://map/navi?query=故宫&coord_type=bd09ll&src=andr.leapflow.app"
            )
        )

        "com.autonavi.minimap" -> listOf(
            curatedUri(
                packageName,
                "高德地图 · 关键词导航",
                "示例关键词「故宫」，添加后可修改 keyword",
                "androidamap://keywordNavi?sourceApplication=LeapFlow&keyword=故宫&style=2"
            ),
            curatedUri(
                packageName,
                "高德地图 · 驾车路线规划",
                "示例终点「故宫」，添加后可修改 dname",
                "androidamap://route?sourceApplication=LeapFlow&dname=故宫&dev=0&t=0"
            )
        )

        ExternalIntentLauncher.MUSE_PACKAGE -> {
            val launchActivity = ExternalIntentLauncher.resolveLaunchActivityName(pm, packageName)
            if (launchActivity.isNullOrBlank()) {
                emptyList()
            } else {
                listOf(
                    ScannedActivityEntry(
                        id = "curated_muse_main",
                        title = "Muse · 打开主界面",
                        subtitle = "Space 无法由外部直达，请在 Muse 内用「添加到主屏幕」创建快捷方式",
                        packageName = packageName,
                        activityName = launchActivity,
                        uri = null,
                        kind = ScannedEntryKind.NAMED_ACTIVITY,
                        launchAsApp = true
                    )
                )
            }
        }

        "com.miui.notes" -> listOf(
            curatedUri(
                packageName,
                "笔记 · 新建待办",
                "一键直达小米笔记待办创建页（小米 18 实测）",
                "intent:#Intent;action=com.miui.todo.shortcut.action.INSERT_OR_EDIT;component=com.miui.notes/.notesui.feature.note.presentation.list.AINoteListActivity;end"
            ),
            ScannedActivityEntry(
                id = "curated_miui_notes_new",
                title = "笔记 · 新建文字笔记",
                subtitle = "一键直达小米笔记新建编辑页",
                packageName = packageName,
                activityName = "com.miui.notes.ui.activity.CreateTextNoteBridgeActivity",
                kind = ScannedEntryKind.CURATED_URI
            ),
            ScannedActivityEntry(
                id = "curated_miui_notes_doodle",
                title = "笔记 · 新建涂鸦画板",
                subtitle = "一键直达小米笔记涂鸦/手写页",
                packageName = packageName,
                activityName = "com.miui.notes.ui.activity.CreateDoodleNoteBridgeActivity",
                kind = ScannedEntryKind.CURATED_URI
            )
        )

        "com.android.calendar", "com.xiaomi.calendar" -> listOf(
            curatedUri(
                packageName,
                "日历 · 新建日程",
                "拉起系统日历新建日程编辑页",
                "intent:#Intent;action=android.intent.action.INSERT;type=vnd.android.cursor.dir/event;end"
            )
        )

        "com.android.camera" -> listOf(
            curatedUri(packageName, "相机 · 直接拍照", "立即拉起相机拍照界面", "android.media.action.STILL_IMAGE_CAMERA"),
            curatedUri(packageName, "相机 · 直接录像", "立即拉起相机录像界面", "android.media.action.VIDEO_CAMERA")
        )

        "com.android.deskclock" -> listOf(
            curatedUri(packageName, "时钟 · 查看闹钟", "直达系统闹钟列表", "android.intent.action.SHOW_ALARMS"),
            curatedUri(packageName, "时钟 · 查看计时器", "直达系统倒计时界面", "android.intent.action.SHOW_TIMERS")
        )

        "com.android.settings" -> listOf(
            curatedUri(packageName, "系统 · Wi-Fi 设置", "直达无线网络页", "android.settings.WIFI_SETTINGS"),
            curatedUri(packageName, "系统 · 蓝牙设置", "直达蓝牙配对页", "android.settings.BLUETOOTH_SETTINGS"),
            curatedUri(packageName, "系统 · 快捷网络面板", "弹出底部 Wi-Fi/流量快捷开关面板", "android.settings.panel.action.INTERNET_CONNECTIVITY"),
            curatedUri(packageName, "系统 · 快捷音量面板", "弹出底部媒体/铃声/闹钟音量面板", "android.settings.panel.action.VOLUME")
        )

        else -> emptyList()
    }

    private fun curatedUri(pkg: String, title: String, subtitle: String, uri: String) =
        ScannedActivityEntry(
            id = "curated_${pkg}_${title}",
            title = title,
            subtitle = subtitle,
            packageName = pkg,
            uri = uri,
            kind = ScannedEntryKind.CURATED_URI
        )

    /**
     * 需要隐式 Intent 数据/类型才能正常工作的页面（分享、打开链接、文本处理、选择文件等）：
     * 通过 PackageManager 反查这些 action 的处理器，标记为原始入口，避免被误当作可直达功能。
     * 同时排除桌面 Launcher 入口，防止把带 LAUNCHER 的正常主页误降级。
     */
    private fun implicitPayloadHandlers(pm: PackageManager): Set<String> {
        val launchers = queryResolvedComponents(
            pm,
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        )
        val handlerIntents = listOf(
            Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")),
            Intent(Intent.ACTION_SEND).apply { type = "text/plain" },
            Intent(Intent.ACTION_SEND_MULTIPLE).apply { type = "text/plain" },
            Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:test@example.com")),
            Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:10086")),
            Intent(Intent.ACTION_ASSIST),
            Intent(Intent.ACTION_PROCESS_TEXT).apply { type = "text/plain" },
            Intent(Intent.ACTION_CREATE_SHORTCUT),
            Intent(Intent.ACTION_DIAL, Uri.parse("tel:10086")),
            Intent(Intent.ACTION_SEARCH),
            Intent(Intent.ACTION_WEB_SEARCH),
            Intent(Intent.ACTION_EDIT).apply { type = "*/*" },
            Intent(Intent.ACTION_INSERT).apply { type = "*/*" },
            Intent(Intent.ACTION_PICK).apply { type = "*/*" },
            Intent(Intent.ACTION_GET_CONTENT).apply { type = "*/*" },
            Intent(Intent.ACTION_OPEN_DOCUMENT).apply { type = "*/*" }
        )
        return handlerIntents
            .flatMapTo(mutableSetOf()) { queryResolvedComponents(pm, it) }
            .apply { removeAll(launchers) }
    }

    private fun queryResolvedComponents(pm: PackageManager, intent: Intent): List<String> =
        runCatching {
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, 0)
            }
            resolved.map { "${it.activityInfo.packageName}/${it.activityInfo.name}" }
        }.getOrDefault(emptyList())

    private fun getPackageActivities(
        pm: PackageManager,
        packageName: String,
        includeMetaData: Boolean = false
    ) = runCatching {
        val flags = if (includeMetaData) {
            PackageManager.GET_ACTIVITIES or PackageManager.GET_META_DATA
        } else {
            PackageManager.GET_ACTIVITIES
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(
                packageName,
                PackageManager.PackageInfoFlags.of(flags.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(packageName, flags)
        }
    }.getOrNull()
}
