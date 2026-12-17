package com.leapflow.app.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.leapflow.app.core.designsystem.theme.LocalLeapTokens
import com.leapflow.app.core.engine.RuntimeDialogBridge
import com.leapflow.app.core.engine.RuntimeDialogRequest

/**
 * Apple 液态玻璃运行时交互弹窗宿主：
 * 响应 WorkflowExecutor 中的 PromptInput（弹窗输入）与 ChooseOption（菜单选择）。
 * 宿主挂载/销毁会同步通知 RuntimeDialogBridge，避免 Activity 销毁后留下悬空请求。
 */
@Composable
fun RuntimeDialogHost() {
    val request by RuntimeDialogBridge.activeRequest.collectAsState()
    val tokens = LocalLeapTokens.current

    DisposableEffect(Unit) {
        RuntimeDialogBridge.onHostAttached()
        onDispose { RuntimeDialogBridge.onHostDetached() }
    }

    when (val req = request) {
        null -> Unit
        is RuntimeDialogRequest.TextInput -> {
            var inputText by rememberSaveable(req) { mutableStateOf("") }
            val focusRequester = remember { FocusRequester() }
            LaunchedEffect(req) {
                runCatching { focusRequester.requestFocus() }
            }
            AlertDialog(
                onDismissRequest = { RuntimeDialogBridge.submit(null) },
                properties = DialogProperties(dismissOnClickOutside = false),
                containerColor = tokens.card,
                shape = RoundedCornerShape(24.dp),
                title = {
                    Text(
                        text = req.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = tokens.textPrimary
                    )
                },
                text = {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(tokens.controlFill)
                            .padding(horizontal = 12.dp, vertical = 12.dp)
                    ) {
                        if (inputText.isEmpty()) {
                            Text(
                                text = req.hint,
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.textMuted
                            )
                        }
                        BasicTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = tokens.textPrimary),
                            cursorBrush = SolidColor(tokens.accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(
                                onDone = { RuntimeDialogBridge.submit(inputText.trim()) }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                        )
                    }
                },
                confirmButton = {
                    Surface(
                        onClick = { RuntimeDialogBridge.submit(inputText.trim()) },
                        shape = CircleShape,
                        color = tokens.accent
                    ) {
                        Text(
                            text = "继续",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                },
                dismissButton = {
                    TextButton(onClick = { RuntimeDialogBridge.submit(null) }) {
                        Text("取消", color = tokens.textSecondary)
                    }
                }
            )
        }

        is RuntimeDialogRequest.OptionMenu -> {
            AlertDialog(
                onDismissRequest = { RuntimeDialogBridge.submit(null) },
                properties = DialogProperties(dismissOnClickOutside = false),
                containerColor = tokens.card,
                shape = RoundedCornerShape(24.dp),
                title = {
                    Text(
                        text = req.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = tokens.textPrimary
                    )
                },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        req.options.forEach { option ->
                            Surface(
                                onClick = { RuntimeDialogBridge.submit(option) },
                                shape = RoundedCornerShape(14.dp),
                                color = tokens.surfaceMuted,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp)
                                ) {
                                    Text(
                                        text = option,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = tokens.textPrimary
                                    )
                                }
                            }
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = { RuntimeDialogBridge.submit(null) }) {
                        Text("取消", color = tokens.textSecondary)
                    }
                }
            )
        }
    }
}
