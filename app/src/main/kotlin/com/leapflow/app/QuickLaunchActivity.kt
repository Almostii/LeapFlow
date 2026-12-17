package com.leapflow.app

import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import com.leapflow.app.core.data.LeapFlowStore

class QuickLaunchActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val slotIndex = resolveSlotIndex()
        val targetId = if (slotIndex == 2) {
            LeapFlowStore.slot2WorkflowId.value
        } else {
            LeapFlowStore.slot1WorkflowId.value
        }

        val workflow = LeapFlowStore.workflows.value.firstOrNull { it.id == targetId }
        if (workflow != null) {
            LeapFlowStore.launchWorkflow(
                context = this,
                workflow = workflow,
                source = "侧键直达 · Slot $slotIndex",
                showToastOnResult = true,
                onComplete = { finishSilently() }
            )
            window.decorView.postDelayed({ if (!isFinishing) finishSilently() }, 450L)
        } else {
            Toast.makeText(this, "槽位 $slotIndex 尚未绑定指令，请在 LeapFlow 中枢页配置", Toast.LENGTH_SHORT).show()
            finishSilently()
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

    private fun resolveSlotIndex(): Int = runCatching {
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getActivityInfo(
                componentName,
                PackageManager.ComponentInfoFlags.of(PackageManager.GET_META_DATA.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.getActivityInfo(componentName, PackageManager.GET_META_DATA)
        }
        info.metaData?.getInt("com.leapflow.SLOT_INDEX", 1) ?: 1
    }.getOrDefault(1)
}
