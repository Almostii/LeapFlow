package com.leapflow.app.feature.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.leapflow.app.BuildConfig
import com.leapflow.app.core.data.LeapFlowStore
import com.leapflow.app.core.designsystem.components.AppIconImage
import com.leapflow.app.core.designsystem.components.LightCard
import com.leapflow.app.core.designsystem.components.SectionHeader
import com.leapflow.app.core.designsystem.theme.LocalLeapTokens
import com.leapflow.app.core.engine.ExternalIntentLauncher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

private data class ThirdPartyCredit(
    val name: String,
    val license: String,
    val usage: String
)

private val openSourceCredits = listOf(
    ThirdPartyCredit(
        name = "Key Mapper (keymapperorg/KeyMapper)",
        license = "GPL-3.0",
        usage = "官方快捷方式 ACTION_CREATE_SHORTCUT 发现、Android 14+ PendingIntent 后台拉起与媒体/显示控制模式"
    ),
    ThirdPartyCredit(
        name = "HTTP Shortcuts (Waboodoo/HTTP-Shortcuts)",
        license = "MIT",
        usage = "挂起式运行时交互对话框桥接架构（弹窗输入与单选菜单）"
    ),
    ThirdPartyCredit(
        name = "Shortcuts (AVMLOVER/Shortcuts)",
        license = "GPL-3.0",
        usage = "有界 BigDecimal 递归下降数学表达式求值器与纯本地文本编解码/键值存储模式"
    ),
    ThirdPartyCredit(
        name = "vFlow (ChaoMixian/vFlow)",
        license = "GPL-2.0+",
        usage = "配对块状流程控制导航（如果/否则/循环）、子指令复用与设备状态读取模式"
    ),
    ThirdPartyCredit(
        name = "AIKey Plus (jumaoli/aikey-plus-lsp)",
        license = "MIT",
        usage = "澎湃 OS 实测国内常用应用深链参数集"
    )
)

/**
 * 纯手动触发版本检查器（严格遵循零后台静默联网原则）：
 * 对接 https://github.com/Almostii/LeapFlow Releases 最新正式版接口。
 */
private object AppUpdateChecker {
    const val GITHUB_REPO_SLUG = "Almostii/LeapFlow"
    const val GITHUB_REPO_URL = "https://github.com/$GITHUB_REPO_SLUG"
    const val GITHUB_RELEASES_URL = "$GITHUB_REPO_URL/releases"
    const val GITHUB_ISSUES_URL = "$GITHUB_REPO_URL/issues"

    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }
    private val json = Json { ignoreUnknownKeys = true }

    data class CheckOutcome(
        val title: String,
        val detail: String,
        val downloadUrl: String? = null
    )

    suspend fun checkLatest(): CheckOutcome {
        val current = "v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})"
        return withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url("https://api.github.com/repos/$GITHUB_REPO_SLUG/releases/latest")
                    .header("Accept", "application/vnd.github+json")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (resp.code == 404) {
                        return@runCatching CheckOutcome(
                            title = "当前已是最新版本",
                            detail = "已安装版本：$current\n开源仓库（$GITHUB_REPO_SLUG）暂未发布更高版本 Release。"
                        )
                    }
                    if (!resp.isSuccessful) {
                        return@runCatching CheckOutcome(
                            title = "暂时无法获取远端版本",
                            detail = "当前版本：$current\n远端返回状态：HTTP ${resp.code}"
                        )
                    }
                    val obj = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                    val latestTag = obj["tag_name"]?.jsonPrimitive?.content.orEmpty().trim().removePrefix("v")
                    val htmlUrl = obj["html_url"]?.jsonPrimitive?.content.orEmpty().ifBlank { GITHUB_RELEASES_URL }
                    val notes = obj["body"]?.jsonPrimitive?.content.orEmpty().trim().take(360)
                    if (latestTag.isBlank() || !isNewerSemanticVersion(latestTag, BuildConfig.VERSION_NAME)) {
                        CheckOutcome(
                            title = "当前已是最新版本",
                            detail = "已安装版本：$current，无需更新。"
                        )
                    } else {
                        CheckOutcome(
                            title = "发现新版本 v$latestTag",
                            detail = "当前版本：$current\n\n更新说明：\n${notes.ifBlank { "可前往 GitHub Releases 查看并下载最新安装包。" }}",
                            downloadUrl = htmlUrl
                        )
                    }
                }
            }.getOrElse { err ->
                CheckOutcome(
                    title = "版本检查失败",
                    detail = "当前版本：$current\n网络异常：${err.message ?: "无法连接 GitHub Releases"}"
                )
            }
        }
    }

    private fun isNewerSemanticVersion(remote: String, local: String): Boolean {
        val rParts = remote.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
        val lParts = local.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(rParts.size, lParts.size)
        for (i in 0 until maxLen) {
            val rv = rParts.getOrElse(i) { 0 }
            val lv = lParts.getOrElse(i) { 0 }
            if (rv != lv) return rv > lv
        }
        return false
    }
}

