package com.leapflow.app.core.engine

import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build

data class OfficialShortcutProvider(
    val label: String,
    val appLabel: String,
    val packageName: String,
    val activityName: String
)

/**
 * 复用自 KeyMapper (GPL-3.0) AndroidAppShortcutAdapter 的官方应用快捷方式机制：
 * - 通过 Intent.ACTION_CREATE_SHORTCUT 列出所有支持官方快捷方式选择器的应用
 * - 通过 Android 14+ PendingIntent BAL 豁免方式零延迟安全拉起已保存的 Intent URI
 */
object OfficialShortcutHelper {

    fun listShortcutProviders(context: Context): List<OfficialShortcutProvider> {
        val pm = context.packageManager
        val queryIntent = Intent(Intent.ACTION_CREATE_SHORTCUT)
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(queryIntent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(queryIntent, 0)
        }
        return resolved
            .map { info ->
                val act = info.activityInfo
                val label = info.loadLabel(pm).toString().ifBlank { act.name.substringAfterLast('.') }
                val appLabel = runCatching {
                    pm.getApplicationLabel(act.applicationInfo).toString()
                }.getOrDefault(act.packageName)
                OfficialShortcutProvider(
                    label = label,
                    appLabel = appLabel,
                    packageName = act.packageName,
                    activityName = act.name
                )
            }
            .distinctBy { "${it.packageName}/${it.activityName}" }
            .sortedBy { it.appLabel.lowercase() }
    }

    fun buildPickerIntent(provider: OfficialShortcutProvider): Intent =
        Intent(Intent.ACTION_CREATE_SHORTCUT).apply {
            component = ComponentName(provider.packageName, provider.activityName)
        }

    fun launchShortcutUri(context: Context, uri: String): Result<Unit> = runCatching {
        val parseFlags = if (uri.startsWith("intent:", ignoreCase = true)) {
            Intent.URI_INTENT_SCHEME
        } else {
            0
        }
        val intent = Intent.parseUri(uri, parseFlags).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val pendingIntent = PendingIntent.getActivity(context, uri.hashCode(), intent, flags)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val bgMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
                    ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_ALWAYS
                } else {
                    @Suppress("DEPRECATION")
                    ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                }
                val bundle = ActivityOptions.makeBasic()
                    .setPendingIntentBackgroundActivityStartMode(bgMode)
                    .toBundle()
                pendingIntent.send(bundle)
            } else {
                pendingIntent.send()
            }
        } finally {
            pendingIntent.cancel()
        }
    }
}
