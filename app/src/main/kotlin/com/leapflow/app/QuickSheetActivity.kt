package com.leapflow.app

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
import com.leapflow.app.core.model.ActionStep
import com.leapflow.app.feature.quicksheet.QuickSheetOverlay

class QuickSheetActivity : ComponentActivity() {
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
                        val hasInteractive = wf.actions.any {
                            it is ActionStep.PromptInput || it is ActionStep.ChooseOption
                        }
                        val hasAppJump = wf.actions.any {
                            it is ActionStep.OpenApp ||
                                it is ActionStep.OpenActivity ||
                                it is ActionStep.AppShortcut ||
                                it is ActionStep.OpenUri
                        }
                        LeapFlowStore.launchWorkflow(
                            context = this,
                            workflow = wf,
                            source = "侧键液态面板",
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
                            Intent(this, MainActivity::class.java).apply {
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
