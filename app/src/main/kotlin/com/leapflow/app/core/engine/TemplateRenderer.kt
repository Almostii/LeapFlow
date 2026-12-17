package com.leapflow.app.core.engine

import android.content.ClipboardManager
import android.content.Context
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 轻量变量模板替换与 JSONPath 提取工具。
 * 支持 {{clipboard}}、{{time}}、{{date}}、{{last_output}} 及任意步骤写入的 {{varName}}。
 */
object TemplateRenderer {

    private val placeholderRegex = Regex("\\{\\{\\s*([a-zA-Z0-9_.-]+)\\s*\\}\\}")

    fun render(
        template: String,
        context: Context,
        variables: Map<String, String>
    ): String {
        if (!template.contains("{{")) return template
        return placeholderRegex.replace(template) { match ->
            val key = match.groupValues[1]
            when (key) {
                "clipboard" -> readClipboard(context)
                "time" -> SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
                "date" -> SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
                else -> variables[key] ?: variables[key.removePrefix("var.")] ?: ""
            }
        }
    }

    private fun readClipboard(context: Context): String = runCatching {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
    }.getOrDefault("")
}

object JsonPathExtractor {

    private val json = Json { ignoreUnknownKeys = true }
    private val segmentRegex = Regex("^([^\\[]+)(?:\\[(\\d+)\\])?$")

    fun extract(rawJson: String, path: String): String {
        val trimmedPath = path.trim()
        if (trimmedPath.isEmpty()) return rawJson
        return runCatching {
            var current: JsonElement = json.parseToJsonElement(rawJson)
            for (token in trimmedPath.split('.').filter { it.isNotBlank() }) {
                val match = segmentRegex.matchEntire(token) ?: return rawJson
                val field = match.groupValues[1]
                val arrayIndex = match.groupValues[2].toIntOrNull()
                current = (current as? JsonObject)?.get(field) ?: return rawJson
                if (arrayIndex != null) {
                    current = (current as? JsonArray)?.getOrNull(arrayIndex) ?: return rawJson
                }
            }
            when (current) {
                is JsonPrimitive -> current.content
                else -> current.toString()
            }
        }.getOrDefault(rawJson)
    }
}
