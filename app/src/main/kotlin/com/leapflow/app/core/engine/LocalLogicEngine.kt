package com.leapflow.app.core.engine

import android.net.Uri
import android.util.Base64
import com.leapflow.app.core.model.ActionStep
import java.security.MessageDigest
import java.util.regex.PatternSyntaxException

/**
 * 纯本地流程控制与文本处理引擎：
 * - 条件评估与配对块导航借鉴自 ChaoMixian/vFlow (GPL-2.0+) ConditionEvaluator & BlockNavigator
 * - 文本正则/编解码/哈希借鉴自 AVMLOVER/Shortcuts (GPL-3.0)
 */
object LocalLogicEngine {

    fun evaluateCondition(left: String, operator: String, right: String): Boolean {
        val op = operator.trim().uppercase()
        val lNum = left.trim().toDoubleOrNull()
        val rNum = right.trim().toDoubleOrNull()
        return when (op) {
            "EQUALS", "==" -> if (lNum != null && rNum != null) lNum == rNum else left.trim().equals(right.trim(), ignoreCase = true)
            "NOT_EQUALS", "!=" -> if (lNum != null && rNum != null) lNum != rNum else !left.trim().equals(right.trim(), ignoreCase = true)
            "CONTAINS" -> left.contains(right, ignoreCase = true)
            "NOT_CONTAINS" -> !left.contains(right, ignoreCase = true)
            "STARTS_WITH" -> left.startsWith(right, ignoreCase = true)
            "ENDS_WITH" -> left.endsWith(right, ignoreCase = true)
            "REGEX" -> compileRegex(right).containsMatchIn(left)
            "GT", ">" -> lNum != null && rNum != null && lNum > rNum
            "GTE", ">=" -> lNum != null && rNum != null && lNum >= rNum
            "LT", "<" -> lNum != null && rNum != null && lNum < rNum
            "LTE", "<=" -> lNum != null && rNum != null && lNum <= rNum
            "IS_EMPTY" -> left.isBlank()
            "NOT_EMPTY" -> left.isNotBlank()
            else -> throw IllegalStateException("未知条件运算符：$operator")
        }
    }

    /** 从 IfStart 向后查找同层级的 ElseBranch 或 EndIf 索引 */
    fun findMatchingElseOrEndIf(steps: List<ActionStep>, ifIndex: Int): Int {
        var depth = 1
        for (i in (ifIndex + 1) until steps.size) {
            when (steps[i]) {
                is ActionStep.IfStart -> depth++
                is ActionStep.ElseBranch -> if (depth == 1) return i
                is ActionStep.EndIf -> {
                    depth--
                    if (depth == 0) return i
                }
                else -> Unit
            }
        }
        return steps.size
    }

    /** 从 IfStart 或 ElseBranch 向后查找同层级的 EndIf 索引 */
    fun findMatchingEndIf(steps: List<ActionStep>, startIndex: Int): Int {
        var depth = 1
        for (i in (startIndex + 1) until steps.size) {
            when (steps[i]) {
                is ActionStep.IfStart -> depth++
                is ActionStep.EndIf -> {
                    depth--
                    if (depth == 0) return i
                }
                else -> Unit
            }
        }
        return steps.size
    }

    /** 从 RepeatStart 向后查找同层级的 EndRepeat 索引 */
    fun findMatchingEndRepeat(steps: List<ActionStep>, repeatIndex: Int): Int {
        var depth = 1
        for (i in (repeatIndex + 1) until steps.size) {
            when (steps[i]) {
                is ActionStep.RepeatStart -> depth++
                is ActionStep.EndRepeat -> {
                    depth--
                    if (depth == 0) return i
                }
                else -> Unit
            }
        }
        return steps.size
    }

