package com.leapflow.app

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.lifecycleScope
import com.leapflow.app.core.data.LeapFlowStore
import com.leapflow.app.core.designsystem.components.RuntimeDialogHost
import com.leapflow.app.core.designsystem.theme.LeapFlowTheme
import com.leapflow.app.core.model.SideKeyMode
import com.leapflow.app.feature.quicksheet.QuickSheetOverlay
import kotlinx.coroutines.launch

/**
 * 单一包名智能入口路由器（解决澎湃 OS「AI 键 → 打开应用」按包名去重、找不到多图标的问题）：
 * - 点击手机桌面上的 LeapFlow 图标 → 直接进入 MainAppActivity 主管理界面
 * - 按下物理侧边 AI 键 / 悬浮球 / 快捷手势 → 按「中枢」页配置原地浮出透明液态面板或零界面静默直达指定指令
 */
class MainActivity : ComponentActivity() {

    @Volatile
    private var capturedClipboard: String? = null

    private var hostingQuickSheet = false

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hostingQuickSheet && hasFocus && capturedClipboard == null) {
            window.decorView.postDelayed({
                capturedClipboard = runCatching {
                    val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.primaryClip?.takeIf { it.itemCount > 0 }
                        ?.getItemAt(0)?.coerceToText(this)?.toString().orEmpty()
                }.getOrDefault("")
            }, 80L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!isSystemSideKeyTrigger()) {
            openMainAppAndFinish()
            return
        }

        lifecycleScope.launch {
            LeapFlowStore.awaitInitialized(this@MainActivity)
            when (LeapFlowStore.sideKeyMode.value) {
                SideKeyMode.OPEN_MAIN -> openMainAppAndFinish()

                SideKeyMode.QUICK_SHEET -> mountQuickSheetInPlace()

                SideKeyMode.DIRECT_WORKFLOW -> runDirectWorkflowInPlace()
            }
        }
    }

    private fun mountQuickSheetInPlace() {
        hostingQuickSheet = true
        setupTranslucentBlurWindow(blurRadius = 36)
        setContent {
            val workflows by LeapFlowStore.workflows.collectAsState()
            val appMode by LeapFlowStore.appMode.collectAsState()

            LeapFlowTheme {
                QuickSheetOverlay(
                    workflows = workflows,
                    appMode = appMode,
                    onRunWorkflow = { wf ->
                        val hasInteractive = wf.actions.any { it.requiresRuntimeUi }
                        val hasAppJump = wf.actions.any { it.launchesExternalUi }
                        val initVars = buildMap {
                            capturedClipboard?.takeIf { it.isNotEmpty() }?.let { put("clipboard", it) }
                        }
                        LeapFlowStore.launchWorkflow(
                            context = this@MainActivity,
                            workflow = wf,
                            source = "侧键液态面板",
                            initialVariables = initVars,
                            showToastOnResult = true,
                            onComplete = { finishSilently() }
                        )
                        if (!hasInteractive && hasAppJump) {
                            window.decorView.postDelayed({ finishSilently() }, 350L)
                        }
                    },
                    onToggleMode = { LeapFlowStore.toggleAppMode() },
                    onOpenMainApp = { openMainAppAndFinish() },
                    onDismiss = { finishSilently() }
                )
                RuntimeDialogHost()
            }
        }
    }

    private suspend fun runDirectWorkflowInPlace() {
        val workflow = LeapFlowStore.resolveSlotWorkflow(this, 1)
        if (workflow == null) {
            Toast.makeText(
                this,
                "尚未选择侧键直达指令，请在 LeapFlow 中枢页配置",
                Toast.LENGTH_SHORT
            ).show()
            openMainAppAndFinish()
            return
        }

        val hasInteractive = workflow.actions.any { it.requiresRuntimeUi }
        if (hasInteractive) {
            setupTranslucentBlurWindow(blurRadius = 32)
            setContent {
                LeapFlowTheme {
                    RuntimeDialogHost()
                }
            }
        }

        LeapFlowStore.launchWorkflow(
            context = this,
            workflow = workflow,
            source = "物理侧键直达",
            showToastOnResult = true,
            onComplete = { finishSilently() }
        )
        if (!hasInteractive) {
            window.decorView.postDelayed({ finishSilently() }, 320L)
        }
    }

    private fun setupTranslucentBlurWindow(blurRadius: Int) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            window.attributes = window.attributes.apply {
                blurBehindRadius = blurRadius
            }
        }
    }

    private fun isSystemSideKeyTrigger(): Boolean {
        if (intent?.getBooleanExtra(EXTRA_SIMULATE_SIDE_KEY, false) == true) return true
        if (intent?.getBooleanExtra(EXTRA_FORCE_MAIN_UI, false) == true) return false

        // 桌面点击图标会附带图标屏幕坐标矩形 sourceBounds
        if (intent?.sourceBounds != null) return false

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val callerPkg = runCatching { launchedFromPackage }.getOrNull().orEmpty()
            val callerUid = runCatching { launchedFromUid }.getOrDefault(-1)
            if (callerUid == Process.SYSTEM_UID) return true
            if (callerPkg in SYSTEM_SHORTCUT_CALLERS) return true
            if (callerPkg.isNotBlank()) return false
        }

        val flags = intent?.flags ?: 0
        val fromLauncherReset = (flags and Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED) != 0
        return !fromLauncherReset && intent?.action == Intent.ACTION_MAIN
    }

    private fun openMainAppAndFinish() {
        startActivity(
            Intent(this, MainAppActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
        )
        finishSilently()
    }

    private fun finishSilently() {
        if (isFinishing) return
        finish()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }

    companion object {
        const val EXTRA_SIMULATE_SIDE_KEY = "com.leapflow.EXTRA_SIMULATE_SIDE_KEY"
        const val EXTRA_FORCE_MAIN_UI = "com.leapflow.EXTRA_FORCE_MAIN_UI"

        /** 澎湃 OS / MIUI / 原生系统物理侧键、快捷手势与悬浮球的系统拉起方包名 */
        private val SYSTEM_SHORTCUT_CALLERS = setOf(
            "com.android.systemui",
            "android",
            "com.miui.voiceassist",
            "com.xiaomi.aiasst.service",
            "com.miui.touchassistant",
            "com.miui.securitycenter"
        )
    }
}
