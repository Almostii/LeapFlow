package com.leapflow.app.core.engine

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build

data class ScannedAppItem(
    val appLabel: String,
    val packageName: String,
    val exportedCount: Int
)

data class ScannedActivityEntry(
    val displayLabel: String,
    val packageName: String,
    val activityName: String,
    val shortClassName: String
)

/**
 * 免 Root、免开发者模式的已装应用深层入口扫描器：
 * 利用 Android PackageManager 检索目标 App 对外公开（exported=true）且无额外权限限制的直达 Activity。
 */
object AppDeepScanner {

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
                val exportedCount = countLaunchableActivities(pm, pkg)
                ScannedAppItem(
                    appLabel = appLabel,
                    packageName = pkg,
                    exportedCount = exportedCount
                )
            }
            .sortedWith(compareByDescending<ScannedAppItem> { it.exportedCount > 1 }.thenBy { it.appLabel.lowercase() })
    }

    fun scanExportedActivities(context: Context, packageName: String): List<ScannedActivityEntry> {
        val pm = context.packageManager
        val pkgInfo = getPackageActivities(pm, packageName) ?: return emptyList()
        val appLabel = pkgInfo.applicationInfo?.loadLabel(pm)?.toString().orEmpty()
        val activities = pkgInfo.activities ?: return emptyList()

        return activities
            .filter { info ->
                info.exported && info.enabled && info.permission.isNullOrBlank()
            }
            .map { info ->
                val rawLabel = runCatching { info.loadLabel(pm).toString() }.getOrDefault("")
                val shortName = info.name.substringAfterLast('.')
                val display = when {
                    rawLabel.isBlank() || rawLabel == appLabel || rawLabel == packageName -> shortName
                    else -> "$rawLabel ($shortName)"
                }
                ScannedActivityEntry(
                    displayLabel = display,
                    packageName = packageName,
                    activityName = info.name,
                    shortClassName = shortName
                )
            }
            .distinctBy { it.activityName }
            .sortedBy { it.displayLabel.lowercase() }
    }

    fun testLaunchActivity(context: Context, entry: ScannedActivityEntry): Result<Unit> = runCatching {
        val intent = Intent().apply {
            component = ComponentName(entry.packageName, entry.activityName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private fun countLaunchableActivities(pm: PackageManager, packageName: String): Int {
        val activities = getPackageActivities(pm, packageName)?.activities ?: return 0
        return activities.count { it.exported && it.enabled && it.permission.isNullOrBlank() }
    }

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
