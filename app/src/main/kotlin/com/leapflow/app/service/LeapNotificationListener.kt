package com.leapflow.app.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.leapflow.app.core.data.LeapFlowStore
import com.leapflow.app.core.engine.ConstraintEvaluator
import com.leapflow.app.core.model.AppMode
import com.leapflow.app.core.model.TriggerConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

/**
 * 通知关键词触发监听器（M4）：
 * 仅在「全自动守护形态」下响应用户启用的 Notification 触发规则，
 * 在「轻量手动形态」下直接忽略所有通知，零额外开销。
 */
class LeapNotificationListener : NotificationListenerService() {

    private val cooldownMap = ConcurrentHashMap<String, Long>()

    override fun onListenerConnected() {
        super.onListenerConnected()
        _isConnected.value = true
    }

    override fun onListenerDisconnected() {
        _isConnected.value = false
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        if (sbn.packageName == packageName) return
        if (LeapFlowStore.appMode.value != AppMode.AUTO_GUARD) return

        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val combined = "$title $text".trim()
        if (combined.isBlank()) return

        val appLabel = runCatching {
            val ai = packageManager.getApplicationInfo(sbn.packageName, 0)
            packageManager.getApplicationLabel(ai).toString()
        }.getOrDefault(sbn.packageName)

        val candidates = LeapFlowStore.workflows.value.filter { it.isAutomation && it.enabled }
        val now = System.currentTimeMillis()

        for (wf in candidates) {
            val hit = wf.triggers.filterIsInstance<TriggerConfig.Notification>().any { trig ->
                val appMatch = trig.appName.isBlank() ||
                    trig.appName == "任意" ||
                    appLabel.contains(trig.appName, ignoreCase = true) ||
                    sbn.packageName.contains(trig.appName, ignoreCase = true)
                val keywordMatch = trig.keyword.isBlank() || combined.contains(trig.keyword, ignoreCase = true)
                appMatch && keywordMatch
            }
            if (!hit) continue
            val prev = cooldownMap[wf.id] ?: 0L
            if (now - prev < 5_000L) continue
            if (!ConstraintEvaluator.matchesAll(this, wf.constraints)) continue

            cooldownMap[wf.id] = now
            LeapFlowStore.launchWorkflow(
                context = applicationContext,
                workflow = wf,
                source = "自动触发 · $appLabel 通知",
                initialVariables = mapOf(
                    "notification_title" to title,
                    "notification_text" to text,
                    "notification_app" to appLabel
                ),
                showToastOnResult = true
            )
        }
    }

    companion object {
        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()
    }
}
