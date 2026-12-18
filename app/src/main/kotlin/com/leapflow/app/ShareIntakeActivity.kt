package com.leapflow.app

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.leapflow.app.core.data.LeapFlowStore
import com.leapflow.app.core.designsystem.components.RuntimeDialogHost
import com.leapflow.app.core.designsystem.theme.LeapFlowTheme
import com.leapflow.app.core.designsystem.theme.LocalLeapTokens

/**
 * 零权限系统级入口接收器：
 * 接收系统「分享菜单（ACTION_SEND）」与「划词菜单（ACTION_PROCESS_TEXT）」传入的纯文本，
 * 将文本注入 {{shared_text}} / {{input}} / {{last_output}} 后由用户选择任意快捷指令直接运行。
 */
class ShareIntakeActivity : ComponentActivity() {

    private var incomingTextState by androidx.compose.runtime.mutableStateOf("")
    private var sourceLabelState by androidx.compose.runtime.mutableStateOf("系统分享面板")

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val updatedText = extractIncomingText(intent)
        if (updatedText.isNotBlank()) {
            incomingTextState = updatedText
            sourceLabelState = if (intent.action == Intent.ACTION_PROCESS_TEXT) "系统划词菜单" else "系统分享面板"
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
            window.attributes = window.attributes.apply { blurBehindRadius = 32 }
        }

        val initialText = extractIncomingText(intent)
        if (initialText.isBlank()) {
            Toast.makeText(this, "未接收到可处理的文本内容", Toast.LENGTH_SHORT).show()
            finishSilently()
            return
        }
        incomingTextState = initialText
        sourceLabelState = if (intent?.action == Intent.ACTION_PROCESS_TEXT) "系统划词菜单" else "系统分享面板"

        LeapFlowStore.initialize(this)

        setContent {
            val workflows by LeapFlowStore.workflows.collectAsState()
            val incomingText = incomingTextState
            val sourceLabel = sourceLabelState
            val tokens = LocalLeapTokens.current
            val candidates = remember(workflows) {
                workflows.filter { !it.isAutomation || it.enabled }
            }

            LeapFlowTheme {
                BackHandler { finishSilently() }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x40121826))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { finishSilently() }
                        ),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {}
                            ),
                        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                        color = tokens.card,
                        border = BorderStroke(1.dp, tokens.border)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 20.dp, vertical = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "用 LeapFlow 处理文本",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = tokens.textPrimary
                                    )
                                    Text(
                                        text = "来源：$sourceLabel · 已注入 {{shared_text}} 与 {{last_output}}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tokens.textSecondary
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(tokens.surfaceMuted)
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = incomingText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textPrimary,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(280.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(candidates, key = { it.id }) { wf ->
                                    Surface(
                                        onClick = {
                                            val hasInteractive = wf.actions.any { it.requiresRuntimeUi }
                                            val hasAppJump = wf.actions.any { it.launchesExternalUi }
                                            LeapFlowStore.launchWorkflow(
                                                context = this@ShareIntakeActivity,
                                                workflow = wf,
                                                source = sourceLabel,
                                                initialVariables = mapOf(
                                                    "shared_text" to incomingText,
                                                    "input" to incomingText,
                                                    "last_output" to incomingText
                                                ),
                                                showToastOnResult = true,
                                                onComplete = { finishSilently() }
                                            )
                                            if (!hasInteractive && hasAppJump) {
                                                window.decorView.postDelayed(
                                                    { if (!isFinishing) finishSilently() },
                                                    350L
                                                )
                                            }
                                        },
                                        shape = RoundedCornerShape(16.dp),
                                        color = tokens.surfaceMuted,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                                        ) {
                                            Text(
                                                text = wf.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = tokens.textPrimary
                                            )
                                            if (wf.subtitle.isNotBlank()) {
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(
                                                    text = wf.subtitle,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = tokens.textSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                RuntimeDialogHost()
            }
        }
    }

    private fun extractIncomingText(intent: Intent?): String {
        if (intent == null) return ""
        return when (intent.action) {
            Intent.ACTION_PROCESS_TEXT ->
                intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString().orEmpty().trim()
            Intent.ACTION_SEND -> {
                val text = intent.getStringExtra(Intent.EXTRA_TEXT)
                    ?: intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
                    ?: intent.getStringExtra(Intent.EXTRA_SUBJECT)
                    ?: ""
                text.trim()
            }
            else -> ""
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
