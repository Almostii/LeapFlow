package com.leapflow.app.feature.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.AltRoute
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.Http
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.leapflow.app.core.data.LeapFlowStore
import com.leapflow.app.core.designsystem.components.AppIconCache
import com.leapflow.app.core.designsystem.components.AppIconImage
import com.leapflow.app.core.designsystem.components.InstalledAppMeta
import com.leapflow.app.core.designsystem.theme.LocalLeapTokens
import com.leapflow.app.core.engine.AppDeepScanner
import com.leapflow.app.core.engine.OfficialShortcutHelper
import com.leapflow.app.core.engine.OfficialShortcutProvider
import com.leapflow.app.core.engine.ScannedActivityEntry
import com.leapflow.app.core.engine.ScannedEntryKind
import com.leapflow.app.core.model.ActionStep
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

private enum class AppleActionCategory(
    val label: String,
    val icon: ImageVector
) {
    SCRIPT("脚本", Icons.Rounded.Code),
    CONTROL("控制", Icons.Rounded.Tune),
    DEVICE("设备", Icons.Rounded.Smartphone),
    LOCATION("位置", Icons.Rounded.Navigation),
    SHARE("分享", Icons.Rounded.Share)
}

private data class AppleActionTemplate(
    val id: String,
    val category: AppleActionCategory,
    val title: String,
    val description: String,
    val permissionHint: String,
    val icon: ImageVector,
    val badgeColor: Color,
    val isRecommended: Boolean = false,
    val buildSteps: () -> List<ActionStep>
)

