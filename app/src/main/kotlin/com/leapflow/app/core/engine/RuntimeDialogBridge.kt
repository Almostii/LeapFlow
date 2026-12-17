package com.leapflow.app.core.engine

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicInteger

/**
 * 借鉴 HTTP-Shortcuts (MIT) 的挂起式运行时交互对话框桥接器：
 * 让 WorkflowExecutor 在执行到 PromptInput / ChooseOption 时挂起等待用户输入，
 * UI 层（MainActivity / QuickSheetActivity）自动弹出 Apple 液态玻璃弹窗并回传结果。
 *
 * 生命周期约束：
 * - 只有存在已挂载的 RuntimeDialogHost 时才允许请求弹窗，否则立即失败而不是永久挂起；
 * - 宿主销毁（Activity finish / 旋转重建）时自动取消未完成请求，避免“幽灵弹窗”；
 * - 同一时刻只允许一个交互请求，避免并发流程互相覆盖；
 * - 超过超时时间未操作自动按取消处理。
 */
sealed interface RuntimeDialogRequest {
    val deferred: CompletableDeferred<String?>

    data class TextInput(
        val title: String,
        val hint: String,
        override val deferred: CompletableDeferred<String?> = CompletableDeferred()
    ) : RuntimeDialogRequest

    data class OptionMenu(
        val title: String,
        val options: List<String>,
        override val deferred: CompletableDeferred<String?> = CompletableDeferred()
    ) : RuntimeDialogRequest
}

object RuntimeDialogBridge {
    private const val DIALOG_TIMEOUT_MS = 120_000L
    private const val HOST_DETACH_GRACE_MS = 600L

    private val _activeRequest = MutableStateFlow<RuntimeDialogRequest?>(null)
    val activeRequest: StateFlow<RuntimeDialogRequest?> = _activeRequest.asStateFlow()

    private val hostCount = AtomicInteger(0)

    private val bridgeScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    fun onHostAttached() {
        hostCount.incrementAndGet()
    }

    fun onHostDetached() {
        val remaining = hostCount.updateAndGet { (it - 1).coerceAtLeast(0) }
        if (remaining == 0) {
            // 给配置变更（旋转）重建宿主留出短暂窗口；彻底离开界面后再取消悬空请求
            bridgeScope.launch {
                delay(HOST_DETACH_GRACE_MS)
                if (hostCount.get() == 0) cancelActive()
            }
        }
    }

    suspend fun askText(title: String, hint: String): String? =
        awaitRequest(RuntimeDialogRequest.TextInput(title = title, hint = hint))

    suspend fun askChoice(title: String, options: List<String>): String? =
        awaitRequest(RuntimeDialogRequest.OptionMenu(title = title, options = options))

    private suspend fun awaitRequest(req: RuntimeDialogRequest): String? {
        if (hostCount.get() <= 0) {
            throw IllegalStateException("该指令包含界面交互，请从侧键面板或主应用运行")
        }
        if (!_activeRequest.compareAndSet(null, req)) {
            throw IllegalStateException("已有交互弹窗正在进行，请稍后再试")
        }
        return try {
            withTimeoutOrNull(DIALOG_TIMEOUT_MS) { req.deferred.await() }
        } finally {
            _activeRequest.compareAndSet(req, null)
        }
    }

    fun submit(value: String?) {
        val current = _activeRequest.value ?: return
        if (_activeRequest.compareAndSet(current, null) && !current.deferred.isCompleted) {
            current.deferred.complete(value)
        }
    }

    fun cancelActive() {
        val current = _activeRequest.value ?: return
        if (_activeRequest.compareAndSet(current, null) && !current.deferred.isCompleted) {
            current.deferred.complete(null)
        }
    }
}
