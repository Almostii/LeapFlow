package com.leapflow.app.core.data

import android.content.Context
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/**
 * 纯本地持久化键值存储（跨运行周期保留，重启不丢失）：
 * 对标 iOS 27 快捷指令本地 Storage（Store Content / Get Stored Content），
 * 所有数据仅保存在设备私有目录 leapflow_vault.json，不上传云端。
 */
object LocalVaultStore {

    private val lock = Any()
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
    }

    @Volatile
    private var cache: MutableMap<String, String>? = null

    fun put(context: Context, key: String, value: String) {
        val cleanKey = key.trim()
        if (cleanKey.isEmpty()) throw IllegalStateException("本地存储键名不能为空")
        synchronized(lock) {
            val map = ensureLoaded(context)
            map[cleanKey] = value
            persistLocked(context, map)
        }
    }

    fun get(context: Context, key: String, defaultValue: String = ""): String {
        val cleanKey = key.trim()
        if (cleanKey.isEmpty()) return defaultValue
        synchronized(lock) {
            val map = ensureLoaded(context)
            return map[cleanKey] ?: defaultValue
        }
    }

    fun remove(context: Context, key: String) {
        val cleanKey = key.trim()
        if (cleanKey.isEmpty()) return
        synchronized(lock) {
            val map = ensureLoaded(context)
            if (map.remove(cleanKey) != null) {
                persistLocked(context, map)
            }
        }
    }

    private fun ensureLoaded(context: Context): MutableMap<String, String> {
        cache?.let { return it }
        val file = File(context.applicationContext.filesDir, "leapflow_vault.json")
        val loaded = if (file.exists()) {
            runCatching {
                json.decodeFromString<Map<String, String>>(file.readText()).toMutableMap()
            }.getOrDefault(mutableMapOf())
        } else {
            mutableMapOf()
        }
        cache = loaded
        return loaded
    }

    private fun persistLocked(context: Context, map: Map<String, String>) {
        val dir = context.applicationContext.filesDir
        val target = File(dir, "leapflow_vault.json")
        val tmp = File(dir, "leapflow_vault.json.tmp")
        runCatching {
            tmp.writeText(json.encodeToString(map))
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
        }
    }
}
