package com.day.songcollection.ui.screens

import android.text.format.Formatter
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.day.songcollection.BuildConfig
import com.day.songcollection.model.DataSourceItem
import com.day.songcollection.model.SourceStatus
import com.day.songcollection.preview.PreviewCacheUsage
import com.day.songcollection.theme.SongTheme
import com.day.songcollection.ui.components.SettingsTopAppBar
import com.day.songcollection.ui.dialogs.DataSourceAuthDialog
import com.day.songcollection.viewmodel.SettingsViewModel

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    themeMode: String,
    onThemeModeChange: (String) -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    val dataSources = uiState.dataSources
    val scoreProviders = uiState.scoreProviders
    val authDialogSource = uiState.authDialogSource
    var confirmClearPreviewCache by rememberSaveable { mutableStateOf(false) }
    var credentialToDelete by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(viewModel) { viewModel.refreshPreviewCache() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(SongTheme.colors.bgApp)
    ) {
        // Top App Bar
        SettingsTopAppBar()

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {

            // Section: Appearance & Theme
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "外观与显示 (Appearance)",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = SongTheme.colors.textMuted
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(SongTheme.colors.bgCard)
                        .border(1.dp, SongTheme.colors.border, RoundedCornerShape(12.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val themeOptions = listOf(
                        Triple("system", "📱 跟随系统", "跟随系统设置"),
                        Triple("light", "☀️ 浅色模式", "明亮清晰"),
                        Triple("dark", "🌙 深色模式", "夜间护眼")
                    )

                    themeOptions.forEach { (modeKey, label, _) ->
                        val isSelected = themeMode == modeKey
                        val bg = if (isSelected) SongTheme.colors.primary.copy(alpha = 0.12f) else Color.Transparent
                        val border = if (isSelected) Modifier.border(1.dp, SongTheme.colors.primary.copy(alpha = 0.35f), RoundedCornerShape(8.dp)) else Modifier

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(bg)
                                .then(border)
                                .clickable { onThemeModeChange(modeKey) }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) SongTheme.colors.primary else SongTheme.colors.textMuted
                            )
                        }
                    }
                }
            }

            // Section: Song Data Sources
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "元数据源",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = SongTheme.colors.textMuted
                )

                dataSources.forEach { item ->
                    val syncing = when (item.id) {
                        "usagi_meta" -> uiState.syncingCatalog
                        "dxrating_tags" -> uiState.syncingTags
                        else -> false
                    }
                    DataSourceCard(
                        item = item,
                        onAction = { viewModel.syncDataSource(item, onMessage) },
                        actionEnabled = !syncing,
                        actionLabel = if (syncing) "检查中…" else item.actionText
                    )
                }
            }

            // Section: Score Providers
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "玩家成绩查分器 (Score Providers)",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = SongTheme.colors.textMuted
                )

                scoreProviders.forEach { item ->
                    val busy = uiState.syncingLxns || uiState.clearingScoreCredential != null
                    DataSourceCard(
                        item = item,
                        onAction = { viewModel.syncScoreProvider(item, onMessage) },
                        onClick = if (!busy) ({ viewModel.showScoreAuth(item.id) }) else null,
                        actionEnabled = !busy,
                        actionLabel = if (item.id == "lxns" && uiState.syncingLxns) "同步中…" else item.actionText,
                        onDeleteCredential = if (item.hasSavedCredential) ({ credentialToDelete = item.id }) else null
                    )
                }
            }

            PreviewCacheSettings(
                usage = uiState.previewCacheUsage,
                clearing = uiState.clearingPreviewCache,
                onClear = { confirmClearPreviewCache = true }
            )

            // App Info Footer
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "SongCollections for Android · v${BuildConfig.VERSION_NAME}",
                    fontSize = 10.sp,
                    color = SongTheme.colors.textSubtle
                )
            }
        }
    }

    if (confirmClearPreviewCache) {
        AlertDialog(
            onDismissRequest = { confirmClearPreviewCache = false },
            title = { Text("清理谱面预览缓存？") },
            text = { Text("仅删除已下载的谱面和音频，不会清除预览设置。下次预览时会重新下载。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClearPreviewCache = false
                    viewModel.clearPreviewCache(onMessage)
                }) { Text("清理", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearPreviewCache = false }) { Text("取消") }
            }
        )
    }

    scoreProviders.firstOrNull { it.id == credentialToDelete && it.hasSavedCredential }?.let { item ->
        AlertDialog(
            onDismissRequest = { credentialToDelete = null },
            title = { Text("删除凭证？") },
            text = { Text("将删除本机保存的 ${item.name} 凭证。已同步的成绩会保留，下次同步需要重新输入凭证或授权。") },
            confirmButton = {
                TextButton(onClick = {
                    credentialToDelete = null
                    viewModel.clearScoreCredential(item.id, onMessage)
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { credentialToDelete = null }) { Text("取消") }
            }
        )
    }

    authDialogSource?.let { sourceId ->
        DataSourceAuthDialog(
            sourceId = sourceId,
            viewModel = viewModel,
            onMessage = onMessage,
            onDismiss = { viewModel.showScoreAuth(null) }
        )
    }
}

