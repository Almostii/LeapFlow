package com.leapflow.app.core.engine

import android.app.AppOpsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings

/**
 * 小米澎湃 OS / MIUI 专属权限体检与跳转辅助：
 * - 检测隐藏的后台弹出界面（AppOps 10021）与锁屏显示（AppOps 10020）状态
 * - 提供直达小米应用权限编辑页与自启动管理页的安全 Intent（失败自动兜底到标准应用详情页）
 */
object HyperOsPermissionHelper {

    private const val OP_BACKGROUND_START_ACTIVITY = 10021
    private const val OP_SHOW_WHEN_LOCKED = 10020

    fun isXiaomiOrHyperOs(): Boolean {
        val m = Build.MANUFACTURER.orEmpty()
        val b = Build.BRAND.orEmpty()
        if (m.contains("xiaomi", ignoreCase = true) ||
            m.contains("redmi", ignoreCase = true) ||
            m.contains("poco", ignoreCase = true) ||
            b.contains("xiaomi", ignoreCase = true) ||
            b.contains("redmi", ignoreCase = true) ||
            b.contains("poco", ignoreCase = true)
        ) {
            return true
        }
        return runCatching {
            val clazz = Class.forName("android.os.SystemProperties")
            val get = clazz.getMethod("get", String::class.java, String::class.java)
            val miuiVer = get.invoke(null, "ro.miui.ui.version.name", "") as? String
            miuiVer?.isNotBlank() == true
        }.getOrDefault(false)
    }

    fun isBackgroundStartAllowed(context: Context): Boolean =
        checkMiuiOpAllowed(context, OP_BACKGROUND_START_ACTIVITY)

    fun isShowWhenLockedAllowed(context: Context): Boolean =
        checkMiuiOpAllowed(context, OP_SHOW_WHEN_LOCKED)

    private fun checkMiuiOpAllowed(context: Context, opCode: Int): Boolean {
        return runCatching {
            val ops = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
            val method = AppOpsManager::class.java.getMethod(
                "checkOpNoThrow",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                String::class.java
            )
            val mode = method.invoke(ops, opCode, Process.myUid(), context.packageName) as Int
            mode == AppOpsManager.MODE_ALLOWED
        }.getOrDefault(false)
    }

    fun buildMiuiPermEditorIntent(context: Context): Intent {
        val candidates = listOf(
            Intent("miui.intent.action.APP_PERM_EDITOR").apply {
                setClassName(
                    "com.miui.securitycenter",
                    "com.miui.permcenter.permissions.PermissionsEditorActivity"
                )
                putExtra("extra_pkgname", context.packageName)
            },
            Intent("miui.intent.action.APP_PERM_EDITOR").apply {
                putExtra("extra_pkgname", context.packageName)
            }
        )
        return resolveFirstOrFallback(context, candidates)
    }

    fun buildMiuiAutoStartIntent(context: Context): Intent {
        val candidates = listOf(
            Intent().apply {
                component = ComponentName(
                    "com.miui.securitycenter",
                    "com.miui.permcenter.autostart.AutoStartManagementActivity"
                )
            }
        )
        return resolveFirstOrFallback(context, candidates)
    }

    /** 直达澎湃 OS / MIUI「AI 键 / 快捷按键」设置页，非小米机型自动回退至系统设置首页。 */
    fun buildAiKeySettingsIntent(context: Context): Intent {
        val candidates = listOf(
            Intent("com.miui.voiceassist.ACTION_AI_BUTTON_SETTINGS_GLOBAL"),
            Intent().apply {
                component = ComponentName("com.android.settings", "com.android.settings.ai.AiSettingsActivity")
            }
        )
        val pm = context.packageManager
        for (candidate in candidates) {
            val resolved = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.queryIntentActivities(candidate, PackageManager.ResolveInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.queryIntentActivities(candidate, 0)
                }
            }.getOrDefault(emptyList())
            if (resolved.isNotEmpty()) {
                return candidate.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        return Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    private fun resolveFirstOrFallback(context: Context, candidates: List<Intent>): Intent {
        val pm = context.packageManager
        for (candidate in candidates) {
            val resolved = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.queryIntentActivities(candidate, PackageManager.ResolveInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.queryIntentActivities(candidate, 0)
                }
            }.getOrDefault(emptyList())
            if (resolved.isNotEmpty()) {
                return candidate.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        return Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
