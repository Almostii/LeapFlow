package com.leapflow.app.core.engine

import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import java.util.concurrent.atomic.AtomicInteger

/**
 * 外部应用 / 深链启动统一入口：
 * - 规范化 URI：对中文、空格与非法字符做 UTF-8 百分号编码，同时保留已有 %XX 与 URI 保留字符
 * - 已知协议绑定目标包名，避免链接被浏览器或错误应用截获
 * - 启动前校验应用安装状态与组件导出/启用状态，给出可读的中文失败原因
 * - 通过 PendingIntent + Android 14+ 后台启动豁免模式提升侧键/后台拉起成功率
 */
object ExternalIntentLauncher {

    const val MUSE_PACKAGE = "com.facebook.aura"

    private val requestCodeSeq = AtomicInteger(1000)

    private data class SchemeBinding(val packageName: String, val appLabel: String)

    private val schemeBindings = mapOf(
        "baidumap" to SchemeBinding("com.baidu.BaiduMap", "百度地图"),
        "bdapp" to SchemeBinding("com.baidu.BaiduMap", "百度地图"),
        "androidamap" to SchemeBinding("com.autonavi.minimap", "高德地图"),
        "amapuri" to SchemeBinding("com.autonavi.minimap", "高德地图"),
        "alipays" to SchemeBinding("com.eg.android.AlipayGphone", "支付宝"),
        "alipay" to SchemeBinding("com.eg.android.AlipayGphone", "支付宝"),
        "weixin" to SchemeBinding("com.tencent.mm", "微信"),
        "hatch" to SchemeBinding(MUSE_PACKAGE, "Muse")
    )

    private const val ALLOWED_URI_ASCII =
        "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~:/?#[]@!$&'()*+,;="

    /**
     * 规范化用户填写或模板渲染后的 URI：
     * 去掉首尾空白，把中文、空格及非法字符做 UTF-8 百分号编码；
     * 已存在的 %XX 编码保持原样，避免 `{{var|urlencode}}` 被二次编码。
     */
    fun normalizeUri(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val sb = StringBuilder(trimmed.length + 16)
        var i = 0
        while (i < trimmed.length) {
            val cp = trimmed.codePointAt(i)
            val charCount = Character.charCount(cp)
            if (cp == '%'.code && i + 2 < trimmed.length &&
                trimmed[i + 1].isHexDigit() && trimmed[i + 2].isHexDigit()
            ) {
                sb.append(trimmed, i, i + 3)
                i += 3
                continue
            }
            if (cp < 128 && ALLOWED_URI_ASCII.indexOf(cp.toChar()) >= 0) {
                sb.append(cp.toChar())
            } else {
                sb.append(percentEncodeUtf8(String(Character.toChars(cp))))
            }
            i += charCount
        }
        return sb.toString()
    }

    internal fun percentEncodeUtf8(text: String): String {
        val androidEncoded = runCatching { Uri.encode(text) }.getOrNull()
        if (androidEncoded != null) return androidEncoded
        val bytes = text.toByteArray(Charsets.UTF_8)
        val out = StringBuilder(bytes.size * 3)
        for (b in bytes) {
            val v = b.toInt() and 0xFF
            val ch = v.toChar()
            if ((ch in 'A'..'Z') || (ch in 'a'..'z') || (ch in '0'..'9') || ch == '_' || ch == '-' || ch == '!' || ch == '.' || ch == '~' || ch == '\'' || ch == '(' || ch == ')' || ch == '*') {
                out.append(ch)
            } else {
                out.append('%')
                out.append("0123456789ABCDEF"[v ushr 4])
                out.append("0123456789ABCDEF"[v and 0x0F])
            }
        }
        return out.toString()
    }

