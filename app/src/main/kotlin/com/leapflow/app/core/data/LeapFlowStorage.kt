package com.leapflow.app.core.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.leapflow.app.core.model.AppMode
import com.leapflow.app.core.model.ExecutionLog
import com.leapflow.app.core.model.SideKeyMode
import com.leapflow.app.core.model.Workflow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

private val Context.leapDataStore by preferencesDataStore(name = "leapflow_prefs")

@Serializable
data class LeapFlowBackupPayload(
    val schemaVersion: Int = 2,
    val appMode: AppMode = AppMode.MANUAL_ONLY,
    val sideKeyMode: SideKeyMode = SideKeyMode.QUICK_SHEET,
    val slot1WorkflowId: String = "",
    val slot2WorkflowId: String = "",
    val workflows: List<Workflow> = emptyList()
)

/**
 * 本地原子持久化存储：
 * - DataStore 保存运行形态与侧键响应模式/绑定指令
 * - 原子写入 JSON 文件持久化指令列表与运行日志（天然兼容导出/导入备份）
 */
class LeapFlowStorage(private val appContext: Context) {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
        classDiscriminator = "type"
    }

    private val keyAppMode = stringPreferencesKey("app_mode")
    private val keySideKeyMode = stringPreferencesKey("side_key_mode")
    private val keySlot1 = stringPreferencesKey("slot1_workflow_id")
    private val keySlot2 = stringPreferencesKey("slot2_workflow_id")

    private val workflowsFile: File get() = File(appContext.filesDir, "leapflow_workflows.json")
    private val logsFile: File get() = File(appContext.filesDir, "leapflow_logs.json")

    private val workflowsMutex = Mutex()
    private val logsMutex = Mutex()

    data class LoadedSnapshot(
        val appMode: AppMode,
        val sideKeyMode: SideKeyMode,
        val slot1WorkflowId: String,
        val slot2WorkflowId: String,
        val workflows: List<Workflow>?,
        val logs: List<ExecutionLog>?
    )

    suspend fun loadSnapshot(): LoadedSnapshot = withContext(Dispatchers.IO) {
        val prefs = appContext.leapDataStore.data.first()
        val mode = prefs[keyAppMode]?.let { raw ->
            AppMode.entries.firstOrNull { it.name == raw }
        } ?: AppMode.MANUAL_ONLY
        val sideKeyMode = prefs[keySideKeyMode]?.let { raw ->
            SideKeyMode.entries.firstOrNull { it.name == raw }
        } ?: SideKeyMode.QUICK_SHEET
        val slot1 = prefs[keySlot1] ?: "wf_transit_miniapp"
        val slot2 = prefs[keySlot2] ?: "wf_baidu_home"

        val workflows = workflowsMutex.withLock {
            if (workflowsFile.exists()) {
                runCatching {
                    val decoded = json.decodeFromString<List<Workflow>>(workflowsFile.readText())
                    val migrated = WorkflowLegacyMigration.migrate(decoded)
                    if (migrated != decoded) {
                        runCatching { atomicWrite(workflowsFile, json.encodeToString(migrated)) }
                    }
                    migrated
                }.getOrNull()
            } else {
                null
            }
        }

        val logs = logsMutex.withLock {
            if (logsFile.exists()) {
                runCatching { json.decodeFromString<List<ExecutionLog>>(logsFile.readText()) }.getOrNull()
            } else {
                null
            }
        }

        LoadedSnapshot(
            appMode = mode,
            sideKeyMode = sideKeyMode,
            slot1WorkflowId = slot1,
            slot2WorkflowId = slot2,
            workflows = workflows,
            logs = logs
        )
    }

    suspend fun savePreferences(
        mode: AppMode,
        sideKeyMode: SideKeyMode,
        slot1: String,
        slot2: String
    ) {
        appContext.leapDataStore.edit { prefs ->
            prefs[keyAppMode] = mode.name
            prefs[keySideKeyMode] = sideKeyMode.name
            prefs[keySlot1] = slot1
            prefs[keySlot2] = slot2
        }
    }

    suspend fun saveWorkflows(workflows: List<Workflow>) = withContext(Dispatchers.IO) {
        workflowsMutex.withLock {
            atomicWrite(workflowsFile, json.encodeToString(workflows))
        }
    }

    suspend fun saveLogs(logs: List<ExecutionLog>) = withContext(Dispatchers.IO) {
        logsMutex.withLock {
            atomicWrite(logsFile, json.encodeToString(logs))
        }
    }

    fun exportBackupJson(
        mode: AppMode,
        sideKeyMode: SideKeyMode,
        slot1: String,
        slot2: String,
        workflows: List<Workflow>
    ): String = json.encodeToString(
        LeapFlowBackupPayload(
            appMode = mode,
            sideKeyMode = sideKeyMode,
            slot1WorkflowId = slot1,
            slot2WorkflowId = slot2,
            workflows = workflows
        )
    )

    fun parseBackupJson(rawJson: String): Result<LeapFlowBackupPayload> = runCatching {
        val payload = json.decodeFromString<LeapFlowBackupPayload>(rawJson.trim())
        payload.copy(workflows = WorkflowLegacyMigration.migrate(payload.workflows))
    }

    private fun atomicWrite(target: File, content: String) {
        val tmp = File(target.parentFile, "${target.name}.tmp")
        tmp.writeText(content)
        if (!tmp.renameTo(target)) {
            target.writeText(content)
            tmp.delete()
        }
    }
}
