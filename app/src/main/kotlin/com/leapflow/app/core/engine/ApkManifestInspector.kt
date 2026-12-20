package com.leapflow.app.core.engine

import android.content.ComponentName
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.res.Resources
import android.content.res.XmlResourceParser
import android.net.Uri
import android.os.Build
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipFile

/**
 * 免 Root APK 清单与静态快捷方式解析器：
 * 1. 通过目标应用 `Resources.getXml(shortcutsResId)` 读取官方 `shortcuts.xml`（即长按桌面图标弹出的快捷菜单），
 *    自动提取本地化中文标题与完整 Intent（含 action / component / data / extras），并校验目标导出可启动。
 * 2. 通过轻量纯 Kotlin 二进制 AXML 解析器读取 APK 内的 `AndroidManifest.xml`，
 *    提取已导出 Activity 声明的自定义 `<intent-filter><action>`（例如小米笔记的
 *    `com.miui.todo.shortcut.action.INSERT_OR_EDIT`），自动拼装为 `intent:#Intent;action=...;component=...;end`。
 *
 * 全程只读访问系统公开的 `publicSourceDir`，无需 Root、无需 Shizuku、无需 ADB。
 */
object ApkManifestInspector {

    private const val ANDROID_NS = "http://schemas.android.com/apk/res/android"
    private const val MAX_MANIFEST_BYTES = 4 * 1024 * 1024 // 4 MB 安全上限，防止异常 APK 占用内存

    data class StaticShortcutEntry(
        val id: String,
        val label: String,
        val intentUri: String,
        val targetActivity: String,
        val action: String
    )

    data class ManifestActivityAction(
        val activityName: String,
        val action: String,
        val schemes: List<String> = emptyList(),
        val hasMimeType: Boolean = false
    )

    /** 过滤系统通用交互 / 推送 / 第三方 SDK 噪音 Action，仅保留有实际直达价值的自定义功能 Action */
    private val ignoredActions = setOf(
        Intent.ACTION_MAIN,
        Intent.ACTION_VIEW,
        Intent.ACTION_SEND,
        Intent.ACTION_SEND_MULTIPLE,
        Intent.ACTION_SENDTO,
        Intent.ACTION_DIAL,
        Intent.ACTION_CALL,
        Intent.ACTION_PICK,
        Intent.ACTION_GET_CONTENT,
        Intent.ACTION_OPEN_DOCUMENT,
        Intent.ACTION_CREATE_DOCUMENT,
        Intent.ACTION_PROCESS_TEXT,
        Intent.ACTION_ASSIST,
        Intent.ACTION_SEARCH,
        Intent.ACTION_WEB_SEARCH,
        Intent.ACTION_CREATE_SHORTCUT,
        Intent.ACTION_EDIT,
        Intent.ACTION_INSERT,
        Intent.ACTION_INSERT_OR_EDIT,
        Intent.ACTION_ATTACH_DATA,
        Intent.ACTION_SET_WALLPAPER,
        Intent.ACTION_MANAGE_NETWORK_USAGE,
        Intent.ACTION_APPLICATION_PREFERENCES,
        Intent.ACTION_SHOW_APP_INFO,
        "android.intent.action.CHOOSER",
        "android.intent.action.RINGTONE_PICKER",
        "android.intent.action.MEDIA_SEARCH",
        "android.media.action.MEDIA_PLAY_FROM_SEARCH",
        "android.nfc.action.NDEF_DISCOVERED",
        "android.nfc.action.TECH_DISCOVERED",
        "android.nfc.action.TAG_DISCOVERED",
        "android.hardware.usb.action.USB_DEVICE_ATTACHED",
        "android.hardware.usb.action.USB_ACCESSORY_ATTACHED",
        "android.appwidget.action.APPWIDGET_CONFIGURE",
        "android.service.quicksettings.action.QS_TILE_PREFERENCES",
        "com.google.android.gms.actions.SEARCH_ACTION"
    )

