package com.leapflow.app.core.engine

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build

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
    val uri: String? = null,    // 非空时走 OpenUri（精选直达），否则走 OpenActivity
    val kind: ScannedEntryKind = ScannedEntryKind.NAMED_ACTIVITY
)

/**
 * 面向普通用户的已装应用深层入口扫描器（免 Root、免开发者模式）：
 * 1. 自动过滤第三方 SDK 回调、广告、推送、闪屏等垃圾 Activity
 * 2. 优先展示官方精选中文直达协议（支付宝/地图/常用 App）
 * 3. 自动将常见英文 Activity 名翻译为通俗中文功能名（拍照/语音/翻译/扫码/搜索/新建等）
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

    private val semanticRules: List<Pair<List<String>, String>> = listOf(
        listOf("qrcode", "barcode", "scanner", "scan") to "扫一扫 / 二维码扫描",
        listOf("paycode", "barcodepay", "osp", "pay", "wallet") to "付款码 / 钱包",
        listOf("transit", "metro", "subway", "buscard", "buscode") to "乘车码 / 交通出行",
        listOf("translate", "interpret", "trans") to "翻译",
        listOf("voice", "speech", "record", "audio", "mic", "asr") to "语音 / 录音输入",
        listOf("camera", "capture", "photo", "shoot", "lens", "ocr") to "拍照 / 相机识别",
        listOf("navi", "direction", "route") to "路线 / 导航",
        listOf("search", "query", "lookup") to "快速搜索",
        listOf("compose", "create", "newnote", "editor", "write", "addnote", "memo") to "快速新建 / 记录",
        listOf("note", "space", "workspace", "folder", "vault") to "空间 / 笔记",
        listOf("setting", "preference", "config") to "应用设置",
        listOf("alarm", "timer", "clock", "countdown") to "闹钟 / 计时",
        listOf("calendar", "schedule", "todo", "task") to "日程 / 待办",
        listOf("music", "player", "song", "play") to "音乐播放",
        listOf("profile", "mine", "account", "user") to "个人主页 / 账户",
        listOf("share", "send") to "分享内容",
        listOf("main", "home", "launcher", "index") to "应用主页"
    )

    fun listInstalledApps(context: Context): List<ScannedAppItem> {
        val pm = context.packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveList = pm.queryIntentActivities(launcherIntent, 0)
        return resolveList
            .distinctBy { it.activityInfo.packageName }
            .map { info ->
                val pkg = info.activityInfo.packageName
                val appLabel = info.loadLabel(pm).toString().ifBlank { pkg }
                val allEntries = scanEntriesInternal(pm, pkg, appLabel)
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
        return scanEntriesInternal(pm, packageName, appLabel)
    }

    fun testLaunchEntry(context: Context, entry: ScannedActivityEntry): Result<Unit> = runCatching {
        val intent = when {
            !entry.uri.isNullOrBlank() && entry.uri.startsWith("android.settings.") -> {
                Intent(entry.uri).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            }
            !entry.uri.isNullOrBlank() -> {
                Intent(Intent.ACTION_VIEW, Uri.parse(entry.uri)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            else -> {
                Intent().apply {
                    component = ComponentName(entry.packageName, entry.activityName)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
        }
        context.startActivity(intent)
    }

    private fun scanEntriesInternal(
        pm: PackageManager,
        packageName: String,
        appLabel: String
    ): List<ScannedActivityEntry> {
        val curated = curatedEntriesFor(packageName)
        val pkgInfo = getPackageActivities(pm, packageName)
        val activities = pkgInfo?.activities ?: emptyArray()

        val scanned = activities
            .filter { info ->
                info.exported && info.enabled && info.permission.isNullOrBlank()
            }
            .distinctBy { it.name }
            .mapNotNull { info ->
                val fullLower = info.name.lowercase()
                val shortName = info.name.substringAfterLast('.')
                val isNoise = noisePatterns.any { fullLower.contains(it) }

                val rawLabel = runCatching { info.loadLabel(pm).toString().trim() }.getOrDefault("")
                val hasDistinctNativeLabel = rawLabel.isNotBlank() &&
                    !rawLabel.equals(appLabel, ignoreCase = true) &&
                    !rawLabel.equals(packageName, ignoreCase = true) &&
                    !rawLabel.equals(shortName, ignoreCase = true)

                val semanticChinese = inferSemanticTitle(shortName)

                val (title, kind) = when {
                    hasDistinctNativeLabel -> rawLabel to ScannedEntryKind.NAMED_ACTIVITY
                    !isNoise && semanticChinese != null -> semanticChinese to ScannedEntryKind.NAMED_ACTIVITY
                    isNoise -> return@mapNotNull null // 直接剔除垃圾 SDK / 广告 / 推送回调页
                    else -> humanizeCamelCase(shortName) to ScannedEntryKind.RAW_ACTIVITY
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

        return curated + scanned
    }

    private fun inferSemanticTitle(shortName: String): String? {
        val lower = shortName.lowercase()
        for ((keywords, chineseName) in semanticRules) {
            if (keywords.any { lower.contains(it) }) {
                return chineseName
            }
        }
        return null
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
     * 主流高频 App 官方直达精选协议（通俗中文、100% 稳定、0 模拟点击）
     */
    private fun curatedEntriesFor(packageName: String): List<ScannedActivityEntry> = when (packageName) {
        "com.eg.android.AlipayGphone" -> listOf(
            curatedUri(packageName, "支付宝 · 扫一扫", "官方协议 0 延迟直达", "alipays://platformapi/startapp?saId=10000007"),
            curatedUri(packageName, "支付宝 · 付款码", "官方协议 0 延迟直达", "alipays://platformapi/startapp?appId=20000056"),
            curatedUri(packageName, "支付宝 · 乘车码", "公交 / 地铁刷码直达", "alipays://platformapi/startapp?appId=200011235"),
            curatedUri(packageName, "支付宝 · 账单", "直达近期消费明细", "alipays://platformapi/startapp?appId=20000003"),
            curatedUri(packageName, "支付宝 · 蚂蚁森林", "直达收取能量", "alipays://platformapi/startapp?appId=60000002")
        )

        "com.baidu.BaiduMap" -> listOf(
            curatedUri(
                packageName,
                "百度地图 · 驾车路线规划",
                "添加后可修改终点小区或经纬度",
                "baidumap://map/direction?origin=我的位置&destination=家&mode=driving&coord_type=bd09ll&src=andr.leapflow.app"
            ),
            curatedUri(
                packageName,
                "百度地图 · 语音直接导航",
                "添加后修改 query 为目标地名",
                "baidumap://map/navi?query=家&src=andr.leapflow.app"
            )
        )

        "com.autonavi.minimap" -> listOf(
            curatedUri(
                packageName,
                "高德地图 · 直接驾车导航",
                "添加后修改 keyword 为目的地",
                "androidamap://keywordNavi?sourceApplication=LeapFlow&keyword=家&style=2"
            ),
            curatedUri(
                packageName,
                "高德地图 · 公交/地铁路线",
                "公共交通一键规划",
                "amapuri://route/plan/?sourceApplication=LeapFlow&dname=家&dev=0&t=1"
            )
        )

        "com.android.settings" -> listOf(
            curatedUri(packageName, "系统 · Wi-Fi 设置", "直达无线网络页", "android.settings.WIFI_SETTINGS"),
            curatedUri(packageName, "系统 · 蓝牙设置", "直达蓝牙配对页", "android.settings.BLUETOOTH_SETTINGS")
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

    private fun getPackageActivities(pm: PackageManager, packageName: String) = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(
                packageName,
                PackageManager.PackageInfoFlags.of(PackageManager.GET_ACTIVITIES.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(packageName, PackageManager.GET_ACTIVITIES)
        }
    }.getOrNull()
}