/**
 * Apple Shortcuts 风格两级操作添加器：
 * - 一级视图：搜索栏 + 5 大通俗分类（脚本/控制/设备/位置/分享）+ 3 条入门推荐 + 本机已装 App 真实图标列表
 * - 二级钻取：选中任意 App 后，搜索栏显示 [App图标 + 名称 ×] 标签，直接列出该 App 中文可执行操作与官方快捷方式
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppleActionPickerSheet(
    onDismiss: () -> Unit,
    onAddSteps: (suggestedTitle: String, steps: List<ActionStep>) -> Unit,
    onLaunchOfficialShortcut: (OfficialShortcutProvider) -> Unit,
    onOpenDeepScanner: () -> Unit
) {
    val context = LocalContext.current
    val tokens = LocalLeapTokens.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<AppleActionCategory?>(null) }
    var selectedApp by remember { mutableStateOf<InstalledAppMeta?>(null) }
    var infoPopup by remember { mutableStateOf<Pair<String, String>?>(null) }

    val allTemplates = remember { buildAppleActionTemplates() }

    // 统一处理模板点击：「打开 App」只是应用列表的引导占位，不能当作空步骤直接添加
    val onTemplateClick: (AppleActionTemplate) -> Unit = { tpl ->
        if (tpl.id == "rec_open_app") {
            selectedCategory = null
            searchQuery = ""
            infoPopup = "选择要打开的应用" to "请在下方本机应用列表中点选目标应用，即可添加「打开该应用」或它的专属快捷操作。"
        } else {
            onAddSteps(tpl.title, tpl.buildSteps())
        }
    }

    val installedApps by produceState<List<InstalledAppMeta>?>(initialValue = null) {
        value = AppIconCache.loadInstalledApps(context)
    }

    val officialProviders by produceState<List<OfficialShortcutProvider>>(initialValue = emptyList()) {
        value = withContext(Dispatchers.IO) {
            OfficialShortcutHelper.listShortcutProviders(context)
        }
    }

    val appDrillEntries by produceState<List<ScannedActivityEntry>?>(
        initialValue = null,
        key1 = selectedApp?.packageName
    ) {
        val target = selectedApp
        if (target == null) {
            value = null
        } else {
            value = withContext(Dispatchers.IO) {
                AppDeepScanner.scanEntries(context, target.packageName)
                    .filter { it.kind != ScannedEntryKind.RAW_ACTIVITY }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = tokens.card,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 20.dp)
        ) {
            // 顶部搜索栏（选中 App 时显示 [App图标 + 名称 ×] 内联标签）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(tokens.surfaceMuted)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = tokens.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))

                    val appToken = selectedApp
                    if (appToken != null) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = tokens.card,
                            border = BorderStroke(0.6.dp, tokens.border)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                AppIconImage(
                                    packageName = appToken.packageName,
                                    fallbackLabel = appToken.appLabel,
                                    size = 18.dp,
                                    cornerRadius = 5.dp
                                )
                                Text(
                                    text = appToken.appLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = tokens.textPrimary
                                )
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "返回全部应用",
                                    tint = tokens.textMuted,
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clickable {
                                            selectedApp = null
                                            searchQuery = ""
                                        }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        if (searchQuery.isEmpty() && selectedApp == null) {
                            Text(
                                text = "搜索操作或应用",
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.textMuted
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = tokens.textPrimary),
                            cursorBrush = SolidColor(tokens.accent),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (searchQuery.isNotEmpty()) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "清除搜索",
                            tint = tokens.textMuted,
                            modifier = Modifier
                                .size(17.dp)
                                .clickable { searchQuery = "" }
                        )
                    }
                }

                Text(
                    text = "取消",
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.accent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onDismiss() }
                        .padding(horizontal = 4.dp, vertical = 6.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 5 个通俗大类胶囊（仅在一级视图展示）
            if (selectedApp == null) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(AppleActionCategory.entries) { cat ->
                        val active = selectedCategory == cat
                        Surface(
                            onClick = {
                                selectedCategory = if (active) null else cat
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = if (active) tokens.accent else tokens.surfaceMuted,
                            border = BorderStroke(
                                0.6.dp,
                                if (active) tokens.accent else tokens.border
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = cat.icon,
                                    contentDescription = cat.label,
                                    tint = if (active) Color.White else tokens.accent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = cat.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (active) Color.White else tokens.textPrimary
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            // 内容列表区
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 340.dp, max = 520.dp),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val activeApp = selectedApp
                if (activeApp != null) {
                    // ==================== 二级钻取：选中某个 App 后的中文操作列表 ====================
                    val appEntries = appDrillEntries
                    val appShortcuts = officialProviders.filter { it.packageName == activeApp.packageName }
                    val query = searchQuery.trim()
                    val filteredEntries = appEntries.orEmpty().filter { entry ->
                        !entry.launchAsApp && (query.isBlank() ||
                            entry.title.contains(query, ignoreCase = true) ||
                            entry.subtitle.contains(query, ignoreCase = true))
                    }

                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppIconImage(
                                packageName = activeApp.packageName,
                                fallbackLabel = activeApp.appLabel,
                                size = 44.dp,
                                cornerRadius = 12.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = activeApp.appLabel,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = tokens.textPrimary
                                )
                                val count = 1 + filteredEntries.size + appShortcuts.size
                                Text(
                                    text = "已就绪 $count 项纯本地直达操作",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary
                                )
                            }
                        }
                    }

                    // 第一条保底永远是「打开 <App名>」
                    if (query.isBlank() || "打开".contains(query) || activeApp.appLabel.contains(query, true)) {
                        item(key = "open_main_${activeApp.packageName}") {
                            AppActionRow(
                                packageName = activeApp.packageName,
                                appLabel = activeApp.appLabel,
                                actionTitle = "打开 ${activeApp.appLabel}",
                                onClick = {
                                    onAddSteps(
                                        "打开 ${activeApp.appLabel}",
                                        listOf(
                                            ActionStep.OpenApp(
                                                id = nextStepId(),
                                                appName = activeApp.appLabel,
                                                packageName = activeApp.packageName
                                            )
                                        )
                                    )
                                },
                                onInfoClick = {
                                    infoPopup = "打开 ${activeApp.appLabel}" to "直接启动「${activeApp.appLabel}」主界面，无需任何特殊权限。"
                                }
                            )
                        }
                    }

                    // 精选中文直达操作（扫一扫、付款码、乘车码、导航等）
                    items(filteredEntries, key = { it.id }) { entry ->
                        val cleanTitle = entry.title.removePrefix("${activeApp.appLabel} · ").trim()
                        AppActionRow(
                            packageName = activeApp.packageName,
                            appLabel = activeApp.appLabel,
                            actionTitle = cleanTitle,
                            onClick = {
                                val step = if (!entry.uri.isNullOrBlank()) {
                                    ActionStep.OpenUri(
                                        id = nextStepId(),
                                        label = entry.title,
                                        uri = entry.uri
                                    )
                                } else {
                                    ActionStep.OpenActivity(
                                        id = nextStepId(),
                                        label = entry.title,
                                        packageName = entry.packageName,
                                        activityName = entry.activityName
                                    )
                                }
                                onAddSteps(entry.title, listOf(step))
                            },
                            onInfoClick = {
                                infoPopup = cleanTitle to entry.subtitle.ifBlank { "直接跳转到「${activeApp.appLabel}」的此功能页面。" }
                            }
                        )
                    }

                    // 该 App 提供的 Android 官方快捷方式选择器
                    items(appShortcuts, key = { "${it.packageName}/${it.activityName}" }) { provider ->
                        AppActionRow(
                            packageName = activeApp.packageName,
                            appLabel = activeApp.appLabel,
                            actionTitle = "官方快捷方式 · ${provider.label}",
                            onClick = { onLaunchOfficialShortcut(provider) },
                            onInfoClick = {
                                infoPopup = provider.label to "进入「${activeApp.appLabel}」官方自带的快捷方式选择器，挑选后零延迟直达。"
                            }
                        )
                    }

                    if (appEntries == null) {
                        item {
                            Text(
                                text = "正在读取该应用的可用功能…",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textMuted,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(6.dp))
                        Surface(
                            onClick = onOpenDeepScanner,
                            shape = RoundedCornerShape(14.dp),
                            color = tokens.surfaceMuted,
                            border = BorderStroke(0.6.dp, tokens.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Explore,
                                    contentDescription = null,
                                    tint = tokens.textSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "探索更多本机入口（实验性扫描）",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = tokens.textSecondary
                                )
                            }
                        }
                    }
                } else {
                    // ==================== 一级视图：搜索结果 / 分类动作 / 推荐 + 本机应用 ====================
                    val query = searchQuery.trim()
                    val activeCat = selectedCategory

                    if (activeCat != null) {
                        val catTemplates = allTemplates.filter { tpl ->
                            tpl.category == activeCat && (query.isBlank() ||
                                tpl.title.contains(query, true) ||
                                tpl.description.contains(query, true))
                        }
                        item {
                            Text(
                                text = "${activeCat.label}操作（${catTemplates.size}）",
                                style = MaterialTheme.typography.labelLarge,
                                color = tokens.textSecondary,
                                modifier = Modifier.padding(start = 2.dp, bottom = 2.dp)
                            )
                        }
                        items(catTemplates, key = { it.id }) { tpl ->
                            TemplateActionRow(
                                template = tpl,
                                onClick = { onTemplateClick(tpl) },
                                onInfoClick = {
                                    infoPopup = tpl.title to "${tpl.description}\n\n权限说明：${tpl.permissionHint}"
                                }
                            )
                        }
                    } else if (query.isNotBlank()) {
                        // 全局搜索：同时搜本地操作 + 本机已装 App
                        val matchedApps = installedApps.orEmpty().filter {
                            it.appLabel.contains(query, true) || it.packageName.contains(query, true)
                        }
                        val matchedTemplates = allTemplates.filter {
                            it.title.contains(query, true) || it.description.contains(query, true)
                        }

                        if (matchedApps.isNotEmpty()) {
                            item {
                                Text(
                                    text = "本机应用（点进去看该应用操作）",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = tokens.textSecondary,
                                    modifier = Modifier.padding(start = 2.dp)
                                )
                            }
                            items(matchedApps.take(8), key = { "search_app_${it.packageName}" }) { app ->
                                InstalledAppRow(app = app, onClick = {
                                    selectedApp = app
                                    searchQuery = ""
                                })
                            }
                        }

                        if (matchedTemplates.isNotEmpty()) {
                            item {
                                Text(
                                    text = "本地操作",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = tokens.textSecondary,
                                    modifier = Modifier.padding(start = 2.dp, top = 4.dp)
                                )
                            }
                            items(matchedTemplates, key = { "search_tpl_${it.id}" }) { tpl ->
                                TemplateActionRow(
                                    template = tpl,
                                    onClick = { onTemplateClick(tpl) },
                                    onInfoClick = {
                                        infoPopup = tpl.title to "${tpl.description}\n\n权限说明：${tpl.permissionHint}"
                                    }
                                )
                            }
                        }

                        if (matchedApps.isEmpty() && matchedTemplates.isEmpty()) {
                            item {
                                Text(
                                    text = "没有找到与「$query」匹配的操作或应用",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textMuted,
                                    modifier = Modifier.padding(vertical = 16.dp)
                                )
                            }
                        }
                    } else {
                        // 默认首屏：3 条入门推荐操作 + 全部本机应用列表（带真实图标）
                        val recommended = allTemplates.filter { it.isRecommended }
                        items(recommended, key = { "rec_${it.id}" }) { tpl ->
                            TemplateActionRow(
                                template = tpl,
                                onClick = { onTemplateClick(tpl) },
                                onInfoClick = {
                                    infoPopup = tpl.title to "${tpl.description}\n\n权限说明：${tpl.permissionHint}"
                                }
                            )
                        }

                        item {
                            Spacer(modifier = Modifier.height(6.dp))
                            HorizontalDivider(thickness = 0.5.dp, color = tokens.border)
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "本机应用（点选 App 查看可用操作）",
                                style = MaterialTheme.typography.labelLarge,
                                color = tokens.textSecondary,
                                modifier = Modifier.padding(start = 2.dp)
                            )
                        }

                        val apps = installedApps
                        when {
                            apps == null -> item {
                                Text(
                                    text = "正在加载手机已安装的应用…",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textMuted,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            }
                            apps.isEmpty() -> item {
                                Text(
                                    text = "未读取到已安装应用列表",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textMuted
                                )
                            }
                            else -> items(apps, key = { "app_${it.packageName}" }) { app ->
                                InstalledAppRow(
                                    app = app,
                                    onClick = { selectedApp = app }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val popup = infoPopup
    if (popup != null) {
        AlertDialog(
            onDismissRequest = { infoPopup = null },
            containerColor = tokens.card,
            shape = RoundedCornerShape(22.dp),
            title = {
                Text(
                    text = popup.first,
                    style = MaterialTheme.typography.titleLarge,
                    color = tokens.textPrimary
                )
            },
            text = {
                Text(
                    text = popup.second,
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.textSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = { infoPopup = null }) {
                    Text("知道了", color = tokens.accent)
                }
            }
        )
    }
}

@Composable
private fun TemplateActionRow(
    template: AppleActionTemplate,
    onClick: () -> Unit,
    onInfoClick: () -> Unit
) {
    val tokens = LocalLeapTokens.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = tokens.surfaceMuted,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(template.badgeColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = template.icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(17.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = template.title,
                style = MaterialTheme.typography.titleMedium,
                color = tokens.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onInfoClick,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = "操作说明",
                    tint = tokens.accent.copy(alpha = 0.85f),
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

@Composable
private fun AppActionRow(
    packageName: String,
    appLabel: String,
    actionTitle: String,
    onClick: () -> Unit,
    onInfoClick: () -> Unit
) {
    val tokens = LocalLeapTokens.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = tokens.surfaceMuted,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIconImage(
                packageName = packageName,
                fallbackLabel = appLabel,
                size = 30.dp,
                cornerRadius = 8.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = actionTitle,
                style = MaterialTheme.typography.titleMedium,
                color = tokens.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onInfoClick,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = "操作说明",
                    tint = tokens.accent.copy(alpha = 0.85f),
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

@Composable
private fun InstalledAppRow(
    app: InstalledAppMeta,
    onClick: () -> Unit
) {
    val tokens = LocalLeapTokens.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = Color.Transparent,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIconImage(
                packageName = app.packageName,
                fallbackLabel = app.appLabel,
                size = 34.dp,
                cornerRadius = 9.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = app.appLabel,
                style = MaterialTheme.typography.titleMedium,
                color = tokens.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (app.isFeatured) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(tokens.accentSoft)
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "精选",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = tokens.accent
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = tokens.textMuted,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

private fun nextStepId(): String = "step_${UUID.randomUUID().toString().take(8)}"

private fun buildAppleActionTemplates(): List<AppleActionTemplate> = listOf(
    // ---- 3 条首屏推荐操作 ----
    AppleActionTemplate(
        id = "rec_open_app",
        category = AppleActionCategory.DEVICE,
        title = "打开 App",
        description = "直接启动手机上已安装的任意应用（点选下方应用图标即可添加）",
        permissionHint = "无需任何权限",
        icon = Icons.AutoMirrored.Rounded.OpenInNew,
        badgeColor = Color(0xFF007AFF),
        isRecommended = true,
        buildSteps = { emptyList() }
    ),
    AppleActionTemplate(
        id = "rec_notify",
        category = AppleActionCategory.SHARE,
        title = "发送通知",
        description = "在系统通知栏弹出一条自定义本地提醒，可携带上一步结果",
        permissionHint = "需要「通知展示权限」",
        icon = Icons.Rounded.Notifications,
        badgeColor = Color(0xFFFF3B30),
        isRecommended = true,
        buildSteps = {
            listOf(ActionStep.SendNotification(nextStepId(), "LeapFlow 提醒", "{{last_output}}"))
        }
    ),
    AppleActionTemplate(
        id = "rec_dial",
        category = AppleActionCategory.SHARE,
        title = "拨打电话",
        description = "一键调起系统拨号盘并预填指定号码",
        permissionHint = "无需任何权限",
        icon = Icons.Rounded.Phone,
        badgeColor = Color(0xFF34C759),
        isRecommended = true,
        buildSteps = {
            listOf(ActionStep.OpenUri(nextStepId(), "拨打电话", "tel:10086"))
        }
    ),

    // ---- 脚本（纯本地控制流、交互、变量与文本计算） ----
    AppleActionTemplate(
        id = "script_ask",
        category = AppleActionCategory.SCRIPT,
        title = "询问输入",
        description = "运行时弹出输入框，让用户输入目的地、数字或关键词供下一步使用",
        permissionHint = "无需任何权限",
        icon = Icons.Rounded.TextFields,
        badgeColor = Color(0xFF5856D6),
        buildSteps = {
            listOf(ActionStep.PromptInput(nextStepId(), "请输入内容", "例如目的地或关键词", "input"))
        }
    ),
    AppleActionTemplate(
        id = "script_menu",
        category = AppleActionCategory.SCRIPT,
        title = "从菜单中选择",
        description = "弹出多个预设选项供单选，选中内容供后续步骤使用",
        permissionHint = "无需任何权限",
        icon = Icons.AutoMirrored.Rounded.List,
        badgeColor = Color(0xFF5856D6),
        buildSteps = {
            listOf(ActionStep.ChooseOption(nextStepId(), "请选择一项", "故宫,天安门,北京南站", "choice"))
        }
    ),
    AppleActionTemplate(
        id = "script_if",
        category = AppleActionCategory.SCRIPT,
        title = "如果 / 否则（条件判断）",
        description = "根据上一步结果、电量或文本是否包含关键词决定走哪条分支（自动成对插入）",
        permissionHint = "无需任何权限",
        icon = Icons.AutoMirrored.Rounded.AltRoute,
        badgeColor = Color(0xFF636366),
        buildSteps = {
            listOf(
                ActionStep.IfStart(nextStepId(), "{{last_output}}", "CONTAINS", ""),
                ActionStep.ElseBranch(nextStepId()),
                ActionStep.EndIf(nextStepId())
            )
        }
    ),
    AppleActionTemplate(
        id = "script_repeat",
        category = AppleActionCategory.SCRIPT,
        title = "重复循环",
        description = "按指定次数重复执行中间步骤（自动成对插入结束标记）",
        permissionHint = "无需任何权限",
        icon = Icons.Rounded.Repeat,
        badgeColor = Color(0xFF636366),
        buildSteps = {
            listOf(
                ActionStep.RepeatStart(nextStepId(), "3", "loop_index"),
                ActionStep.EndRepeat(nextStepId())
            )
        }
    ),
    AppleActionTemplate(
        id = "script_wait",
        category = AppleActionCategory.SCRIPT,
        title = "等待",
        description = "暂停指定秒数后再继续执行下一步",
        permissionHint = "无需任何权限",
        icon = Icons.Rounded.HourglassBottom,
        badgeColor = Color(0xFF8E8E93),
        buildSteps = {
            listOf(ActionStep.Delay(nextStepId(), 1000L))
        }
    ),
    AppleActionTemplate(
        id = "script_text",
        category = AppleActionCategory.SCRIPT,
        title = "文本处理与正则提取",
        description = "本地离线执行去空格、替换、正则提取、URL/Base64 编解码或统计字数",
        permissionHint = "无需任何权限",
        icon = Icons.Rounded.TextFields,
        badgeColor = Color(0xFFFF9500),
        buildSteps = {
            listOf(ActionStep.TextTransform(nextStepId(), "{{last_output}}", "TRIM", "", "", "text_out"))
        }
    ),
    AppleActionTemplate(
        id = "script_math",
        category = AppleActionCategory.SCRIPT,
        title = "数学计算",
        description = "本地高精度四则运算与函数求值（如折扣计算、平方根）",
        permissionHint = "无需任何权限",
        icon = Icons.Rounded.Calculate,
        badgeColor = Color(0xFF34C759),
        buildSteps = {
            listOf(ActionStep.MathEval(nextStepId(), "({{input}} * 0.85)", "calc"))
        }
    ),
    AppleActionTemplate(
        id = "script_store",
        category = AppleActionCategory.SCRIPT,
        title = "保存到本地存储",
        description = "把文本或数值永久保存在手机本地，下次运行或重启后仍可读取",
        permissionHint = "无需任何权限",
        icon = Icons.Rounded.Save,
        badgeColor = Color(0xFF5856D6),
        buildSteps = {
            listOf(ActionStep.StoreValue(nextStepId(), "note", "{{last_output}}"))
        }
    ),
    AppleActionTemplate(
        id = "script_read",
        category = AppleActionCategory.SCRIPT,
        title = "读取本地存储",
        description = "读取此前保存在手机本地的键值数据",
        permissionHint = "无需任何权限",
        icon = Icons.Rounded.Save,
        badgeColor = Color(0xFF5856D6),
        buildSteps = {
            listOf(ActionStep.ReadValue(nextStepId(), "note", "", "stored"))
        }
    ),
    AppleActionTemplate(
        id = "script_run_sub",
        category = AppleActionCategory.SCRIPT,
        title = "运行另一条快捷指令",
        description = "串联调用已有的快捷指令，像积木一样复用流程",
        permissionHint = "无需任何权限",
        icon = Icons.Rounded.Bolt,
        badgeColor = Color(0xFF007AFF),
        buildSteps = {
            val first = LeapFlowStore.workflows.value.firstOrNull()
            listOf(ActionStep.RunWorkflow(nextStepId(), first?.id ?: "", first?.name ?: "选择指令"))
        }
    ),
    AppleActionTemplate(
        id = "script_stop",
        category = AppleActionCategory.SCRIPT,
        title = "停止此快捷指令",
        description = "立即中止当前指令的后续步骤",
        permissionHint = "无需任何权限",
        icon = Icons.Rounded.StopCircle,
        badgeColor = Color(0xFF8E8E93),
        buildSteps = {
            listOf(ActionStep.StopWorkflow(nextStepId(), "已结束指令"))
        }
    ),

    // ---- 控制（亮度、音量、勿扰、铃声、手电筒、音乐、面板） ----
    AppleActionTemplate(
        id = "ctrl_brightness",
        category = AppleActionCategory.CONTROL,
        title = "设定屏幕亮度",
        description = "将屏幕亮度调到指定百分比（适合刷乘车码前自动提亮）",
        permissionHint = "需要「修改系统设置」权限",
        icon = Icons.Rounded.Brightness6,
        badgeColor = Color(0xFFFF9500),
        buildSteps = { listOf(ActionStep.SetBrightness(nextStepId(), 85)) }
    ),
    AppleActionTemplate(
        id = "ctrl_volume",
        category = AppleActionCategory.CONTROL,
        title = "设定音量",
        description = "调节媒体、铃声或闹钟音量百分比",
        permissionHint = "无需特殊权限",
        icon = Icons.AutoMirrored.Rounded.VolumeUp,
        badgeColor = Color(0xFFAF52DE),
        buildSteps = { listOf(ActionStep.SetVolume(nextStepId(), "媒体", 50)) }
    ),
    AppleActionTemplate(
        id = "ctrl_dnd",
        category = AppleActionCategory.CONTROL,
        title = "开关勿扰模式",
        description = "一键开启或关闭系统勿扰 / 专注模式",
        permissionHint = "需要「勿扰模式控制权」",
        icon = Icons.Rounded.DoNotDisturbOn,
        badgeColor = Color(0xFF5856D6),
        buildSteps = { listOf(ActionStep.SetDnd(nextStepId(), true)) }
    ),
    AppleActionTemplate(
        id = "ctrl_ringer",
        category = AppleActionCategory.CONTROL,
        title = "切换铃声 / 静音 / 震动",
        description = "一键将手机切换为静音、震动或正常响铃",
        permissionHint = "切静音需「勿扰模式控制权」",
        icon = Icons.AutoMirrored.Rounded.VolumeUp,
        badgeColor = Color(0xFFFF3B30),
        buildSteps = { listOf(ActionStep.SetRingerMode(nextStepId(), "SILENT")) }
    ),
    AppleActionTemplate(
        id = "ctrl_flashlight",
        category = AppleActionCategory.CONTROL,
        title = "手电筒开关",
        description = "自动在打开与关闭后置闪光灯之间切换",
        permissionHint = "无需任何权限",
        icon = Icons.Rounded.FlashlightOn,
        badgeColor = Color(0xFFFF9500),
        buildSteps = { listOf(ActionStep.ToggleFlashlight(nextStepId())) }
    ),
    AppleActionTemplate(
        id = "ctrl_media",
        category = AppleActionCategory.CONTROL,
        title = "音乐播放控制",
        description = "盲操控制当前正在播放的音乐（播放/暂停/上下曲）",
        permissionHint = "无需任何权限",
        icon = Icons.Rounded.MusicNote,
        badgeColor = Color(0xFFFF2D55),
        buildSteps = { listOf(ActionStep.MediaControl(nextStepId(), "PLAY_PAUSE")) }
    ),
    AppleActionTemplate(
        id = "ctrl_display",
        category = AppleActionCategory.CONTROL,
        title = "自动亮度与屏幕旋转",
        description = "切换自动旋转、开启自动亮度或锁定竖屏/横屏",
        permissionHint = "需要「修改系统设置」权限",
        icon = Icons.Rounded.ScreenRotation,
        badgeColor = Color(0xFF32ADE6),
        buildSteps = { listOf(ActionStep.DisplayControl(nextStepId(), "AUTO_ROTATE_TOGGLE")) }
    ),
    AppleActionTemplate(
        id = "ctrl_panel_net",
        category = AppleActionCategory.CONTROL,
        title = "弹出快捷网络面板",
        description = "在屏幕底部呼出系统原生 Wi-Fi 与流量开关面板",
        permissionHint = "无需任何权限",
        icon = Icons.Rounded.Tune,
        badgeColor = Color(0xFF007AFF),
        buildSteps = {
            listOf(ActionStep.OpenUri(nextStepId(), "快捷网络面板", "android.settings.panel.action.INTERNET_CONNECTIVITY"))
        }
    ),
    AppleActionTemplate(
        id = "ctrl_panel_vol",
        category = AppleActionCategory.CONTROL,
        title = "弹出快捷音量面板",
        description = "在屏幕底部呼出系统原生音量调节面板",
        permissionHint = "无需任何权限",
        icon = Icons.AutoMirrored.Rounded.VolumeUp,
        badgeColor = Color(0xFF007AFF),
        buildSteps = {
            listOf(ActionStep.OpenUri(nextStepId(), "快捷音量面板", "android.settings.panel.action.VOLUME"))
        }
    ),

    // ---- 设备（闹钟、倒计时、电量状态、震动、朗读、系统动作） ----
    AppleActionTemplate(
        id = "dev_timer",
        category = AppleActionCategory.DEVICE,
        title = "开启倒计时",
        description = "一键调起系统时钟开始倒计时（默认 5 分钟，可点蓝胶囊修改）",
        permissionHint = "无需任何权限",
        icon = Icons.Rounded.Alarm,
        badgeColor = Color(0xFFFF9500),
        buildSteps = { listOf(ActionStep.SetAlarmTimer(nextStepId(), "TIMER", 300, 0, "LeapFlow 倒计时")) }
    ),
    AppleActionTemplate(
        id = "dev_alarm",
        category = AppleActionCategory.DEVICE,
        title = "设定闹钟",
        description = "一键调起系统时钟创建指定时间的闹钟",
        permissionHint = "无需任何权限",
        icon = Icons.Rounded.Alarm,
        badgeColor = Color(0xFFFF9500),
        buildSteps = { listOf(ActionStep.SetAlarmTimer(nextStepId(), "ALARM", 7, 30, "LeapFlow 闹钟")) }
    ),
    AppleActionTemplate(
        id = "dev_info",
        category = AppleActionCategory.DEVICE,
        title = "获取设备状态（电量/时间/剪贴板）",
        description = "读取当前电量、是否充电、日期时间或剪贴板文本供后续步骤判断",
        permissionHint = "读取当前前台应用需无障碍，其余零权限",
        icon = Icons.Rounded.Smartphone,
        badgeColor = Color(0xFF636366),
        buildSteps = { listOf(ActionStep.GetDeviceInfo(nextStepId(), "BATTERY_LEVEL", "battery")) }
    ),
    AppleActionTemplate(
        id = "dev_speak",
        category = AppleActionCategory.DEVICE,
        title = "离线语音朗读",
        description = "使用手机本地语音引擎大声朗读文本或上一步结果",
        permissionHint = "无需任何权限",
        icon = Icons.Rounded.RecordVoiceOver,
        badgeColor = Color(0xFF30B0C7),
        buildSteps = { listOf(ActionStep.SpeakText(nextStepId(), "{{last_output}}")) }
    ),
    AppleActionTemplate(
        id = "dev_vibrate",
        category = AppleActionCategory.DEVICE,
        title = "机身震动反馈",
        description = "让手机震动一下提示操作完成",
        permissionHint = "无需任何权限",
        icon = Icons.Rounded.Vibration,
        badgeColor = Color(0xFF8E8E93),
        buildSteps = { listOf(ActionStep.Vibrate(nextStepId(), 60L)) }
    ),
    AppleActionTemplate(
        id = "dev_screenshot",
        category = AppleActionCategory.DEVICE,
        title = "一键截屏",
        description = "立即截取当前屏幕画面",
        permissionHint = "需要开启「无障碍自动化服务」",
        icon = Icons.Rounded.TouchApp,
        badgeColor = Color(0xFF007AFF),
        buildSteps = { listOf(ActionStep.UiGlobalAction(nextStepId(), "TAKE_SCREENSHOT")) }
    ),
    AppleActionTemplate(
        id = "dev_lock",
        category = AppleActionCategory.DEVICE,
        title = "一键锁屏",
        description = "立即熄灭屏幕并锁定手机",
        permissionHint = "需要开启「无障碍自动化服务」",
        icon = Icons.Rounded.TouchApp,
        badgeColor = Color(0xFF007AFF),
        buildSteps = { listOf(ActionStep.UiGlobalAction(nextStepId(), "LOCK_SCREEN")) }
    ),
    AppleActionTemplate(
        id = "dev_split",
        category = AppleActionCategory.DEVICE,
        title = "切换分屏模式",
        description = "将当前应用切入系统分屏",
        permissionHint = "需要开启「无障碍自动化服务」",
        icon = Icons.Rounded.TouchApp,
        badgeColor = Color(0xFF007AFF),
        buildSteps = { listOf(ActionStep.UiGlobalAction(nextStepId(), "SPLIT_SCREEN")) }
    ),
    AppleActionTemplate(
        id = "dev_click",
        category = AppleActionCategory.DEVICE,
        title = "等待并点击屏幕文字",
        description = "针对无深链的页面，等待指定文字出现后自动点击",
        permissionHint = "需要开启「无障碍自动化服务」",
        icon = Icons.Rounded.TouchApp,
        badgeColor = Color(0xFF007AFF),
        buildSteps = { listOf(ActionStep.UiWaitAndClick(nextStepId(), "羊城通", 4500L)) }
    ),

    // ---- 位置（地图导航） ----
    AppleActionTemplate(
        id = "loc_baidu_dir",
        category = AppleActionCategory.LOCATION,
        title = "百度地图 · 驾车路线规划",
        description = "从当前位置直接规划到指定终点的驾车路线（点蓝胶囊可直接改目的地）",
        permissionHint = "需已安装百度地图，零额外权限",
        icon = Icons.Rounded.Navigation,
        badgeColor = Color(0xFF007AFF),
        buildSteps = {
            listOf(
                ActionStep.OpenUri(
                    nextStepId(),
                    "百度地图驾车导航",
                    "baidumap://map/direction?origin=我的位置&destination=故宫&mode=driving&coord_type=bd09ll&src=andr.leapflow.app"
                )
            )
        }
    ),
    AppleActionTemplate(
        id = "loc_baidu_navi",
        category = AppleActionCategory.LOCATION,
        title = "百度地图 · 直接开始导航",
        description = "按关键词直接开启百度地图驾车导航",
        permissionHint = "需已安装百度地图，零额外权限",
        icon = Icons.Rounded.Navigation,
        badgeColor = Color(0xFF007AFF),
        buildSteps = {
            listOf(
                ActionStep.OpenUri(
                    nextStepId(),
                    "百度地图直接导航",
                    "baidumap://map/navi?query=故宫&coord_type=bd09ll&src=andr.leapflow.app"
                )
            )
        }
    ),
    AppleActionTemplate(
        id = "loc_amap_navi",
        category = AppleActionCategory.LOCATION,
        title = "高德地图 · 关键词导航",
        description = "按关键词一键拉起高德地图导航",
        permissionHint = "需已安装高德地图，零额外权限",
        icon = Icons.Rounded.Navigation,
        badgeColor = Color(0xFF0A84FF),
        buildSteps = {
            listOf(
                ActionStep.OpenUri(
                    nextStepId(),
                    "高德地图导航",
                    "androidamap://keywordNavi?sourceApplication=LeapFlow&keyword=故宫&style=2"
                )
            )
        }
    ),

    // ---- 分享（剪贴板、分享、通知、网页、HTTP） ----
    AppleActionTemplate(
        id = "share_sys",
        category = AppleActionCategory.SHARE,
        title = "调用系统分享",
        description = "将文本或上一步结果通过系统分享面板发给微信、备忘录等应用",
        permissionHint = "无需任何权限",
        icon = Icons.Rounded.Share,
        badgeColor = Color(0xFF007AFF),
        buildSteps = { listOf(ActionStep.SystemShare(nextStepId(), "{{last_output}}")) }
    ),
    AppleActionTemplate(
        id = "share_clip",
        category = AppleActionCategory.SHARE,
        title = "拷贝到剪贴板",
        description = "将指定文本或上一步结果复制到系统剪贴板",
        permissionHint = "无需任何权限",
        icon = Icons.Rounded.ContentPaste,
        badgeColor = Color(0xFF34C759),
        buildSteps = { listOf(ActionStep.WriteClipboard(nextStepId(), "{{last_output}}")) }
    ),
    AppleActionTemplate(
        id = "share_toast",
        category = AppleActionCategory.SHARE,
        title = "弹窗显示结果",
        description = "在屏幕下方弹出提示显示自定义文字或上一步结果",
        permissionHint = "无需任何权限",
        icon = Icons.Rounded.Info,
        badgeColor = Color(0xFF007AFF),
        buildSteps = { listOf(ActionStep.ShowMessage(nextStepId(), "执行结果", "{{last_output}}")) }
    ),
    AppleActionTemplate(
        id = "share_web",
        category = AppleActionCategory.SHARE,
        title = "打开网页",
        description = "使用默认浏览器打开指定网址",
        permissionHint = "无需任何权限",
        icon = Icons.Rounded.Public,
        badgeColor = Color(0xFF0A84FF),
        buildSteps = { listOf(ActionStep.OpenUri(nextStepId(), "打开网页", "https://www.baidu.com")) }
    ),
    AppleActionTemplate(
        id = "share_http",
        category = AppleActionCategory.SHARE,
        title = "发送 HTTP 网络请求",
        description = "调用 Webhook 或本地局域网接口并按 JSONPath 提取结果",
        permissionHint = "联网即可（局域网接口需允许本地网络）",
        icon = Icons.Rounded.Http,
        badgeColor = Color(0xFF007AFF),
        buildSteps = {
            listOf(
                ActionStep.HttpRequest(
                    nextStepId(),
                    "HTTP 请求",
                    "GET",
                    "https://httpbin.org/json",
                    "",
                    "slideshow.title",
                    "result"
                )
            )
        }
    )
)
