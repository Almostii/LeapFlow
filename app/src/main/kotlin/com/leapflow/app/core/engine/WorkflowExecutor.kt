package com.leapflow.app.core.engine

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.KeyEvent
import android.view.Surface
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.leapflow.app.MainActivity
import com.leapflow.app.R
import com.leapflow.app.core.model.ActionStep
import com.leapflow.app.core.model.Workflow
import com.leapflow.app.service.LeapAccessibilityService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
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

    suspend fun execute(
        context: Context,
        workflow: Workflow,
        initialVariables: Map<String, String> = emptyMap(),
        onStepStart: ((Int, ActionStep) -> Unit)? = null
    ): WorkflowExecutionResult {
        val startTime = System.currentTimeMillis()
        if (workflow.actions.isEmpty()) {
            return WorkflowExecutionResult(
                success = true,
                durationMs = 0L,
                summary = "「${workflow.name}」暂无动作步骤"
            )
        }

        val launchContext = context
        val appContext = context.applicationContext
        val variables = initialVariables.toMutableMap()
        var lastMessage = "已完成「${workflow.name}」"

        for ((index, step) in workflow.actions.withIndex()) {
            onStepStart?.invoke(index, step)
            val outcome: Result<String> = try {
                Result.success(executeStep(launchContext, appContext, step, variables))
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
                        summary = "第 ${index + 1} 步失败：$message"
                    )
                }
            }
        }

        return WorkflowExecutionResult(
            success = true,
            durationMs = System.currentTimeMillis() - startTime,
            summary = lastMessage,
            lastOutput = variables["last_output"].orEmpty()
        )
    }

    private suspend fun executeStep(
        launchContext: Context,
        context: Context,
        step: ActionStep,
        variables: MutableMap<String, String>
    ): String = when (step) {
        is ActionStep.OpenApp -> {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(step.packageName)
                ?: throw IllegalStateException("未安装应用：${step.appName} (${step.packageName})")
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            withContext(Dispatchers.Main) {
                runCatching { launchContext.startActivity(launchIntent) }
                    .getOrElse { context.startActivity(launchIntent) }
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
            val intent = Intent().apply {
                component = ComponentName(step.packageName, step.activityName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            withContext(Dispatchers.Main) {
                runCatching { launchContext.startActivity(intent) }
                    .getOrElse {
                        runCatching { context.startActivity(intent) }
                            .getOrElse { err ->
                                throw IllegalStateException("无法拉起页面（可能需目标应用内部参数）：${err.message ?: step.label}")
                            }
                    }
            }
            "已直达 ${step.label}"
        }

        is ActionStep.OpenUri -> {
            val renderedUri = TemplateRenderer.render(step.uri, context, variables)
            val intent = if (renderedUri.startsWith("android.settings.")) {
                Intent(renderedUri).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            } else {
                Intent(Intent.ACTION_VIEW, Uri.parse(renderedUri)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            withContext(Dispatchers.Main) {
                runCatching { launchContext.startActivity(intent) }
                    .getOrElse {
                        runCatching { context.startActivity(intent) }
                            .getOrElse {
                                throw IllegalStateException("未找到可处理该链接的应用：${step.label}")
                            }
                    }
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
                Intent(context, MainActivity::class.java).apply {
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
            val url = TemplateRenderer.render(step.url, context, variables)
            val method = step.method.uppercase()
            val bodyStr = TemplateRenderer.render(step.bodyTemplate, context, variables)
            val requestBuilder = Request.Builder().url(url)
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
                variables[step.saveToVar] = extracted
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
