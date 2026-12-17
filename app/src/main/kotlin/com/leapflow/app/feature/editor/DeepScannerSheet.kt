package com.leapflow.app.feature.editor

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.leapflow.app.core.designsystem.theme.LocalLeapTokens
import com.leapflow.app.core.engine.AppDeepScanner
import com.leapflow.app.core.engine.ScannedActivityEntry
import com.leapflow.app.core.engine.ScannedAppItem
import com.leapflow.app.core.engine.ScannedEntryKind
import com.leapflow.app.core.model.ActionStep
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * “说人话”版已装 App 深层入口扫描器：
 * - 自动过滤垃圾 SDK 回调，翻译常见功能为通俗中文
 * - 主流 App 顶部置顶「官方直达」精选入口
 * - 未识别底层类名默认折叠隐藏，需要时可一键展开
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeepEntryScannerSheet(
    onDismiss: () -> Unit,
    onSelectAction: (title: String, step: ActionStep) -> Unit
) {
    val tokens = LocalLeapTokens.current
    val context = LocalContext.current

    var loadingApps by remember { mutableStateOf(true) }
    var apps by remember { mutableStateOf<List<ScannedAppItem>>(emptyList()) }
    var selectedApp by remember { mutableStateOf<ScannedAppItem?>(null) }
    var entries by remember { mutableStateOf<List<ScannedActivityEntry>>(emptyList()) }
    var loadingEntries by remember { mutableStateOf(false) }
    var showRawEntries by remember { mutableStateOf(false) }

    var appQuery by remember { mutableStateOf("") }
    var entryQuery by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        loadingApps = true
        apps = withContext(Dispatchers.IO) { AppDeepScanner.listInstalledApps(context) }
        loadingApps = false
    }

    LaunchedEffect(selectedApp) {
        val current = selectedApp ?: return@LaunchedEffect
        loadingEntries = true
        entryQuery = ""
        showRawEntries = false
        entries = withContext(Dispatchers.IO) {
            AppDeepScanner.scanEntries(context, current.packageName)
        }
        loadingEntries = false
    }

    BackHandler(enabled = selectedApp != null) {
        selectedApp = null
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = tokens.card,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            val activeApp = selectedApp
            if (activeApp == null) {
                Text(
                    text = "应用直达扫描",
                    style = MaterialTheme.typography.titleLarge,
                    color = tokens.textPrimary
                )
                Text(
                    text = "自动识别可直达功能并翻译为中文，需要应用内参数的入口会折叠到原始入口",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))

                ScannerSearchInput(
                    value = appQuery,
                    placeholder = "搜索应用，如 支付宝、百度地图、Muse…",
                    onValueChange = { appQuery = it }
                )
                Spacer(modifier = Modifier.height(10.dp))

                if (loadingApps) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = tokens.accent, strokeWidth = 2.5.dp)
                    }
                } else {
                    val filteredApps = remember(apps, appQuery) {
                        if (appQuery.isBlank()) apps
                        else apps.filter {
                            it.appLabel.contains(appQuery, ignoreCase = true) ||
                                it.packageName.contains(appQuery, ignoreCase = true)
                        }
                    }
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 430.dp),
                        contentPadding = PaddingValues(bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        items(filteredApps, key = { it.packageName }) { app ->
                            Surface(
                                onClick = { selectedApp = app },
                                shape = RoundedCornerShape(14.dp),
                                color = tokens.surfaceMuted,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = app.appLabel,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = tokens.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (app.readableCount > 0) {
                                                "已识别 ${app.readableCount} 项可用直达功能"
                                            } else {
                                                "仅含 ${app.totalExportedCount} 个原始入口"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = tokens.textSecondary,
                                            maxLines = 1
                                        )
                                    }
                                    if (app.readableCount > 0) {
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(tokens.accentSoft)
                                                .padding(horizontal = 9.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                text = "${app.readableCount} 项",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = tokens.accent
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = tokens.textMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { selectedApp = null },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "返回应用列表",
                            tint = tokens.accent
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${activeApp.appLabel} · 直达功能",
                            style = MaterialTheme.typography.titleLarge,
                            color = tokens.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "点「试跳」当场体验，好用再点「添加」",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                ScannerSearchInput(
                    value = entryQuery,
                    placeholder = "搜索功能名，如 扫一扫、拍照、语音、翻译…",
                    onValueChange = { entryQuery = it }
                )

                Spacer(modifier = Modifier.height(10.dp))

                if (loadingEntries) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = tokens.accent, strokeWidth = 2.5.dp)
                    }
                } else {
                    val readableList = remember(entries) {
                        entries.filter { it.kind != ScannedEntryKind.RAW_ACTIVITY }
                    }
                    val rawList = remember(entries) {
                        entries.filter { it.kind == ScannedEntryKind.RAW_ACTIVITY }
                    }
                    val activePool = remember(readableList, rawList, showRawEntries, entryQuery) {
                        val base = if (showRawEntries || readableList.isEmpty() || entryQuery.isNotBlank()) {
                            entries
                        } else {
                            readableList
                        }
                        if (entryQuery.isBlank()) base
                        else base.filter {
                            it.title.contains(entryQuery, ignoreCase = true) ||
                                it.subtitle.contains(entryQuery, ignoreCase = true) ||
                                it.activityName.contains(entryQuery, ignoreCase = true)
                        }
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 430.dp),
                        contentPadding = PaddingValues(bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (activePool.isEmpty()) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(140.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "该应用未公开额外直达功能，可仅用「打开应用」或后续配合无障碍录制",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tokens.textSecondary
                                    )
                                }
                            }
                        }

                        items(activePool, key = { it.id }) { entry ->
                            val isCurated = entry.kind == ScannedEntryKind.CURATED_URI
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isCurated) tokens.accentSoft else tokens.surfaceMuted,
                                border = if (isCurated) BorderStroke(0.6.dp, tokens.accent.copy(alpha = 0.28f)) else null,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            if (isCurated) {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(5.dp))
                                                        .background(tokens.accent)
                                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                                ) {
                                                    Text(
                                                        text = "官方直达",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = Color.White
                                                    )
                                                }
                                            }
                                            Text(
                                                text = entry.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = tokens.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = entry.subtitle,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = tokens.textMuted,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(8.dp))

                                    Surface(
                                        onClick = {
                                            AppDeepScanner.testLaunchEntry(context, entry)
                                                .onFailure { err ->
                                                    Toast.makeText(
                                                        context,
                                                        err.message ?: "试跳失败，无法打开该入口",
                                                        Toast.LENGTH_LONG
                                                    ).show()
                                                }
                                        },
                                        shape = CircleShape,
                                        color = tokens.card,
                                        border = BorderStroke(0.5.dp, tokens.border)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.PlayArrow,
                                                contentDescription = "试跳",
                                                tint = tokens.textPrimary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = "试跳",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = tokens.textPrimary
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(6.dp))

                                    Surface(
                                        onClick = {
                                            val stepId = "step_${UUID.randomUUID().toString().take(8)}"
                                            val actionTitle = if (entry.title.startsWith(activeApp.appLabel)) {
                                                entry.title
                                            } else {
                                                "${activeApp.appLabel} · ${entry.title}"
                                            }
                                            val step = when {
                                                entry.launchAsApp -> ActionStep.OpenApp(
                                                    id = stepId,
                                                    appName = activeApp.appLabel,
                                                    packageName = entry.packageName
                                                )
                                                !entry.uri.isNullOrBlank() -> ActionStep.OpenUri(
                                                    id = stepId,
                                                    label = actionTitle,
                                                    uri = entry.uri
                                                )
                                                else -> ActionStep.OpenActivity(
                                                    id = stepId,
                                                    label = actionTitle,
                                                    packageName = entry.packageName,
                                                    activityName = entry.activityName
                                                )
                                            }
                                            onSelectAction(actionTitle, step)
                                        },
                                        shape = CircleShape,
                                        color = tokens.accent
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Add,
                                                contentDescription = "添加",
                                                tint = Color.White,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = "添加",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (rawList.isNotEmpty() && !showRawEntries && entryQuery.isBlank() && readableList.isNotEmpty()) {
                            item {
                                Surface(
                                    onClick = { showRawEntries = true },
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.Transparent,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "展开其余 ${rawList.size} 个实验性原始入口（可能需应用内参数）",
                                            style = MaterialTheme.typography.labelLarge,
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
}

@Composable
private fun ScannerSearchInput(
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit
) {
    val tokens = LocalLeapTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(tokens.controlFill)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = tokens.textSecondary,
            modifier = Modifier.size(17.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.textMuted
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = tokens.textPrimary),
                cursorBrush = SolidColor(tokens.accent),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