    /** 计算每个步骤在编辑器中的视觉缩进层级（0..3） */
    fun computeIndentLevels(steps: List<ActionStep>): List<Int> {
        val result = ArrayList<Int>(steps.size)
        var depth = 0
        for (step in steps) {
            when (step) {
                is ActionStep.ElseBranch -> {
                    result += (depth - 1).coerceIn(0, 3)
                }
                is ActionStep.EndIf, is ActionStep.EndRepeat -> {
                    depth = (depth - 1).coerceAtLeast(0)
                    result += depth.coerceIn(0, 3)
                }
                is ActionStep.IfStart, is ActionStep.RepeatStart -> {
                    result += depth.coerceIn(0, 3)
                    depth++
                }
                else -> {
                    result += depth.coerceIn(0, 3)
                }
            }
        }
        return result
    }

    fun transformText(source: String, operation: String, arg1: String, arg2: String): String {
        return when (operation.trim().uppercase()) {
            "TRIM" -> source.trim()
            "UPPER" -> source.uppercase()
            "LOWER" -> source.lowercase()
            "REPLACE" -> source.replace(arg1, arg2)
            "REGEX_REPLACE" -> compileRegex(arg1).replace(source, arg2)
            "REGEX_EXTRACT" -> {
                val m = compileRegex(arg1).find(source)
                when {
                    m == null -> ""
                    m.groupValues.size > 1 -> m.groupValues[1]
                    else -> m.value
                }
            }
            "URL_ENCODE" -> encodeUtf8Percent(source)
            "URL_DECODE" -> decodeUtf8Percent(source)
            "BASE64_ENCODE" -> encodeBase64(source)
            "BASE64_DECODE" -> decodeBase64(source)
            "SHA256" -> MessageDigest.getInstance("SHA-256")
                .digest(source.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
            "LENGTH" -> source.length.toString()
            "SPLIT_FIRST" -> {
                val delim = arg1.ifEmpty { "\n" }
                source.split(delim).firstOrNull()?.trim().orEmpty()
            }
            "SPLIT_LINE" -> {
                val idx = arg1.trim().toIntOrNull()?.coerceAtLeast(1) ?: 1
                source.lines().getOrNull(idx - 1).orEmpty()
            }
            else -> throw IllegalStateException("未知文本处理方式：$operation")
        }
    }

    private fun compileRegex(pattern: String): Regex {
        if (pattern.isEmpty()) throw IllegalArgumentException("正则表达式不能为空")
        return try {
            Regex(pattern)
        } catch (e: PatternSyntaxException) {
            throw IllegalArgumentException("正则表达式语法有误：${e.description}")
        }
    }

    private fun encodeUtf8Percent(input: String): String {
        // Android 运行时优先使用 Uri.encode；本地 JVM 单元测试环境下 android.net.Uri 为空壳，回退到标准 UTF-8 百分号编码
        val uriEncoded = runCatching { Uri.encode(input) }.getOrNull()
        if (uriEncoded != null) return uriEncoded
        return java.net.URLEncoder.encode(input, Charsets.UTF_8.name()).replace("+", "%20")
    }

    private fun decodeUtf8Percent(input: String): String {
        val uriDecoded = runCatching { Uri.decode(input) }.getOrNull()
        if (uriDecoded != null) return uriDecoded
        return try {
            java.net.URLDecoder.decode(input.replace("+", "%2B"), Charsets.UTF_8.name())
        } catch (e: IllegalArgumentException) {
            throw IllegalArgumentException("URL 解码失败：百分号编码格式不合法")
        }
    }

    private fun encodeBase64(input: String): String {
        val bytes = input.toByteArray(Charsets.UTF_8)
        val androidEncoded = runCatching { Base64.encodeToString(bytes, Base64.NO_WRAP) }.getOrNull()
        return androidEncoded ?: java.util.Base64.getEncoder().encodeToString(bytes)
    }

    private fun decodeBase64(input: String): String {
        val trimmed = input.trim()
        return try {
            val bytes = runCatching { Base64.decode(trimmed, Base64.DEFAULT) }.getOrNull()
                ?: java.util.Base64.getMimeDecoder().decode(trimmed)
            String(bytes, Charsets.UTF_8)
        } catch (e: IllegalArgumentException) {
            throw IllegalArgumentException("Base64 解码失败：输入不是有效的 Base64 字符串")
        }
    }
}
