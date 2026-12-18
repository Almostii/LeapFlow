package com.leapflow.app

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.leapflow.app.core.data.LeapFlowStore
import com.leapflow.app.core.designsystem.components.RuntimeDialogHost
import com.leapflow.app.core.designsystem.theme.LeapFlowTheme
import com.leapflow.app.feature.quicksheet.QuickSheetOverlay

class QuickSheetActivity : ComponentActivity() {

    @Volatile
    private var capturedClipboard: String? = null

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && capturedClipboard == null) {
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
                blurBehindRadius = 36
            }
        }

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
                            context = this,
                            workflow = wf,
                            source = "侧键液态面板",
                            initialVariables = initVars,
                            showToastOnResult = true,
                            onComplete = { finishSilently() }
                        )
                        // 仅当不含运行时交互弹窗且含跳转外部应用时，延迟 350ms 自动收起透明层
                        if (!hasInteractive && hasAppJump) {
                            window.decorView.postDelayed({ if (!isFinishing) finishSilently() }, 350L)
                        }
                    },
                    onToggleMode = { LeapFlowStore.toggleAppMode() },
                    onOpenMainApp = {
                        startActivity(
                            Intent(this, MainAppActivity::class.java).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                            }
                        )
                        finishSilently()
                    },
                    onDismiss = { finishSilently() }
                )
                RuntimeDialogHost()
            }
        }
    }

    private fun finishSilently() {
        finish()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }
}