    private val ignoredActionPrefixes = listOf(
        "android.intent.action.",
        "android.nfc.",
        "android.hardware.",
        "android.appwidget.",
        "android.service.",
        "android.speech.",
        "android.telecom.",
        "com.google.firebase.",
        "com.google.android.gms.",
        "com.google.android.c2dm.",
        "com.xiaomi.mipush.",
        "com.xiaomi.push.",
        "com.huawei.hms.",
        "com.huawei.push.",
        "com.heytap.msp.",
        "com.vivo.push.",
        "com.meizu.flyme.push.",
        "cn.jpush.",
        "com.igexin.",
        "com.taobao.accs.",
        "org.agoo.",
        "com.sina.weibo.sdk.",
        "com.tencent.tauth.",
        "com.tencent.connect.",
        "androidx."
    )

    private val noiseActionTokens = listOf(
        "push", "mipush", "jpush", "getui", "umeng", "oauth", "auth",
        "callback", "wxentry", "wxpay", "wxapi", ".ad.", "advert", "splash",
        "crash", "debug", "leakcanary", "permission", "grant", "sync",
        "account", "authenticator", "billing", "inapp", "install", "update",
        "widget", "receiver", "service", "provider", "notification_click",
        "deeplink_internal", "bridge_callback"
    )

    /**
     * 读取目标应用通过 `<meta-data android:name="android.app.shortcuts">` 声明的官方静态快捷方式（长按图标菜单）。
     * 仅保留免 Root 可直接启动（目标 Activity 已导出且无权限限制）的条目。
     */
    fun scanStaticShortcuts(
        pm: PackageManager,
        packageName: String,
        pkgInfo: PackageInfo?
    ): List<StaticShortcutEntry> {
        val activities = pkgInfo?.activities ?: return emptyList()
        val shortcutResIds = LinkedHashSet<Int>()
        for (act in activities) {
            val resId = act.metaData?.getInt("android.app.shortcuts", 0) ?: 0
            if (resId != 0) shortcutResIds += resId
        }
        val appResId = pkgInfo.applicationInfo?.metaData?.getInt("android.app.shortcuts", 0) ?: 0
        if (appResId != 0) shortcutResIds += appResId
        if (shortcutResIds.isEmpty()) return emptyList()

        val appRes = runCatching { pm.getResourcesForApplication(packageName) }.getOrNull()
            ?: return emptyList()

        val activityMap = activities.associateBy { normalizeClassName(packageName, it.name) }
        val results = mutableListOf<StaticShortcutEntry>()
        val seenUris = HashSet<String>()

        for (resId in shortcutResIds) {
            runCatching {
                appRes.getXml(resId).use { parser ->
                    parseShortcutsXml(pm, appRes, packageName, activityMap, parser, results, seenUris)
                }
            }
        }
        return results
    }