@Composable
fun SettingsScreen(
    logCount: Int,
    onClearLogs: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tokens = LocalLeapTokens.current
    val scope = rememberCoroutineScope()

    var checkingUpdate by remember { mutableStateOf(false) }
    var updateDialog by remember { mutableStateOf<AppUpdateChecker.CheckOutcome?>(null) }
    var showImportDialog by remember { mutableStateOf(false) }
    var importJsonText by remember { mutableStateOf("") }
    var showCreditsExpanded by remember { mutableStateOf(false) }

    BackHandler(onBack = onBack)

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        // 顶栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "返回",
                    tint = tokens.textPrimary
                )
            }
            Text(
                text = "设置与关于",
                style = MaterialTheme.typography.titleLarge,
                color = tokens.textPrimary
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 44.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. 软件信息与版本检查卡
            item {
                LightCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            AppIconImage(
                                packageName = context.packageName,
                                fallbackLabel = "L",
                                size = 54.dp,
                                cornerRadius = 14.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "LeapFlow · 捷跃",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = tokens.textPrimary
                                    )
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(tokens.accentSoft)
                                            .padding(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "v${BuildConfig.VERSION_NAME}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = tokens.accent
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = "Build ${BuildConfig.VERSION_CODE} · 纯本地双形态快捷指令与侧键中枢",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary
                                )
                            }
                        }

                        HorizontalDivider(thickness = 0.5.dp, color = tokens.border)

                        Surface(
                            onClick = {
                                if (!checkingUpdate) {
                                    checkingUpdate = true
                                    scope.launch {
                                        updateDialog = AppUpdateChecker.checkLatest()
                                        checkingUpdate = false
                                    }
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = tokens.surfaceMuted,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SystemUpdate,
                                    contentDescription = null,
                                    tint = tokens.accent,
                                    modifier = Modifier.size(19.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "检查版本更新",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = tokens.textPrimary
                                    )
                                    Text(
                                        text = "仅手动点击时检测，绝不后台静默联网",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tokens.textSecondary
                                    )
                                }
                                if (checkingUpdate) {
                                    CircularProgressIndicator(
                                        color = tokens.accent,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = tokens.textMuted
                                    )
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            SettingsActionRow(
                                icon = Icons.Rounded.Public,
                                iconTint = tokens.accent,
                                title = "GitHub 开源仓库",
                                subtitle = AppUpdateChecker.GITHUB_REPO_SLUG,
                                trailingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                                onClick = { openExternalUrl(context, AppUpdateChecker.GITHUB_REPO_URL) }
                            )
                            HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                            SettingsActionRow(
                                icon = Icons.Rounded.BugReport,
                                iconTint = tokens.textPrimary,
                                title = "问题反馈与建议",
                                subtitle = "前往 GitHub Issues 提交 Bug 或新动作建议",
                                trailingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                                onClick = { openExternalUrl(context, AppUpdateChecker.GITHUB_ISSUES_URL) }
                            )
                        }
                    }
                }
            }

            // 2. 数据备份与记录维护
            item {
                SectionHeader(
                    title = "数据与记录管理",
                    subtitle = "所有配置均本地原子落盘，支持离线导出与迁移"
                )
            }

            item {
                LightCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        SettingsActionRow(
                            icon = Icons.Rounded.ContentCopy,
                            iconTint = tokens.accent,
                            title = "复制 JSON 备份到剪贴板",
                            subtitle = "导出全部快捷指令、自动化规则与侧键偏好",
                            onClick = {
                                val json = LeapFlowStore.exportBackupJson(context)
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("LeapFlow Backup", json))
                                LeapFlowStore.showBanner("已复制 JSON 备份到剪贴板")
                            }
                        )
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = tokens.border,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                        SettingsActionRow(
                            icon = Icons.Rounded.FileUpload,
                            iconTint = tokens.textPrimary,
                            title = "从 JSON 恢复备份",
                            subtitle = "粘贴此前导出的 JSON 备份一键还原",
                            onClick = {
                                importJsonText = ""
                                showImportDialog = true
                            }
                        )
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = tokens.border,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                        SettingsActionRow(
                            icon = Icons.Rounded.DeleteSweep,
                            iconTint = if (logCount > 0) tokens.danger else tokens.textMuted,
                            title = "清空最近执行日志",
                            subtitle = if (logCount > 0) "当前共记录 $logCount 条执行历史" else "当前暂无历史日志",
                            onClick = {
                                if (logCount > 0) onClearLogs()
                            }
                        )
                    }
                }
            }

            // 3. 隐私与免责声明
            item {
                SectionHeader(
                    title = "隐私与免责声明",
                    subtitle = "透明权限边界 · 100% 本地数据主权"
                )
            }

            item {
                LightCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PrivacyTip,
                                contentDescription = null,
                                tint = tokens.success,
                                modifier = Modifier.size(19.dp)
                            )
                            Text(
                                text = "纯本地零遥测隐私承诺",
                                style = MaterialTheme.typography.titleMedium,
                                color = tokens.textPrimary
                            )
                        }
                        Text(
                            text = "LeapFlow 不设账号体系、不含任何广告或统计埋点 SDK。你的快捷指令、剪贴板读取内容、通知匹配文本以及本地持久化键值（LocalVault）100% 仅保存在本机应用私有目录，并已从系统未加密云备份中排除。应用仅在你主动执行含「HTTP 网络请求」的指令或手动点击「检查版本更新」时发起对应网络通信。",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary
                        )

                        HorizontalDivider(thickness = 0.5.dp, color = tokens.border)

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Gavel,
                                contentDescription = null,
                                tint = tokens.warning,
                                modifier = Modifier.size(19.dp)
                            )
                            Text(
                                text = "使用规范与免责声明",
                                style = MaterialTheme.typography.titleMedium,
                                color = tokens.textPrimary
                            )
                        }
                        Text(
                            text = "本软件提供的无障碍自动化、系统参数调节与第三方应用深链跳转均基于 Android 系统公开能力，所有动作均由用户自主编排或授权触发。请勿将自动化功能用于违反法律法规或破坏第三方服务条款的用途；因自定义动作流配置不当所产生的操作后果由使用者自行承担。",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary
                        )
                    }
                }
            }

            // 4. 开源协议与第三方致谢
            item {
                SectionHeader(
                    title = "开源许可与致谢",
                    subtitle = "基于 GPL-3.0 协议开源"
                )
            }

            item {
                LightCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Code,
                                contentDescription = null,
                                tint = tokens.accent,
                                modifier = Modifier.size(19.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "GNU General Public License v3.0",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = tokens.textPrimary
                                )
                                Text(
                                    text = "允许自由研究、修改与分发衍生版本，衍生作品须保持相同开源协议",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary
                                )
                            }
                        }

                        HorizontalDivider(thickness = 0.5.dp, color = tokens.border)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { showCreditsExpanded = !showCreditsExpanded }
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "第三方开源项目致谢（${openSourceCredits.size}）",
                                style = MaterialTheme.typography.titleMedium,
                                color = tokens.textPrimary
                            )
                            Icon(
                                imageVector = if (showCreditsExpanded) {
                                    Icons.Rounded.KeyboardArrowDown
                                } else {
                                    Icons.Rounded.ChevronRight
                                },
                                contentDescription = null,
                                tint = tokens.textMuted
                            )
                        }

                        AnimatedVisibility(visible = showCreditsExpanded) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                openSourceCredits.forEach { credit ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(tokens.surfaceMuted)
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = credit.name,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                color = tokens.textPrimary
                                            )
                                            Text(
                                                text = credit.license,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = tokens.accent
                                            )
                                        }
                                        Text(
                                            text = credit.usage,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = tokens.textSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val outcome = updateDialog
    if (outcome != null) {
        AlertDialog(
            onDismissRequest = { updateDialog = null },
            containerColor = tokens.card,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = outcome.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = tokens.textPrimary
                )
            },
            text = {
                Text(
                    text = outcome.detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.textSecondary
                )
            },
            confirmButton = {
                val targetUrl = outcome.downloadUrl
                if (!targetUrl.isNullOrBlank()) {
                    TextButton(
                        onClick = {
                            updateDialog = null
                            openExternalUrl(context, targetUrl)
                        }
                    ) {
                        Text("前往下载", color = tokens.accent, fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    TextButton(onClick = { updateDialog = null }) {
                        Text("知道了", color = tokens.accent)
                    }
                }
            },
            dismissButton = if (!outcome.downloadUrl.isNullOrBlank()) {
                {
                    TextButton(onClick = { updateDialog = null }) {
                        Text("稍后", color = tokens.textSecondary)
                    }
                }
            } else null
        )
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            containerColor = tokens.card,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = "导入 LeapFlow JSON 备份",
                    style = MaterialTheme.typography.titleLarge,
                    color = tokens.textPrimary
                )
            },
            text = {
                OutlinedTextField(
                    value = importJsonText,
                    onValueChange = { importJsonText = it },
                    placeholder = { Text("在此粘贴导出的 JSON 内容") },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        LeapFlowStore.importBackupJson(context, importJsonText)
                        showImportDialog = false
                    }
                ) {
                    Text("确认恢复", color = tokens.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) {
                    Text("取消", color = tokens.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    trailingIcon: ImageVector = Icons.Rounded.ChevronRight,
    onClick: () -> Unit
) {
    val tokens = LocalLeapTokens.current
    Surface(
        onClick = onClick,
        color = Color.Transparent,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(iconTint.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.textPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary
                )
            }
            Icon(
                imageVector = trailingIcon,
                contentDescription = null,
                tint = tokens.textMuted,
                modifier = Modifier.size(if (trailingIcon == Icons.Rounded.ChevronRight) 20.dp else 16.dp)
            )
        }
    }
}

private fun openExternalUrl(context: Context, url: String) {
    runCatching {
        val intent = ExternalIntentLauncher.buildUriIntent(context, url)
        ExternalIntentLauncher.launch(context, intent)
    }.onFailure {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText("LeapFlow URL", url))
        LeapFlowStore.showBanner("已复制链接到剪贴板：$url")
    }
}
