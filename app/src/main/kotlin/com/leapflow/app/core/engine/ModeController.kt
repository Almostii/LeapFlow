package com.leapflow.app.core.engine

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.leapflow.app.core.model.AppMode
import com.leapflow.app.service.AutomationGuardService

/**
 * 双形态热切换总控：
 * - MANUAL_ONLY：彻底停止 AutomationGuardService，实现零后台常驻
 * - AUTO_GUARD：启动轻量前台守护服务，按启用规则动态监听事件
 */
object ModeController {

    fun applyMode(context: Context, mode: AppMode) {
        val appContext = context.applicationContext
        val serviceIntent = Intent(appContext, AutomationGuardService::class.java)
        when (mode) {
            AppMode.MANUAL_ONLY -> {
                runCatching { appContext.stopService(serviceIntent) }
            }
            AppMode.AUTO_GUARD -> {
                runCatching { ContextCompat.startForegroundService(appContext, serviceIntent) }
            }
        }
    }
}
