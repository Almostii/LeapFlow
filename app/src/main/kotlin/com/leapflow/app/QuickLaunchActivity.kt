package com.leapflow.app

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import com.leapflow.app.core.data.LeapFlowStore
import com.leapflow.app.core.designsystem.components.RuntimeDialogHost
import com.leapflow.app.core.designsystem.theme.LeapFlowTheme
import kotlinx.coroutines.launch

/**
 * 桌面固定单条快捷指令执行壳（供「添加到桌面快捷方式」一键运行单条指令使用）。
 */
class QuickLaunchActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        dispatchLaunch(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        dispatchLaunch(intent)
    }

    private fun dispatchLaunch(incoming: Intent?) {
        val explicitWorkflowId = incoming?.getStringExtra(EXTRA_WORKFLOW_ID).orEmpty().trim()
        lifecycleScope.launch {
            val workflow = if (explicitWorkflowId.isNotEmpty()) {
                LeapFlowStore.resolveWorkflowById(this@QuickLaunchActivity, explicitWorkflowId)
            } else {
                LeapFlowStore.resolveSlotWorkflow(this@QuickLaunchActivity, 1)
            }

            if (workflow == null) {
                Toast.makeText(
                    this@QuickLaunchActivity,
                    "未找到该快捷指令（可能已被删除）",
                    Toast.LENGTH_SHORT
                ).show()
                finishSilently()
                return@launch
            }

            val hasInteractive = workflow.actions.any { it.requiresRuntimeUi }
            if (hasInteractive) {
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
                    window.attributes = window.attributes.apply { blurBehindRadius = 32 }
                }
                setContent {
                    LeapFlowTheme {
                        RuntimeDialogHost()
                    }
                }
            }

            LeapFlowStore.launchWorkflow(
                context = this@QuickLaunchActivity,
                workflow = workflow,
                source = if (explicitWorkflowId.isNotEmpty()) "桌面快捷方式" else "侧键直达",
                showToastOnResult = true,
                onComplete = { finishSilently() }
            )
            if (!hasInteractive) {
                window.decorView.postDelayed({ finishSilently() }, 350L)
            }
        }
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
        const val EXTRA_WORKFLOW_ID = "com.leapflow.EXTRA_WORKFLOW_ID"
    }
}