    private fun parseShortcutsXml(
        pm: PackageManager,
        appRes: Resources,
        packageName: String,
        activityMap: Map<String, ActivityInfo>,
        parser: XmlResourceParser,
        out: MutableList<StaticShortcutEntry>,
        seenUris: MutableSet<String>
    ) {
        var inShortcut = false
        var enabled = true
        var shortcutId = ""
        var shortLabel = ""
        var longLabel = ""
        var lastIntent: Intent? = null
        var currentIntent: Intent? = null

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "shortcut" -> {
                            inShortcut = true
                            enabled = parser.getAttributeBooleanValue(ANDROID_NS, "enabled", true)
                            shortcutId = parser.getAttributeValue(ANDROID_NS, "shortcutId").orEmpty().trim()
                            shortLabel = resolveXmlStringAttr(appRes, parser, "shortcutShortLabel")
                            longLabel = resolveXmlStringAttr(appRes, parser, "shortcutLongLabel")
                            lastIntent = null
                            currentIntent = null
                        }
                        "intent" -> if (inShortcut && enabled) {
                            val action = parser.getAttributeValue(ANDROID_NS, "action").orEmpty().trim()
                            val targetPkg = parser.getAttributeValue(ANDROID_NS, "targetPackage")
                                .orEmpty().trim().ifBlank { packageName }
                            val targetClass = parser.getAttributeValue(ANDROID_NS, "targetClass").orEmpty().trim()
                            val data = parser.getAttributeValue(ANDROID_NS, "data").orEmpty().trim()
                            val mimeType = parser.getAttributeValue(ANDROID_NS, "mimeType").orEmpty().trim()

                            val intent = Intent().apply {
                                if (action.isNotBlank()) this.action = action
                                if (data.isNotBlank() && mimeType.isNotBlank()) {
                                    setDataAndType(Uri.parse(data), mimeType)
                                } else if (data.isNotBlank()) {
                                    this.data = Uri.parse(data)
                                } else if (mimeType.isNotBlank()) {
                                    type = mimeType
                                }
                                if (targetClass.isNotBlank()) {
                                    component = ComponentName(targetPkg, normalizeClassName(targetPkg, targetClass))
                                } else if (targetPkg.isNotBlank()) {
                                    setPackage(targetPkg)
                                }
                            }
                            currentIntent = intent
                            lastIntent = intent
                        }
                        "extra" -> if (inShortcut && currentIntent != null) {
                            val extraName = parser.getAttributeValue(ANDROID_NS, "name").orEmpty().trim()
                            val extraVal = resolveXmlStringAttr(appRes, parser, "value")
                            if (extraName.isNotBlank()) {
                                currentIntent.putExtra(extraName, extraVal)
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "intent" -> currentIntent = null
                        "shortcut" -> {
                            val intent = lastIntent
                            if (inShortcut && enabled && intent != null) {
                                val label = shortLabel.ifBlank { longLabel }.trim()
                                if (label.isNotBlank() && isLaunchableWithoutRoot(pm, packageName, activityMap, intent)) {
                                    val uri = runCatching { intent.toUri(Intent.URI_INTENT_SCHEME) }.getOrNull().orEmpty()
                                    if (uri.isNotBlank() && seenUris.add(uri)) {
                                        out += StaticShortcutEntry(
                                            id = shortcutId.ifBlank { "sc_${out.size}" },
                                            label = label,
                                            intentUri = uri,
                                            targetActivity = intent.component?.className.orEmpty(),
                                            action = intent.action.orEmpty()
                                        )
                                    }
                                }
                            }
                            inShortcut = false
                        }
                    }
                }
            }
            event = parser.next()
        }
    }

    private fun resolveXmlStringAttr(appRes: Resources, parser: XmlResourceParser, attrName: String): String {
        val resId = parser.getAttributeResourceValue(ANDROID_NS, attrName, 0)
        if (resId != 0) {
            return runCatching { appRes.getString(resId).trim() }.getOrDefault("")
        }
        val raw = parser.getAttributeValue(ANDROID_NS, attrName).orEmpty().trim()
        if (raw.startsWith("@")) {
            val parsedId = raw.removePrefix("@").toIntOrNull()
            if (parsedId != null && parsedId != 0) {
                return runCatching { appRes.getString(parsedId).trim() }.getOrDefault("")
            }
        }
        return raw
    }

    private fun isLaunchableWithoutRoot(
        pm: PackageManager,
        packageName: String,
        activityMap: Map<String, ActivityInfo>,
        intent: Intent
    ): Boolean {
        val comp = intent.component
        if (comp != null) {
            val info = if (comp.packageName == packageName) {
                activityMap[normalizeClassName(packageName, comp.className)]
            } else {
                runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pm.getActivityInfo(comp, PackageManager.ComponentInfoFlags.of(0))
                    } else {
                        @Suppress("DEPRECATION")
                        pm.getActivityInfo(comp, 0)
                    }
                }.getOrNull()
            } ?: return false
            return info.exported && info.enabled && info.permission.isNullOrBlank()
        }
        val resolved = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.resolveActivity(intent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.resolveActivity(intent, 0)
            }
        }.getOrNull()?.activityInfo ?: return false
        return resolved.exported && resolved.enabled && resolved.permission.isNullOrBlank()
    }

    /**
     * 读取目标应用 APK 内的 `AndroidManifest.xml`，解析所有导出 Activity 声明的自定义 Action。
     * 仅保留可免 Root 直接拉起、无 MIME 数据强制依赖且非 SDK/推送噪音的高价值 Action。
     */
    fun scanManifestCustomActions(
        packageName: String,
        pkgInfo: PackageInfo?
    ): List<ManifestActivityAction> {
        val appInfo = pkgInfo?.applicationInfo ?: return emptyList()
        val apkPath = appInfo.publicSourceDir?.takeIf { it.isNotBlank() }
            ?: appInfo.sourceDir?.takeIf { it.isNotBlank() }
            ?: return emptyList()
        val file = File(apkPath)
        if (!file.exists() || !file.canRead()) return emptyList()

        val exportedActivities = pkgInfo.activities
            ?.filter { it.exported && it.enabled && it.permission.isNullOrBlank() }
            ?.map { normalizeClassName(packageName, it.name) }
            ?.toSet()
            ?: return emptyList()
        if (exportedActivities.isEmpty()) return emptyList()

        val bytes = readManifestBytes(file) ?: return emptyList()
        val rawActions = parseManifestActivityActions(bytes, packageName)
        return rawActions
            .filter { entry ->
                entry.activityName in exportedActivities &&
                    !entry.hasMimeType &&
                    entry.schemes.isEmpty() &&
                    isUsefulCustomAction(entry.action)
            }
            .distinctBy { "${it.activityName}|${it.action}" }
    }

    fun buildExplicitActionIntentUri(packageName: String, activityName: String, action: String): String {
        val normalizedAct = normalizeClassName(packageName, activityName)
        val shortOrFull = if (normalizedAct.startsWith("$packageName.")) {
            normalizedAct.removePrefix(packageName)
        } else {
            normalizedAct
        }
        return "intent:#Intent;action=$action;component=$packageName/$shortOrFull;end"
    }

    internal fun isUsefulCustomAction(action: String): Boolean {
        val trimmed = action.trim()
        if (trimmed.isBlank() || trimmed.length < 6) return false
        if (trimmed in ignoredActions) return false
        val lower = trimmed.lowercase()
        if (ignoredActionPrefixes.any { lower.startsWith(it) }) return false
        if (noiseActionTokens.any { lower.contains(it) }) return false
        return true
    }

    private fun readManifestBytes(apkFile: File): ByteArray? = runCatching {
        ZipFile(apkFile).use { zip ->
            val entry = zip.getEntry("AndroidManifest.xml") ?: return null
            if (entry.size > MAX_MANIFEST_BYTES) return null
            zip.getInputStream(entry).use { input ->
                val buffer = input.readBytes()
                if (buffer.size > MAX_MANIFEST_BYTES) null else buffer
            }
        }
    }.getOrNull()

    /**
     * 纯 Kotlin Android 二进制 XML（AXML）解析器：
     * 仅提取 `<activity>` 下的 `<intent-filter>` 中 `<action android:name>`、`<data android:scheme/mimeType>`，
     * 零反射、不依赖 Android 运行时（可直接跑纯 JVM 单元测试）。
     */
    internal fun parseManifestActivityActions(
        axml: ByteArray,
        defaultPackage: String
    ): List<ManifestActivityAction> {
        if (axml.size < 8) return emptyList()
        val buf = ByteBuffer.wrap(axml).order(ByteOrder.LITTLE_ENDIAN)
        val rootType = buf.getShort(0).toInt() and 0xFFFF
        if (rootType != 0x0003) return emptyList() // RES_XML_TYPE

        var offset = buf.getShort(2).toInt() and 0xFFFF
        var strings: List<String> = emptyList()
        var manifestPkg = defaultPackage

        val results = mutableListOf<ManifestActivityAction>()

        var currentActivity: String? = null
        var inIntentFilter = false
        val filterActions = mutableListOf<String>()
        val filterSchemes = mutableListOf<String>()
        var filterHasMime = false

        while (offset + 8 <= axml.size) {
            val chunkType = buf.getShort(offset).toInt() and 0xFFFF
            val headerSize = buf.getShort(offset + 2).toInt() and 0xFFFF
            val chunkSize = buf.getInt(offset + 4)
            if (chunkSize < 8 || offset + chunkSize > axml.size) break

            when (chunkType) {
                0x0001 -> { // RES_STRING_POOL_TYPE
                    strings = parseStringPool(axml, offset, chunkSize)
                }
                0x0102 -> { // RES_XML_START_ELEMENT_TYPE
                    val nameIdx = buf.getInt(offset + 20)
                    val tagName = strings.getOrNull(nameIdx).orEmpty()
                    val attrStart = buf.getShort(offset + 24).toInt() and 0xFFFF
                    val attrSize = buf.getShort(offset + 26).toInt() and 0xFFFF
                    val attrCount = buf.getShort(offset + 28).toInt() and 0xFFFF
                    val attrsBase = offset + headerSize + attrStart - 0x14.coerceAtMost(headerSize)
                    // 标准 AXML：attributeStart 是相对 headerSize 起始后（即 offset + 16 + attrStart）的偏移
                    val firstAttrPos = offset + 16 + attrStart

                    fun getAttrString(targetName: String): String? {
                        if (attrSize <= 0) return null
                        for (i in 0 until attrCount) {
                            val aOff = firstAttrPos + i * attrSize
                            if (aOff + 20 > offset + chunkSize) break
                            val aNameIdx = buf.getInt(aOff + 4)
                            if (strings.getOrNull(aNameIdx) == targetName) {
                                val rawValueIdx = buf.getInt(aOff + 8)
                                if (rawValueIdx >= 0 && rawValueIdx < strings.size) {
                                    return strings[rawValueIdx]
                                }
                                val dataType = axml[aOff + 15].toInt() and 0xFF
                                val dataVal = buf.getInt(aOff + 16)
                                if (dataType == 0x03 && dataVal in strings.indices) {
                                    return strings[dataVal]
                                }
                            }
                        }
                        return null
                    }

                    @Suppress("UNUSED_VARIABLE")
                    val unusedCheck = attrsBase

                    when (tagName) {
                        "manifest" -> {
                            getAttrString("package")?.takeIf { it.isNotBlank() }?.let { manifestPkg = it }
                        }
                        "activity", "activity-alias" -> {
                            val rawName = getAttrString("name").orEmpty().trim()
                            currentActivity = if (rawName.isNotBlank()) {
                                normalizeClassName(manifestPkg, rawName)
                            } else {
                                null
                            }
                        }
                        "intent-filter" -> if (currentActivity != null) {
                            inIntentFilter = true
                            filterActions.clear()
                            filterSchemes.clear()
                            filterHasMime = false
                        }
                        "action" -> if (inIntentFilter) {
                            getAttrString("name")?.trim()?.takeIf { it.isNotBlank() }?.let {
                                filterActions += it
                            }
                        }
                        "data" -> if (inIntentFilter) {
                            getAttrString("scheme")?.trim()?.takeIf { it.isNotBlank() }?.let {
                                filterSchemes += it
                            }
                            if (!getAttrString("mimeType").isNullOrBlank()) {
                                filterHasMime = true
                            }
                        }
                    }
                }
                0x0103 -> { // RES_XML_END_ELEMENT_TYPE
                    val nameIdx = buf.getInt(offset + 20)
                    val tagName = strings.getOrNull(nameIdx).orEmpty()
                    when (tagName) {
                        "intent-filter" -> {
                            val act = currentActivity
                            if (inIntentFilter && act != null && filterActions.isNotEmpty()) {
                                for (action in filterActions) {
                                    results += ManifestActivityAction(
                                        activityName = act,
                                        action = action,
                                        schemes = filterSchemes.toList(),
                                        hasMimeType = filterHasMime
                                    )
                                }
                            }
                            inIntentFilter = false
                        }
                        "activity", "activity-alias" -> {
                            currentActivity = null
                            inIntentFilter = false
                        }
                    }
                }
            }
            offset += chunkSize
        }
        return results
    }

    private fun parseStringPool(data: ByteArray, chunkOffset: Int, chunkSize: Int): List<String> {
        if (chunkOffset + 28 > data.size) return emptyList()
        val buf = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
        val stringCount = buf.getInt(chunkOffset + 8)
        val flags = buf.getInt(chunkOffset + 16)
        val stringsStart = buf.getInt(chunkOffset + 20)
        val isUtf8 = (flags and (1 shl 8)) != 0
        if (stringCount <= 0 || stringCount > 200_000) return emptyList()

        val offsetsBase = chunkOffset + 28
        val dataBase = chunkOffset + stringsStart
        val chunkEnd = (chunkOffset + chunkSize).coerceAtMost(data.size)
        val out = ArrayList<String>(stringCount)

        for (i in 0 until stringCount) {
            val offPos = offsetsBase + i * 4
            if (offPos + 4 > chunkEnd) break
            val relOff = buf.getInt(offPos)
            val strPos = dataBase + relOff
            if (strPos < dataBase || strPos >= chunkEnd) {
                out += ""
                continue
            }
            out += if (isUtf8) {
                readUtf8String(data, strPos, chunkEnd)
            } else {
                readUtf16String(data, strPos, chunkEnd)
            }
        }
        return out
    }

    private fun readUtf8String(data: ByteArray, start: Int, limit: Int): String {
        var pos = start
        if (pos >= limit) return ""
        // 跳过 UTF-16 字符数（1 或 2 字节）
        val u16Len = data[pos++].toInt() and 0xFF
        if ((u16Len and 0x80) != 0) pos++
        if (pos >= limit) return ""
        // 读取 UTF-8 字节数（1 或 2 字节）
        var byteLen = data[pos++].toInt() and 0xFF
        if ((byteLen and 0x80) != 0) {
            if (pos >= limit) return ""
            byteLen = ((byteLen and 0x7F) shl 8) or (data[pos++].toInt() and 0xFF)
        }
        if (byteLen <= 0 || pos + byteLen > limit) return ""
        return String(data, pos, byteLen, Charsets.UTF_8)
    }

    private fun readUtf16String(data: ByteArray, start: Int, limit: Int): String {
        if (start + 2 > limit) return ""
        val buf = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
        var pos = start
        var charLen = buf.getShort(pos).toInt() and 0xFFFF
        pos += 2
        if ((charLen and 0x8000) != 0) {
            if (pos + 2 > limit) return ""
            charLen = ((charLen and 0x7FFF) shl 16) or (buf.getShort(pos).toInt() and 0xFFFF)
            pos += 2
        }
        val byteLen = charLen * 2
        if (byteLen <= 0 || pos + byteLen > limit) return ""
        return String(data, pos, byteLen, Charsets.UTF_16LE)
    }

    internal fun normalizeClassName(packageName: String, rawClass: String): String = when {
        rawClass.startsWith(".") -> "$packageName$rawClass"
        !rawClass.contains(".") -> "$packageName.$rawClass"
        else -> rawClass
    }
}
