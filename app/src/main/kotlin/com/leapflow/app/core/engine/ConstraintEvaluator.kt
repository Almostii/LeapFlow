package com.leapflow.app.core.engine

import android.app.KeyguardManager
import android.content.Context
import android.os.PowerManager
import com.leapflow.app.core.model.ConstraintConfig
import java.util.Calendar

/**
 * 自动化前置条件评估器：校验时间段（含跨午夜）与亮屏/解锁状态。
 */
object ConstraintEvaluator {

    fun matchesAll(context: Context, constraints: List<ConstraintConfig>): Boolean {
        if (constraints.isEmpty()) return true
        return constraints.all { matches(context, it) }
    }

    private fun matches(context: Context, constraint: ConstraintConfig): Boolean = when (constraint) {
        is ConstraintConfig.TimeRange -> isWithinTimeRange(constraint.start, constraint.end)
        is ConstraintConfig.ScreenState -> {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            val unlocked = (pm?.isInteractive == true) && (km?.isKeyguardLocked == false)
            if (constraint.mustBeUnlocked) unlocked else !unlocked
        }
    }

    private fun isWithinTimeRange(start: String, end: String): Boolean {
        val startMin = parseMinutes(start) ?: return true
        val endMin = parseMinutes(end) ?: return true
        val cal = Calendar.getInstance()
        val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        return if (startMin <= endMin) {
            nowMin in startMin..endMin
        } else {
            // 跨午夜区间，例如 22:00 - 07:00
            nowMin >= startMin || nowMin <= endMin
        }
    }

    private fun parseMinutes(hhmm: String): Int? {
        val parts = hhmm.trim().split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }
}
