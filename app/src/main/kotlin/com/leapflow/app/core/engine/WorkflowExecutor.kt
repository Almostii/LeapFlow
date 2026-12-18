package com.leapflow.app.core.engine

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.AlarmClock
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.view.KeyEvent
import android.view.Surface
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.leapflow.app.MainAppActivity
import com.leapflow.app.R
import com.leapflow.app.core.data.LeapFlowStore
import com.leapflow.app.core.data.LocalVaultStore
import com.leapflow.app.core.model.ActionStep
import com.leapflow.app.core.model.Workflow
import com.leapflow.app.service.LeapAccessibilityService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.yield
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.roundToInt

data class WorkflowExecutionResult(
    val success: Boolean,
    val durationMs: Long,
    val summary: String,
    val lastOutput: String = "",
    val cancelled: Boolean = false
)

/** 用户主动取消运行时交互（输入/菜单），属于正常中断而非执行失败 */
class UserCancelledException(message: String) : Exception(message)

/**
 * LeapFlow 核心顺序动作流执行引擎（M3 真实落地）：
 * 支持所有内置积木的真实执行（深链、应用、亮度、音量、勿扰、手电筒、OkHttp 网络、无障碍手势/点击）。
 */
object WorkflowExecutor {

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(18, TimeUnit.SECONDS)
            .writeTimeout(12, TimeUnit.SECONDS)
            .build()
    }

    @Volatile
    private var torchEnabled: Boolean = false

    @Volatile
    private var torchCallbackRegistered: Boolean = false

    private const val NOTIFY_CHANNEL_ID = "leapflow_workflow_notify"

    @Volatile
    private var notifyChannelReady: Boolean = false

    private val notificationIdSeq = AtomicInteger(2000)

    private const val MAX_EXECUTION_STEPS = 2000
    private const val MAX_SUB_WORKFLOW_DEPTH = 5

    private data class LoopFrame(
        val startIndex: Int,
        val remaining: Int,
        val iteration: Int,
        val indexVar: String
    )

    suspend fun execute(
        context: Context,
        workflow: Workflow,
        initialVariables: Map<String, String> = emptyMap(),
        onStepStart: ((Int, ActionStep) -> Unit)? = null
    ): WorkflowExecutionResult {
        val variables = initialVariables.toMutableMap()
        return executeInternal(
            appContext = context.applicationContext,
            workflow = workflow,
            variables = variables,
            depth = 0,
            onStepStart = onStepStart
        )
    }

    private suspend fun executeInternal(
        appContext: Context,
        workflow: Workflow,
        variables: MutableMap<String, String>,
        depth: Int,
        onStepStart: ((Int, ActionStep) -> Unit)?
    ): WorkflowExecutionResult {
        val startTime = System.currentTimeMillis()
        val steps = workflow.actions
        if (steps.isEmpty()) {
            return WorkflowExecutionResult(
                success = true,
                durationMs = 0L,
                summary = "「${workflow.name}」暂无动作步骤"
            )
        }

        var lastMessage = "已完成「${workflow.name}」"
        val loopStack = ArrayDeque<LoopFrame>()
        var pc = 0
        var executedCount = 0

        while (pc < steps.size) {
            yield()
            if (++executedCount > MAX_EXECUTION_STEPS) {
                return WorkflowExecutionResult(
                    success = false,
                    durationMs = System.currentTimeMillis() - startTime,
                    summary = "执行步数超过安全上限（$MAX_EXECUTION_STEPS 步），已自动中止防止死循环"
                )
            }
            val step = steps[pc]
            onStepStart?.invoke(pc, step)

            when (step) {
                is ActionStep.IfStart -> {
                    val left = TemplateRenderer.render(step.leftTemplate, appContext, variables)
                    val right = TemplateRenderer.render(step.rightTemplate, appContext, variables)
                    val passed = try {
                        LocalLogicEngine.evaluateCondition(left, step.operator, right)
                    } catch (e: Throwable) {
                        if (!step.continueOnError) {
                            return WorkflowExecutionResult(
                                success = false,
                                durationMs = System.currentTimeMillis() - startTime,
                                summary = "第 ${pc + 1} 步失败：${e.message ?: "条件评估失败"}"
                            )
                        }
                        false
                    }
                    pc = if (passed) {
                        pc + 1
                    } else {
                        LocalLogicEngine.findMatchingElseOrEndIf(steps, pc) + 1
                    }
                    continue
                }

                is ActionStep.ElseBranch -> {
                    pc = LocalLogicEngine.findMatchingEndIf(steps, pc) + 1
                    continue
                }

                is ActionStep.EndIf -> {
                    pc++
                    continue
                }

                is ActionStep.RepeatStart -> {
                    val rawCount = TemplateRenderer.render(step.countTemplate, appContext, variables).trim()
                    val count = (rawCount.toDoubleOrNull()?.toInt() ?: 0).coerceIn(0, 200)
                    if (count <= 0) {
                        pc = LocalLogicEngine.findMatchingEndRepeat(steps, pc) + 1
                    } else {
                        val varName = step.indexVar.trim().ifBlank { "loop_index" }
                        loopStack.addLast(
                            LoopFrame(
                                startIndex = pc,
                                remaining = count - 1,
                                iteration = 1,
                                indexVar = varName
                            )
                        )
                        variables[varName] = "1"
                        pc++
                    }
                    continue
                }

                is ActionStep.EndRepeat -> {
                    if (loopStack.isNotEmpty()) {
                        val frame = loopStack.removeLast()
                        if (frame.remaining > 0) {
                            val nextIter = frame.iteration + 1
                            loopStack.addLast(
                                frame.copy(
                                    remaining = frame.remaining - 1,
                                    iteration = nextIter
                                )
                            )
                            variables[frame.indexVar] = nextIter.toString()
                            pc = frame.startIndex + 1
                        } else {
                            pc++
                        }
                    } else {
                        pc++
                    }
                    continue
                }

                is ActionStep.StopWorkflow -> {
                    val stopMsg = TemplateRenderer.render(step.messageTemplate, appContext, variables)
                        .ifBlank { "已停止执行" }
                    return WorkflowExecutionResult(
                        success = true,
                        durationMs = System.currentTimeMillis() - startTime,
                        summary = stopMsg,
                        lastOutput = variables["last_output"].orEmpty()
                    )
                }

                else -> Unit
            }

            val outcome: Result<String> = try {
                Result.success(executeStep(appContext, step, variables, depth))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                Result.failure(e)
            }
            if (outcome.isSuccess) {
                val msg = outcome.getOrNull().orEmpty()
                if (msg.isNotBlank()) {
                    lastMessage = msg
                    variables["last_output"] = msg
                }
            } else {
                val err = outcome.exceptionOrNull()
                if (err is UserCancelledException) {
                    return WorkflowExecutionResult(
                        success = false,
                        durationMs = System.currentTimeMillis() - startTime,
                        summary = err.message ?: "已取消",
                        cancelled = true
                    )
                }
                val message = err?.message ?: "执行失败"
                if (!step.continueOnError) {
                    return WorkflowExecutionResult(
                        success = false,
                        durationMs = System.currentTimeMillis() - startTime,
                        summary = "第 ${pc + 1} 步失败：$message"
                    )
                }
            }
            pc++
        }

        return WorkflowExecutionResult(
            success = true,
            durationMs = System.currentTimeMillis() - startTime,
            summary = lastMessage,
            lastOutput = variables["last_output"].orEmpty()
        )
    }

    private suspend fun executeStep(
        context: Context,
        step: ActionStep,
        variables: MutableMap<String, String>,
        depth: Int
    ): String = when (step) {
        is ActionStep.OpenApp -> {
            try {
                val launchIntent = ExternalIntentLauncher.buildAppLaunchIntent(
                    context = context,
                    packageName = step.packageName,
                    appLabel = step.appName
                )
                withContext(Dispatchers.Main) {
                    ExternalIntentLauncher.launch(context, launchIntent)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                throw IllegalStateException("打开「${step.appName}」失败：${e.message ?: "无法启动应用"}")
            }
            // 若无障碍已连接，智能等待目标 App 真正切到前台并渲染稳定，防止后续手势提前误滑
            if (LeapAccessibilityService.isConnectedNow()) {
                val deadline = System.currentTimeMillis() + 3000L
                while (System.currentTimeMillis() < deadline) {
                    if (LeapAccessibilityService.foregroundPackage.value == step.packageName) break
                    delay(120L)
                }
                delay(420L)
            }
            "已打开 ${step.appName}"
        }

        is ActionStep.OpenActivity -> {
            try {
                val intent = ExternalIntentLauncher.buildActivityIntent(
                    context = context,
                    packageName = step.packageName,
                    activityName = step.activityName,
                    label = step.label
                )
                withContext(Dispatchers.Main) {
                    ExternalIntentLauncher.launch(context, intent)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                throw IllegalStateException("打开「${step.label}」失败：${e.message ?: "目标页面无法启动"}")
            }
            "已直达 ${step.label}"
        }

        is ActionStep.OpenUri -> {
            val renderedUri = TemplateRenderer.render(step.uri, context, variables).trim()
            if (renderedUri.isEmpty()) {
                throw IllegalStateException("打开「${step.label}」失败：URI 为空，请检查步骤参数")
            }
            try {
                val intent = ExternalIntentLauncher.buildUriIntent(context, renderedUri)
                withContext(Dispatchers.Main) {
                    ExternalIntentLauncher.launch(context, intent)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                throw IllegalStateException("打开「${step.label}」失败：${e.message ?: "链接无效或没有应用可处理"}")
            }
            "已直达 ${step.label}"
        }

        is ActionStep.AppShortcut -> {
            OfficialShortcutHelper.launchShortcutUri(context, step.intentUri).getOrThrow()
            "已启动 ${step.label}"
        }

        is ActionStep.MediaControl -> {
            val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val command = step.command.trim().uppercase()
            val keyCode = when (command) {
                "PLAY_PAUSE" -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
                "NEXT" -> KeyEvent.KEYCODE_MEDIA_NEXT
                "PREVIOUS" -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
                "STOP" -> KeyEvent.KEYCODE_MEDIA_STOP
                else -> throw IllegalStateException("未知媒体指令：$command")
            }
            audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
            step.title()
        }

        is ActionStep.DisplayControl -> {
            if (!Settings.System.canWrite(context)) {
                throw IllegalStateException("请先在「中枢」页授权「修改系统设置」")
            }
            when (step.mode.trim().uppercase()) {
                "AUTO_BRIGHTNESS_ON" -> Settings.System.putInt(
                    context.contentResolver,
                    Settings.System.SCREEN_BRIGHTNESS_MODE,
                    Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
                )
                "AUTO_BRIGHTNESS_OFF" -> Settings.System.putInt(
                    context.contentResolver,
                    Settings.System.SCREEN_BRIGHTNESS_MODE,
                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                )
                "LOCK_PORTRAIT" -> {
                    Settings.System.putInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0)
                    Settings.System.putInt(context.contentResolver, Settings.System.USER_ROTATION, Surface.ROTATION_0)
                }
                "LOCK_LANDSCAPE" -> {
                    Settings.System.putInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0)
                    Settings.System.putInt(context.contentResolver, Settings.System.USER_ROTATION, Surface.ROTATION_90)
                }
                "AUTO_ROTATE_TOGGLE" -> {
                    val current = Settings.System.getInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0)
                    Settings.System.putInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, if (current == 1) 0 else 1)
                }
                else -> throw IllegalStateException("未知显示模式：${step.mode}")
            }
            step.title()
        }

        is ActionStep.SendNotification -> {
            if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
                throw IllegalStateException("请先在「中枢 → 引擎权限体检」授权通知展示权限")
            }
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            ensureNotificationChannel(nm)
            val body = TemplateRenderer.render(step.contentTemplate, context, variables)
            val contentIntent = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainAppActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                },
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val notification = NotificationCompat.Builder(context, NOTIFY_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_leapflow)
                .setContentTitle(TemplateRenderer.render(step.notifyTitle, context, variables))
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setContentIntent(contentIntent)
                .setAutoCancel(true)
                .build()
            nm.notify(notificationIdSeq.incrementAndGet(), notification)
            "已发送通知：${step.notifyTitle}"
        }

        is ActionStep.PromptInput -> {
            val title = TemplateRenderer.render(step.title, context, variables)
            val hint = TemplateRenderer.render(step.hint, context, variables)
            val answer = RuntimeDialogBridge.askText(title, hint)
                ?: throw UserCancelledException("已取消输入")
            variables[step.saveToVar] = answer
            variables["last_output"] = answer
            answer
        }

        is ActionStep.ChooseOption -> {
            val renderedCsv = TemplateRenderer.render(step.optionsCsv, context, variables)
            val options = renderedCsv.split(",", "，").map { it.trim() }.filter { it.isNotEmpty() }
            if (options.isEmpty()) throw IllegalStateException("菜单选项为空")
            val title = TemplateRenderer.render(step.title, context, variables)
            val picked = RuntimeDialogBridge.askChoice(title, options)
                ?: throw UserCancelledException("已取消选择")
            variables[step.saveToVar] = picked
            variables["last_output"] = picked
            picked
        }

        is ActionStep.Delay -> {
            delay(step.millis.coerceAtLeast(0L))
            "等待 ${step.millis}ms"
        }

        is ActionStep.UiGesture -> {
            val service = LeapAccessibilityService.requireConnected()
            val result = service.performSwipe(
                startXPercent = step.startXPercent,
                startYPercent = step.startYPercent,
                endXPercent = step.endXPercent,
                endYPercent = step.endYPercent,
                durationMs = 620L
            ).getOrThrow()
            delay(380L)
            result
        }

        is ActionStep.UiWaitAndClick -> {
            val service = LeapAccessibilityService.requireConnected()
            val target = TemplateRenderer.render(step.targetText, context, variables)
            service.waitAndClick(target, step.timeoutMs).getOrThrow()
        }

        is ActionStep.UiGlobalAction -> {
            val service = LeapAccessibilityService.requireConnected()
            service.executeGlobalAction(step.actionType).getOrThrow()
        }

        is ActionStep.UiInputText -> {
            val service = LeapAccessibilityService.requireConnected()
            val text = TemplateRenderer.render(step.textTemplate, context, variables)
            service.inputTextIntoFocused(text).getOrThrow()
        }

        is ActionStep.SetRingerMode -> {
            val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val targetMode = when (step.mode) {
                "SILENT" -> AudioManager.RINGER_MODE_SILENT
                "VIBRATE" -> AudioManager.RINGER_MODE_VIBRATE
                else -> AudioManager.RINGER_MODE_NORMAL
            }
            if (targetMode == AudioManager.RINGER_MODE_SILENT) {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if (!nm.isNotificationPolicyAccessGranted) {
                    throw IllegalStateException("切静音需先在中枢页授权「勿扰模式控制权」")
                }
            }
            audio.ringerMode = targetMode
            step.title()
        }

        is ActionStep.Vibrate -> {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            vibrator.vibrate(
                VibrationEffect.createOneShot(step.durationMs.coerceIn(15L, 1000L), VibrationEffect.DEFAULT_AMPLITUDE)
            )
            "已震动反馈"
        }

        is ActionStep.WriteClipboard -> {
            val rendered = TemplateRenderer.render(step.textTemplate, context, variables)
            withContext(Dispatchers.Main) {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("LeapFlow", rendered))
            }
            "已写入剪贴板"
        }

        is ActionStep.SetBrightness -> {
            if (!Settings.System.canWrite(context)) {
                throw IllegalStateException("请在「中枢」页授权「修改系统设置」")
            }
            val value = ((step.percent.coerceIn(1, 100) / 100f) * 255f).roundToInt().coerceIn(1, 255)
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS,
                value
            )
            "亮度已设为 ${step.percent}%"
        }

        is ActionStep.SetVolume -> {
            val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val stream = when (step.streamLabel) {
                "铃声" -> AudioManager.STREAM_RING
                "闹钟" -> AudioManager.STREAM_ALARM
                else -> AudioManager.STREAM_MUSIC
            }
            val max = audio.getStreamMaxVolume(stream)
            val targetVol = ((step.percent.coerceIn(0, 100) / 100f) * max).roundToInt().coerceIn(0, max)
            audio.setStreamVolume(stream, targetVol, 0)
            "${step.streamLabel}音量已设为 ${step.percent}%"
        }

        is ActionStep.SetDnd -> {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (!nm.isNotificationPolicyAccessGranted) {
                throw IllegalStateException("请在「中枢」页授权「勿扰模式控制权」")
            }
            val filter = if (step.enabled) {
                NotificationManager.INTERRUPTION_FILTER_PRIORITY
            } else {
                NotificationManager.INTERRUPTION_FILTER_ALL
            }
            nm.setInterruptionFilter(filter)
            if (step.enabled) "已开启勿扰模式" else "已关闭勿扰模式"
        }

        is ActionStep.ToggleFlashlight -> {
            val cam = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            ensureTorchCallback(cam)
            val backCameraId = cam.cameraIdList.firstOrNull { id ->
                val chars = cam.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val facingBack = chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
                hasFlash && facingBack
            } ?: throw IllegalStateException("未找到可用的后置闪光灯")
            val next = !torchEnabled
            cam.setTorchMode(backCameraId, next)
            torchEnabled = next
            if (next) "手电筒已打开" else "手电筒已关闭"
        }

        is ActionStep.HttpRequest -> withContext(Dispatchers.IO) {
            val rawUrl = TemplateRenderer.render(step.url, context, variables).trim()
            if (rawUrl.isEmpty()) throw IllegalStateException("HTTP 请求 URL 为空")
            val normalizedUrl = ExternalIntentLauncher.normalizeUri(rawUrl)
            val method = step.method.trim().uppercase().ifBlank { "GET" }
            val bodyStr = TemplateRenderer.render(step.bodyTemplate, context, variables)
            val requestBuilder = try {
                Request.Builder().url(normalizedUrl)
            } catch (e: IllegalArgumentException) {
                throw IllegalStateException("HTTP URL 格式无效（请以 http:// 或 https:// 开头）：$rawUrl")
            }
            if (method == "GET" || method == "HEAD") {
                requestBuilder.method(method, null)
            } else {
                val payload = bodyStr.ifBlank { "{}" }
                requestBuilder.method(method, payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
            }
            httpClient.newCall(requestBuilder.build()).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException("HTTP ${resp.code} ${resp.message}")
                }
                val extracted = if (step.jsonExtractPath.isNotBlank()) {
                    JsonPathExtractor.extract(raw, step.jsonExtractPath)
                } else {
                    raw
                }
                val targetVar = step.saveToVar.trim().ifBlank { "response" }
                variables[targetVar] = extracted
                variables["last_output"] = extracted
                "请求成功 (${resp.code})"
            }
        }

        is ActionStep.ShowMessage -> {
            val rendered = TemplateRenderer.render(step.messageTemplate, context, variables)
            withContext(Dispatchers.Main) {
                Toast.makeText(context, "${step.title}：$rendered", Toast.LENGTH_LONG).show()
            }
            rendered
        }

        is ActionStep.RunWorkflow -> {
            if (depth >= MAX_SUB_WORKFLOW_DEPTH) {
                throw IllegalStateException("子指令嵌套层级超过上限（最多 $MAX_SUB_WORKFLOW_DEPTH 层）")
            }
            val all = LeapFlowStore.workflows.value
            val target = all.firstOrNull { it.id == step.targetWorkflowId }
                ?: all.firstOrNull { it.name == step.targetWorkflowName }
                ?: throw IllegalStateException("未找到子指令「${step.targetWorkflowName}」")
            val subResult = executeInternal(
                appContext = context,
                workflow = target,
                variables = variables,
                depth = depth + 1,
                onStepStart = null
            )
            if (subResult.cancelled) {
                throw UserCancelledException(subResult.summary)
            }
            if (!subResult.success) {
                throw IllegalStateException("子指令「${target.name}」失败：${subResult.summary}")
            }
            subResult.lastOutput.ifBlank { subResult.summary }
        }

        is ActionStep.TextTransform -> {
            val src = TemplateRenderer.render(step.sourceTemplate, context, variables)
            val arg1 = TemplateRenderer.render(step.arg1, context, variables)
            val arg2 = TemplateRenderer.render(step.arg2, context, variables)
            val out = LocalLogicEngine.transformText(src, step.operation, arg1, arg2)
            val varName = step.saveToVar.trim().ifBlank { "text_out" }
            variables[varName] = out
            variables["last_output"] = out
            out
        }

        is ActionStep.MathEval -> {
            val expr = TemplateRenderer.render(step.expressionTemplate, context, variables)
            val result = LocalMathEvaluator.evaluate(expr)
            val varName = step.saveToVar.trim().ifBlank { "calc" }
            variables[varName] = result
            variables["last_output"] = result
            result
        }

        is ActionStep.StoreValue -> {
            val renderedKey = TemplateRenderer.render(step.key, context, variables)
            val renderedVal = TemplateRenderer.render(step.valueTemplate, context, variables)
            LocalVaultStore.put(context, renderedKey, renderedVal)
            "已保存本地键值：$renderedKey"
        }

        is ActionStep.ReadValue -> {
            val renderedKey = TemplateRenderer.render(step.key, context, variables)
            val fallback = TemplateRenderer.render(step.defaultValue, context, variables)
            val value = LocalVaultStore.get(context, renderedKey, fallback)
            val varName = step.saveToVar.trim().ifBlank { "stored" }
            variables[varName] = value
            variables["last_output"] = value
            value
        }

        is ActionStep.SystemShare -> {
            val text = TemplateRenderer.render(step.textTemplate, context, variables)
            if (text.isBlank()) throw IllegalStateException("分享内容为空")
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
            val chooser = Intent.createChooser(sendIntent, "分享内容").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            withContext(Dispatchers.Main) {
                ExternalIntentLauncher.launch(context, chooser)
            }
            "已调起系统分享"
        }

        is ActionStep.SetAlarmTimer -> {
            val label = TemplateRenderer.render(step.label, context, variables).ifBlank { "LeapFlow 提醒" }
            val intent = if (step.mode.equals("ALARM", ignoreCase = true)) {
                Intent(AlarmClock.ACTION_SET_ALARM).apply {
                    putExtra(AlarmClock.EXTRA_HOUR, step.hourOrSeconds.coerceIn(0, 23))
                    putExtra(AlarmClock.EXTRA_MINUTES, step.minute.coerceIn(0, 59))
                    putExtra(AlarmClock.EXTRA_MESSAGE, label)
                    putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            } else {
                Intent(AlarmClock.ACTION_SET_TIMER).apply {
                    putExtra(AlarmClock.EXTRA_LENGTH, step.hourOrSeconds.coerceIn(1, 86400))
                    putExtra(AlarmClock.EXTRA_MESSAGE, label)
                    putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            withContext(Dispatchers.Main) {
                ExternalIntentLauncher.launch(context, intent)
            }
            step.title()
        }

        is ActionStep.SpeakText -> {
            val text = TemplateRenderer.render(step.textTemplate, context, variables).trim()
            if (text.isEmpty()) throw IllegalStateException("朗读内容为空")
            speakLocally(context, text)
            "已开始朗读"
        }

        is ActionStep.GetDeviceInfo -> {
            val value = readDeviceMetric(context, step.metric, variables)
            val varName = step.saveToVar.trim().ifBlank { "device_info" }
            variables[varName] = value
            variables["last_output"] = value
            value
        }

        is ActionStep.IfStart,
        is ActionStep.ElseBranch,
        is ActionStep.EndIf,
        is ActionStep.RepeatStart,
        is ActionStep.EndRepeat,
        is ActionStep.StopWorkflow -> ""
    }

    private suspend fun speakLocally(context: Context, text: String) {
        val ready = CompletableDeferred<Boolean>()
        val utteranceDone = CompletableDeferred<Boolean>()
        val utteranceId = "lf_${System.currentTimeMillis()}"
        var tts: TextToSpeech? = null
        try {
            withContext(Dispatchers.Main) {
                tts = TextToSpeech(context.applicationContext) { status ->
                    ready.complete(status == TextToSpeech.SUCCESS)
                }
            }
            val ok = withTimeoutOrNull(4000L) { ready.await() } == true
            val engine = tts
            if (!ok || engine == null) {
                throw IllegalStateException("系统语音引擎初始化失败")
            }
            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) = Unit
                override fun onDone(id: String?) {
                    utteranceDone.complete(true)
                }
                @Deprecated("Deprecated in Java")
                override fun onError(id: String?) {
                    utteranceDone.complete(false)
                }
                override fun onError(id: String?, errorCode: Int) {
                    utteranceDone.complete(false)
                }
                override fun onStop(id: String?, interrupted: Boolean) {
                    utteranceDone.complete(true)
                }
            })
            engine.language = Locale.getDefault()
            val queued = engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
            if (queued == TextToSpeech.ERROR) {
                throw IllegalStateException("系统语音引擎无法播报该文本")
            }
            val maxWaitMs = maxOf(10_000L, text.length * 450L).coerceAtMost(120_000L)
            withTimeoutOrNull(maxWaitMs) { utteranceDone.await() }
        } finally {
            withContext(kotlinx.coroutines.NonCancellable) {
                runCatching {
                    tts?.stop()
                    tts?.shutdown()
                }
            }
        }
    }

    private fun readDeviceMetric(
        context: Context,
        metric: String,
        variables: Map<String, String>
    ): String {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        return when (metric.trim().uppercase()) {
            "BATTERY_LEVEL" -> {
                val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
                val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
                if (level >= 0 && scale > 0) ((level * 100) / scale).toString() else "0"
            }
            "IS_CHARGING" -> {
                val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
                val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                    status == BatteryManager.BATTERY_STATUS_FULL
                if (charging) "true" else "false"
            }
            "DATE_TIME" -> SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
            "TIMESTAMP" -> System.currentTimeMillis().toString()
            "CLIPBOARD" -> TemplateRenderer.render("{{clipboard}}", context, variables)
            "CURRENT_APP" -> LeapAccessibilityService.foregroundPackage.value.orEmpty().ifBlank {
                LeapAccessibilityService.instance.value?.rootInActiveWindow?.packageName?.toString().orEmpty()
            }
            else -> throw IllegalStateException("未知设备状态项：$metric")
        }
    }

    private fun ensureNotificationChannel(nm: NotificationManager) {
        if (notifyChannelReady) return
        nm.createNotificationChannel(
            NotificationChannel(NOTIFY_CHANNEL_ID, "指令执行通知", NotificationManager.IMPORTANCE_DEFAULT)
        )
        notifyChannelReady = true
    }

    private fun ensureTorchCallback(cam: CameraManager) {
        if (torchCallbackRegistered) return
        torchCallbackRegistered = true
        runCatching {
            cam.registerTorchCallback(
                object : CameraManager.TorchCallback() {
                    override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                        torchEnabled = enabled
                    }
                },
                Handler(Looper.getMainLooper())
            )
        }
    }
}
