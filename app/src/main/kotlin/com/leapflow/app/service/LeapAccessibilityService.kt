package com.leapflow.app.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * LeapFlow 无障碍自动化服务：
 * - 实时维护连接状态与当前前台包名
 * - 支持跨窗口文本/描述轮询查找并点击（若 ACTION_CLICK 不生效，自动降级为控件中心手势点击）
 * - 支持百分比坐标手势滑动（如在微信首页下拉打开最近小程序栏）
 */
class LeapAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        _instance.value = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val pkg = event.packageName?.toString()
            if (!pkg.isNullOrBlank()) {
                _foregroundPackage.value = pkg
            }
        }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (_instance.value === this) {
            _instance.value = null
        }
        super.onDestroy()
    }

    suspend fun waitAndClick(targetText: String, timeoutMs: Long): Result<String> {
        val needle = targetText.trim()
        if (needle.isEmpty()) return Result.failure(IllegalArgumentException("目标控件文本为空"))

        val deadline = System.currentTimeMillis() + timeoutMs.coerceAtLeast(500L)
        while (System.currentTimeMillis() <= deadline) {
            val match = findMatchingNode(needle)
            if (match != null) {
                val clicked = performClickOrTap(match)
                if (clicked) {
                    return Result.success("已点击「$needle」")
                }
            }
            delay(160L)
        }
        val sample = collectVisibleLabels(limit = 8).joinToString("、")
        val hint = if (sample.isNotBlank()) "（当前可见：$sample）" else ""
        return Result.failure(IllegalStateException("超时 ${timeoutMs}ms 未找到控件「$needle」$hint"))
    }

    suspend fun performSwipe(
        startXPercent: Float,
        startYPercent: Float,
        endXPercent: Float,
        endYPercent: Float,
        durationMs: Long = 620L
    ): Result<String> {
        val (width, height) = screenSizePx()
        val sx = (width * startXPercent.coerceIn(0.02f, 0.98f))
        val sy = (height * startYPercent.coerceIn(0.02f, 0.98f))
        val ex = (width * endXPercent.coerceIn(0.02f, 0.98f))
        val ey = (height * endYPercent.coerceIn(0.02f, 0.98f))

        val path = Path().apply {
            moveTo(sx, sy)
            lineTo(ex, ey)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs.coerceIn(120L, 1800L))
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        val ok = dispatchGestureAwait(gesture)
        return if (ok) {
            Result.success("已完成手势滑动")
        } else {
            Result.failure(IllegalStateException("手势滑动被系统取消"))
        }
    }

    fun executeGlobalAction(actionType: String): Result<String> {
        val code = when (actionType) {
            "BACK" -> GLOBAL_ACTION_BACK
            "HOME" -> GLOBAL_ACTION_HOME
            "RECENTS" -> GLOBAL_ACTION_RECENTS
            "NOTIFICATIONS" -> GLOBAL_ACTION_NOTIFICATIONS
            "QUICK_SETTINGS" -> GLOBAL_ACTION_QUICK_SETTINGS
            "SPLIT_SCREEN" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN
            } else {
                return Result.failure(IllegalStateException("分屏切换需要 Android 12 及以上系统"))
            }
            "LOCK_SCREEN" -> GLOBAL_ACTION_LOCK_SCREEN
            "TAKE_SCREENSHOT" -> GLOBAL_ACTION_TAKE_SCREENSHOT
            else -> return Result.failure(IllegalArgumentException("未知系统动作：$actionType"))
        }
        val ok = performGlobalAction(code)
        return if (ok) Result.success("已执行系统动作") else Result.failure(IllegalStateException("系统拒绝了该动作"))
    }

    fun inputTextIntoFocused(text: String): Result<String> {
        val focused = rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            ?: return Result.failure(IllegalStateException("当前屏幕没有已聚焦的输入框"))
        val args = android.os.Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        val ok = focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        return if (ok) Result.success("已输入文本") else Result.failure(IllegalStateException("输入框不支持自动填充"))
    }

    private fun findMatchingNode(needle: String): AccessibilityNodeInfo? {
        val ownPkg = packageName
        val (screenW, screenH) = screenSizePx()
        val roots = buildList {
            rootInActiveWindow?.let { root ->
                if (root.packageName?.toString() != ownPkg) add(root)
            }
            runCatching {
                windows?.forEach { win ->
                    val root = win.root ?: return@forEach
                    val pkg = root.packageName?.toString()
                    if (pkg != ownPkg && none { it == root }) add(root)
                }
            }
        }
        // 第一轮优先匹配严格可见节点，第二轮兜底匹配微信抽屉等屏幕内坐标节点
        for (strictVisible in listOf(true, false)) {
            for (root in roots) {
                val found = dfsFind(root, needle, strictVisible, screenW, screenH)
                if (found != null) return found
            }
        }
        return null
    }

    private fun dfsFind(
        node: AccessibilityNodeInfo,
        needle: String,
        strictVisible: Boolean,
        screenW: Int,
        screenH: Int
    ): AccessibilityNodeInfo? {
        // 后序优先遍历子节点：当外层容器携带汇总文本/描述时，优先返回最精确的子控件而非整块容器
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val result = dfsFind(child, needle, strictVisible, screenW, screenH)
            if (result != null) return result
        }
        val text = node.text?.toString().orEmpty()
        val desc = node.contentDescription?.toString().orEmpty()
        if (text.contains(needle, ignoreCase = true) || desc.contains(needle, ignoreCase = true)) {
            val rect = Rect()
            node.getBoundsInScreen(rect)
            val onScreen = rect.width() > 0 && rect.height() > 0 &&
                rect.centerX() in 0..screenW && rect.centerY() in 0..screenH
            if (onScreen && (!strictVisible || node.isVisibleToUser)) {
                return node
            }
        }
        return null
    }

    private fun collectVisibleLabels(limit: Int): List<String> {
        val ownPkg = packageName
        val (screenW, screenH) = screenSizePx()
        val labels = LinkedHashSet<String>()
        fun walk(node: AccessibilityNodeInfo) {
            if (labels.size >= limit) return
            val label = node.text?.toString()?.trim().orEmpty()
                .ifBlank { node.contentDescription?.toString()?.trim().orEmpty() }
            if (label.isNotBlank() && label.length <= 16) {
                val rect = Rect()
                node.getBoundsInScreen(rect)
                if (rect.width() > 0 && rect.height() > 0 && rect.centerY() in 0..screenH && rect.centerX() in 0..screenW) {
                    labels.add(label)
                }
            }
            for (i in 0 until node.childCount) {
                if (labels.size >= limit) return
                node.getChild(i)?.let { walk(it) }
            }
        }
        rootInActiveWindow?.takeIf { it.packageName?.toString() != ownPkg }?.let { walk(it) }
        return labels.toList()
    }

    private suspend fun performClickOrTap(node: AccessibilityNodeInfo): Boolean {
        var clickable: AccessibilityNodeInfo? = node
        var depth = 0
        while (clickable != null && !clickable.isClickable && depth < 6) {
            clickable = clickable.parent
            depth++
        }
        if (clickable != null && clickable.isClickable) {
            if (clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                return true
            }
        }
        // 降级：微信等自定义渲染控件可能不支持 ACTION_CLICK，改为精确点击屏幕中心坐标
        val bounds = Rect()
        node.getBoundsInScreen(bounds)
        if (bounds.width() <= 0 || bounds.height() <= 0) return false
        return performTapAt(bounds.exactCenterX(), bounds.exactCenterY())
    }

    private suspend fun performTapAt(x: Float, y: Float): Boolean {
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 60L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGestureAwait(gesture)
    }

    private suspend fun dispatchGestureAwait(gesture: GestureDescription): Boolean =
        suspendCancellableCoroutine { cont ->
            val dispatched = dispatchGesture(
                gesture,
                object : GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription?) {
                        if (cont.isActive) cont.resume(true)
                    }

                    override fun onCancelled(gestureDescription: GestureDescription?) {
                        if (cont.isActive) cont.resume(false)
                    }
                },
                null
            )
            if (!dispatched && cont.isActive) {
                cont.resume(false)
            }
        }

    private fun screenSizePx(): Pair<Int, Int> {
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = wm.currentWindowMetrics.bounds
            bounds.width() to bounds.height()
        } else {
            val metrics = resources.displayMetrics
            metrics.widthPixels to metrics.heightPixels
        }
    }

    companion object {
        private val _instance = MutableStateFlow<LeapAccessibilityService?>(null)
        val instance: StateFlow<LeapAccessibilityService?> = _instance.asStateFlow()

        private val _foregroundPackage = MutableStateFlow<String?>(null)
        val foregroundPackage: StateFlow<String?> = _foregroundPackage.asStateFlow()

        fun isConnectedNow(): Boolean = _instance.value != null

        fun requireConnected(): LeapAccessibilityService =
            _instance.value ?: throw IllegalStateException("请先在「中枢」页开启 LeapFlow 无障碍自动化服务")
    }
}
