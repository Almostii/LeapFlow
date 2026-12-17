package com.leapflow.app.feature.editor

import android.widget.Toast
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 内置「已装 App 深层入口扫描器」：
 * Step 1：选择手机已安装应用（显示每个 App 暴露的可直达入口数量）
 * Step 2：查看该 App 所有公开可直达页面，支持关键词搜索、当场「试跳」验证、确认后一键添加。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeepEntryScannerSheet(
    onDismiss: () -> Unit,
    onSelectEntry: (appLabel: String, entry: ScannedActivityEntry) -> Unit
) {
    val tokens = LocalLeapTokens.current
    val context = LocalContext.current

    var loadingApps by remember { mutableStateOf(true) }
    var apps by remember { mutableStateOf<List<ScannedAppItem>>(emptyList()) }
    var selectedApp by remember { mutableStateOf<ScannedAppItem?>(null) }
    var entries by remember { mutableStateOf<List<ScannedActivityEntry>>(emptyList()) }
    var loadingEntries by remember { mutableStateOf(false) }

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
        entries = withContext(Dispatchers.IO) {
            AppDeepScanner.scanExportedActivities(context, current.packageName)
        }
        loadingEntries = false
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
                // Step 1：已装应用列表
                Text(
                    text = "深层入口扫描器",
                    style = MaterialTheme.typography.titleLarge,
                    color = tokens.textPrimary
                )
                Text(
                    text = "自动扫描已装 App 公开暴露的可直达页面，无需 Root 与模拟点击",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))

                ScannerSearchInput(
                    value = appQuery,
                    placeholder = "搜索应用，如 Muse、支付宝、微信、设置…",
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
                                        .padding(horizontal = 14.dp, vertical = 11.dp),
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
                                            text = app.packageName,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = tokens.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(
                                                if (app.exportedCount > 1) tokens.accentSoft else tokens.controlFill
                                            )
                                            .padding(horizontal = 9.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = "${app.exportedCount} 个入口",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (app.exportedCount > 1) tokens.accent else tokens.textSecondary
                                        )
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
                // Step 2：目标 App 的公开可直达页面列表 + 实时试跳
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
                            text = "${activeApp.appLabel} · 可直达页面",
                            style = MaterialTheme.typography.titleLarge,
                            color = tokens.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "点「试跳」当场验证效果，确认后点「添加」",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                ScannerSearchInput(
                    value = entryQuery,
                    placeholder = "筛选页面关键词，如 scan、voice、camera、pay…",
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
                } else if (entries.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "该应用未对外暴露无权限限制的公开 Activity",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.textSecondary
                        )
                    }
                } else {
                    val filteredEntries = remember(entries, entryQuery) {
                        if (entryQuery.isBlank()) entries
                        else entries.filter {
                            it.displayLabel.contains(entryQuery, ignoreCase = true) ||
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
                        items(filteredEntries, key = { it.activityName }) { entry ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = tokens.surfaceMuted,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = entry.displayLabel,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = tokens.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = entry.activityName,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = tokens.textSecondary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    // 当场试跳按钮
                                    Surface(
                                        onClick = {
                                            AppDeepScanner.testLaunchActivity(context, entry)
                                                .onFailure { err ->
                                                    Toast.makeText(
                                                        context,
                                                        "试跳失败（该页可能需要内部参数）：${err.message}",
                                                        Toast.LENGTH_SHORT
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
                                    // 一键添加按钮
                                    Surface(
                                        onClick = { onSelectEntry(activeApp.appLabel, entry) },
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