    /** 将 URI 协议头统一为小写，避免 `BAIDUMAP://` 这类写法导致系统匹配失败。 */
    private fun normalizeScheme(uriString: String): String {
        val colon = uriString.indexOf(':')
        if (colon <= 0) return uriString
        val scheme = uriString.substring(0, colon)
        val validScheme = scheme.all { it.isLetterOrDigit() || it == '+' || it == '-' || it == '.' }
        return if (validScheme) scheme.lowercase() + uriString.substring(colon) else uriString
    }

    fun resolveLaunchActivityName(pm: PackageManager, packageName: String): String? {
        val launchIntent = runCatching { pm.getLaunchIntentForPackage(packageName) }.getOrNull()
            ?: return null
        return launchIntent.component?.className
            ?: resolveActivity(pm, launchIntent)?.activityInfo?.name
    }

    fun buildAppLaunchIntent(
        context: Context,
        packageName: String,
        appLabel: String = ""
    ): Intent {
        val pkg = packageName.trim()
        if (pkg.isEmpty()) throw IllegalStateException("打开应用失败：缺少包名")
        val pm = context.packageManager
        val displayName = appLabel.trim().ifBlank { pkg }
        val info = applicationInfoOf(pm, pkg)
            ?: throw IllegalStateException("未安装应用：$displayName（$pkg）")
        if (!info.enabled) throw IllegalStateException("应用「$displayName」已被系统停用")
        val launchIntent = pm.getLaunchIntentForPackage(pkg)
            ?: throw IllegalStateException("应用「$displayName」没有可启动的主界面")
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return launchIntent
    }