@Composable
private fun PreviewCacheSettings(usage: PreviewCacheUsage?, clearing: Boolean, onClear: () -> Unit) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("谱面预览资源", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = SongTheme.colors.textMuted)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(SongTheme.colors.bgCard)
                .border(1.dp, SongTheme.colors.border, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f).padding(vertical = 10.dp)) {
                Text("已下载的谱面和音频", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = SongTheme.colors.textMain)
                Text(
                    text = when {
                        clearing -> "正在清理…"
                        usage == null -> "正在统计…"
                        usage.fileCount == 0 -> "暂无缓存"
                        else -> "${usage.fileCount} 个文件 · ${Formatter.formatFileSize(context, usage.bytes)}"
                    },
                    fontSize = 10.5.sp,
                    color = SongTheme.colors.textMuted
                )
            }
            TextButton(onClick = onClear, enabled = !clearing && (usage?.fileCount ?: 0) > 0) {
                Text("清理缓存", fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun DataSourceCard(
    item: DataSourceItem,
    onAction: () -> Unit,
    onClick: (() -> Unit)? = null,
    actionEnabled: Boolean = true,
    actionLabel: String = item.actionText,
    onDeleteCredential: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SongTheme.colors.bgCard)
            .border(1.dp, SongTheme.colors.border, RoundedCornerShape(12.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (item.iconRes != null) {
            Image(
                painter = painterResource(item.iconRes),
                contentDescription = null,
                modifier = Modifier.size(24.dp)
            )
        } else {
            Spacer(Modifier.width(0.dp))
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = item.name,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = SongTheme.colors.textMain
                )
                val statusColor = when (item.status) {
                    SourceStatus.UP_TO_DATE, SourceStatus.CONNECTED -> Color(0xFF10B981)
                    SourceStatus.BINDING -> Color(0xFFF59E0B)
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(statusColor.copy(alpha = 0.12f))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = item.status.label,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = statusColor
                    )
                }
            }

            Text(
                text = item.description,
                fontSize = 10.5.sp,
                color = SongTheme.colors.textMuted
            )

            Text(
                text = item.updateTime,
                fontSize = 9.5.sp,
                color = SongTheme.colors.textSubtle
            )
        }

        Column(horizontalAlignment = Alignment.End) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(SongTheme.colors.primary.copy(alpha = 0.1f))
                    .clickable(enabled = actionEnabled, onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = actionLabel,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (actionEnabled) SongTheme.colors.primary else SongTheme.colors.textMuted
                )
            }
            if (onDeleteCredential != null) {
                TextButton(onClick = onDeleteCredential, enabled = actionEnabled) {
                    Text("删除凭证", fontSize = 11.sp)
                }
            }
        }
    }
}
