package com.leapflow.app.core.engine

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 借鉴 HTTP-Shortcuts (MIT) 的挂起式运行时交互对话框桥接器：
 * 让 WorkflowExecutor 在执行到 PromptInput / ChooseOption 时挂起等待用户输入，
 * UI 层（MainActivity / QuickSheetActivity）自动弹出 Apple 液态玻璃弹窗并回传结果。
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
    private val _activeRequest = MutableStateFlow<RuntimeDialogRequest?>(null)
    val activeRequest: StateFlow<RuntimeDialogRequest?> = _activeRequest.asStateFlow()

    suspend fun askText(title: String, hint: String): String? {
        val req = RuntimeDialogRequest.TextInput(title = title, hint = hint)
        _activeRequest.value = req
        return try {
            req.deferred.await()
        } finally {
            if (_activeRequest.value === req) _activeRequest.value = null
        }
    }

    suspend fun askChoice(title: String, options: List<String>): String? {
        val req = RuntimeDialogRequest.OptionMenu(title = title, options = options)
        _activeRequest.value = req
        return try {
            req.deferred.await()
        } finally {
            if (_activeRequest.value === req) _activeRequest.value = null
        }
    }

    fun submit(value: String?) {
        val current = _activeRequest.value ?: return
        _activeRequest.value = null
        if (!current.deferred.isCompleted) {
            current.deferred.complete(value)
        }
    }
}
