package com.day.songcollection.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.day.songcollection.model.DataSourceItem
import com.day.songcollection.model.SourceStatus
import com.day.songcollection.theme.SongTheme
import com.day.songcollection.ui.components.SettingsTopAppBar
import com.day.songcollection.ui.dialogs.UsagiAuthDialog
import com.day.songcollection.viewmodel.MainViewModel

@Composable
fun SettingsScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val dataSources by viewModel.dataSources.collectAsState()
    val scoreProviders by viewModel.scoreProviders.collectAsState()
    val cloudSyncState by viewModel.cloudSyncState.collectAsState()
    val usagiUuid by viewModel.usagiUuid.collectAsState()
    val showUsagiAuthDialog by viewModel.showUsagiAuthDialog.collectAsState()
    val themeMode by viewModel.themeMode.collectAsState()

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
            // User Identifier Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(SongTheme.colors.bgCard)
                    .border(1.dp, SongTheme.colors.border, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(SongTheme.colors.primary.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(text = "👤", fontSize = 16.sp)
                    }
                    Column {
                        Text(
                            text = "DX_Player",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = SongTheme.colors.textMain
                        )
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(SongTheme.colors.bgCardSub)
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "ID: 2849102",
                                fontSize = 9.5.sp,
                                color = SongTheme.colors.textMuted
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(SongTheme.colors.bgCardSub)
                        .border(1.dp, SongTheme.colors.border, RoundedCornerShape(14.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(text = "切换 ▾", fontSize = 11.sp, color = SongTheme.colors.textMuted)
                }
            }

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
                                .clickable { viewModel.setThemeMode(modeKey) }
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
                    text = "曲目与拟合数据源 (Song & Difficulty)",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = SongTheme.colors.textMuted
                )

                dataSources.forEach { item ->
                    DataSourceCard(
                        item = item,
                        onAction = { viewModel.syncDataSource(item) }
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
                    DataSourceCard(
                        item = item,
                        onAction = {
                            if (item.id == "usagi_card" || item.id == "usagi") {
                                viewModel.showUsagiAuth(true)
                            } else {
                                viewModel.syncScoreProvider(item)
                            }
                        },
                        onClick = {
                            if (item.id == "usagi_card" || item.id == "usagi") {
                                viewModel.showUsagiAuth(true)
                            }
                        }
                    )
                }
            }

            // Section: Cloud Sync
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "合集与留言云端数据 (Cloud Sync)",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = SongTheme.colors.textMuted
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(SongTheme.colors.bgCard)
                        .border(1.dp, SongTheme.colors.border, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(text = "💬", fontSize = 15.sp)
                            Text(
                                text = "合集与留言云端备份",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = SongTheme.colors.textMain
                            )
                        }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFF10B981).copy(alpha = 0.12f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "已绑定云端",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF10B981)
                            )
                        }
                    }

                    Text(
                        text = "个人标识: ${cloudSyncState.userId} · ${cloudSyncState.collectionCount} 个本地与云端合集",
                        fontSize = 11.5.sp,
                        color = SongTheme.colors.textMuted
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { viewModel.syncCloud() },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(text = "🔄 同步收藏", fontSize = 12.sp, color = SongTheme.colors.primary)
                        }

                        Button(
                            onClick = { viewModel.uploadCloud() },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SongTheme.colors.primary)
                        ) {
                            Text(text = "☁️ 上传收藏", fontSize = 12.sp, color = Color.White)
                        }
                    }
                }
            }

            // App Info Footer
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "SongCollections for Android · v2.4.0 (Build 20260902)",
                    fontSize = 10.sp,
                    color = SongTheme.colors.textSubtle
                )
            }
        }
    }

    if (showUsagiAuthDialog) {
        UsagiAuthDialog(
            viewModel = viewModel,
            onDismiss = { viewModel.showUsagiAuth(false) }
        )
    }
}

@Composable
private fun DataSourceCard(
    item: DataSourceItem,
    onAction: () -> Unit,
    onClick: (() -> Unit)? = null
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
        Text(text = item.icon, fontSize = 20.sp)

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
                    SourceStatus.UP_TO_DATE, SourceStatus.CONNECTED, SourceStatus.SYNCED -> Color(0xFF10B981)
                    SourceStatus.BINDING -> Color(0xFFF59E0B)
                    SourceStatus.SUPPORTED -> Color(0xFF8B5CF6)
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

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(SongTheme.colors.primary.copy(alpha = 0.1f))
                .clickable(onClick = onAction)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = item.actionText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = SongTheme.colors.primary
            )
        }
    }
}