    fun buildActivityIntent(
        context: Context,
        packageName: String,
        activityName: String,
        label: String = ""
    ): Intent {
        val pkg = packageName.trim()
        val rawActivity = activityName.trim()
        if (pkg.isEmpty() || rawActivity.isEmpty()) {
            throw IllegalStateException("页面配置不完整：缺少包名或页面类名")
        }
        val pm = context.packageManager
        val appInfo = applicationInfoOf(pm, pkg)
            ?: throw IllegalStateException("未安装应用（$pkg）")
        if (!appInfo.enabled) throw IllegalStateException("应用已被系统停用（$pkg）")
        val fullActivity = if (rawActivity.startsWith(".")) "$pkg$rawActivity" else rawActivity
        val component = ComponentName(pkg, fullActivity)
        val displayLabel = label.trim().ifBlank { fullActivity.substringAfterLast('.') }
        val info = activityInfoOf(pm, component)
            ?: throw IllegalStateException(
                "目标应用不存在页面「$displayLabel」，可能已被版本移除"
            )
        if (!info.enabled) throw IllegalStateException("目标页面已被应用禁用，无法启动")
        if (!info.exported) throw IllegalStateException("目标页面未对外开放，无法从 LeapFlow 直接启动")
        if (!info.permission.isNullOrBlank()) {
            throw IllegalStateException("目标页面需要额外权限，无法直接启动")
        }
        if (pkg == MUSE_PACKAGE) {
            val launchActivity = resolveLaunchActivityName(pm, pkg)
            if (launchActivity.isNullOrBlank() || fullActivity != launchActivity) {
                throw IllegalStateException(
                    "Muse 不对外开放 Space 等内部页面；请改用「打开应用」进入主界面，或在 Muse 内用「添加到主屏幕」创建 Space 快捷方式"
                )
            }
        }
        return Intent().apply {
            this.component = component
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun buildUriIntent(context: Context, rawUri: String): Intent {
        val raw = rawUri.trim()
        if (raw.isEmpty()) throw IllegalStateException("链接为空，请检查 URI 参数")

        if (raw.startsWith("android.settings.") ||
            raw.startsWith("android.media.action.") ||
            raw.startsWith("android.intent.action.")
        ) {
            val intent = Intent(raw).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            if (resolveActivity(context.packageManager, intent) == null) {
                throw IllegalStateException("当前系统不支持该系统动作（$raw）")
            }
            return intent
        }

        if (raw.startsWith("intent:", ignoreCase = true)) {
            val parsed = runCatching {
                Intent.parseUri(normalizeUri(raw), Intent.URI_INTENT_SCHEME)
            }.getOrNull() ?: throw IllegalStateException("Intent 链接格式无效，请检查 intent: URI")
            parsed.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (resolveActivity(context.packageManager, parsed) == null) {
                throw IllegalStateException("未找到可处理该 Intent 链接的应用")
            }
            return parsed
        }

        val normalized = normalizeScheme(normalizeUri(raw))
        val uri = Uri.parse(normalized)
        val scheme = uri.scheme?.lowercase().orEmpty()
        if (scheme.isBlank()) {
            throw IllegalStateException("链接格式无效：缺少协议头（例如 baidumap:// 或 https://）")
        }
        if (scheme == "hatch") {
            throw IllegalStateException(
                "Muse 不支持从外部直接打开指定 Space；请在 Muse 内进入该 Space，点右侧「⋮」选「添加到主屏幕」创建快捷方式"
            )
        }

        val binding = schemeBindings[scheme]
        if (binding != null) {
            checkBoundPackage(context, binding)
        }
        validateKnownMapUri(uri, scheme)
        val action = if (scheme == "tel") Intent.ACTION_DIAL else Intent.ACTION_VIEW
        val intent = Intent(action, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (binding != null) setPackage(binding.packageName)
        }
        if (resolveActivity(context.packageManager, intent) == null) {
            throw IllegalStateException(
                when {
                    binding != null ->
                        "「${binding.appLabel}」当前版本不支持该链接（$scheme://），请更新应用或检查链接参数"
                    scheme == "http" || scheme == "https" -> "未找到可打开网页的浏览器"
                    else -> "未找到可处理该链接（$scheme://）的应用"
                }
            )
        }
        return intent
    }

    /**
     * 通过 PendingIntent 发送启动请求；Android 14+ 显式申请后台启动模式，
     * 兼容侧键触发、透明面板关闭后执行以及无悬浮窗场景。
     */
    fun launch(context: Context, intent: Intent) {
        val requestCode = requestCodeSeq.incrementAndGet()
        val pendingIntent = try {
            PendingIntent.getActivity(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
        } catch (e: Exception) {
            throw IllegalStateException("无法创建启动请求：${e.message ?: "系统拒绝"}")
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val bgMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
                    ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_ALWAYS
                } else {
                    @Suppress("DEPRECATION")
                    ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                }
                val options = ActivityOptions.makeBasic()
                    .setPendingIntentBackgroundActivityStartMode(bgMode)
                    .toBundle()
                pendingIntent.send(options)
            } else {
                pendingIntent.send()
            }
        } catch (e: PendingIntent.CanceledException) {
            throw IllegalStateException("启动请求已失效，请重试")
        } catch (e: SecurityException) {
            throw IllegalStateException("系统拒绝后台启动目标页面，请检查「悬浮窗 / 后台弹出界面」权限")
        } catch (e: ActivityNotFoundException) {
            throw IllegalStateException("未找到可处理的目标页面")
        } catch (e: Exception) {
            val detail = e.message.orEmpty()
            throw IllegalStateException(
                when {
                    detail.contains("Unable to find explicit", ignoreCase = true) ||
                        detail.contains("does not exist", ignoreCase = true) -> "目标页面不存在或已被移除"
                    detail.contains("background activity", ignoreCase = true) ->
                        "系统限制了后台启动，请允许 LeapFlow 后台弹出界面"
                    else -> "无法启动目标页面：${detail.ifBlank { "系统拒绝" }}"
                }
            )
        } finally {
            pendingIntent.cancel()
        }
    }

    /**
     * 对百度 / 高德地图的固定协议做必填参数体检，避免打开 App 后因缺参停留在首页。
     * 只校验官方文档明确必填且与路线能否生成直接相关的参数，不限制可选偏好。
     */
    private fun validateKnownMapUri(uri: Uri, scheme: String) {
        val host = uri.host?.lowercase().orEmpty()
        val path = uri.path?.lowercase().orEmpty().trimEnd('/')
        when {
            scheme == "baidumap" || scheme == "bdapp" -> when {
                host == "map" && path == "/direction" -> {
                    if (queryValue(uri, "destination") == null &&
                        queryValue(uri, "destination_uid") == null
                    ) {
                        throw IllegalStateException(
                            "百度地图路线规划缺少终点参数 destination（仅填地点名即可，如 destination=故宫，不要加 name:）"
                        )
                    }
                    if (queryValue(uri, "coord_type") == null) {
                        throw IllegalStateException("百度地图路线规划缺少坐标类型参数，请补上 coord_type=bd09ll")
                    }
                    if (queryValue(uri, "src") == null) {
                        throw IllegalStateException("百度地图链接缺少来源参数 src，请补上 src=andr.leapflow.app")
                    }
                }

                host == "map" && path == "/navi" -> {
                    if (queryValue(uri, "query") == null &&
                        queryValue(uri, "location") == null &&
                        queryValue(uri, "uid") == null
                    ) {
                        throw IllegalStateException(
                            "百度地图驾车导航缺少终点参数（请填写 query=故宫，或 location=纬度,经度）"
                        )
                    }
                    if (queryValue(uri, "coord_type") == null) {
                        throw IllegalStateException("百度地图驾车导航缺少坐标类型参数，请补上 coord_type=bd09ll")
                    }
                    if (queryValue(uri, "src") == null) {
                        throw IllegalStateException("百度地图链接缺少来源参数 src，请补上 src=andr.leapflow.app")
                    }
                }
            }

            scheme == "androidamap" && host == "keywordnavi" -> {
                if (queryValue(uri, "keyword") == null) {
                    throw IllegalStateException("高德地图关键词导航缺少终点关键词 keyword（如 keyword=故宫）")
                }
                if (queryValue(uri, "sourceApplication") == null) {
                    throw IllegalStateException("高德地图链接缺少来源参数 sourceApplication（如 sourceApplication=LeapFlow）")
                }
            }

            scheme == "amapuri" && host == "route" && path == "/plan" -> {
                if (queryValue(uri, "dlat") == null || queryValue(uri, "dlon") == null) {
                    throw IllegalStateException(
                        "高德路线规划缺少终点经纬度 dlat/dlon，仅填写地点名称无法生成路线；请改用 androidamap://keywordNavi?sourceApplication=LeapFlow&keyword=故宫&style=2"
                    )
                }
                if (queryValue(uri, "t") == null) {
                    throw IllegalStateException("高德路线规划缺少出行方式参数 t（0 驾车、1 公交、2 步行）")
                }
            }
        }
    }

    private fun queryValue(uri: Uri, key: String): String? =
        runCatching { uri.getQueryParameter(key) }
            .getOrNull()
            ?.trim()
            ?.takeIf { it.isNotEmpty() }

    private fun checkBoundPackage(context: Context, binding: SchemeBinding) {
        val info = applicationInfoOf(context.packageManager, binding.packageName)
            ?: throw IllegalStateException(
                "未安装「${binding.appLabel}」（${binding.packageName}），请先安装后再试"
            )
        if (!info.enabled) {
            throw IllegalStateException("「${binding.appLabel}」已被系统停用，请先在系统设置中启用")
        }
    }

    private fun applicationInfoOf(pm: PackageManager, packageName: String): ApplicationInfo? =
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
        }.getOrNull()

    private fun activityInfoOf(pm: PackageManager, component: ComponentName): ActivityInfo? =
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getActivityInfo(component, PackageManager.ComponentInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getActivityInfo(component, 0)
            }
        }.getOrNull()

    private fun resolveActivity(
        pm: PackageManager,
        intent: Intent
    ) = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.resolveActivity(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.resolveActivity(intent, 0)
        }
    }.getOrNull()

    private fun Char.isHexDigit(): Boolean =
        this in '0'..'9' || this in 'a'..'f' || this in 'A'..'F'
}
