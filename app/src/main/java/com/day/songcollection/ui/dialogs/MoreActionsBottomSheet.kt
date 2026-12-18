package com.day.songcollection.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.day.songcollection.model.Chart
import com.day.songcollection.model.CollectionSummary
import com.day.songcollection.model.Song
import com.day.songcollection.theme.SongTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreActionsBottomSheet(
    song: Song,
    chart: Chart?,
    collections: List<CollectionSummary>,
    onDismiss: () -> Unit,
    onOpenCalculator: () -> Unit,
    onOpenChartPreview: () -> Unit,
    onViewLevelHistory: () -> Unit,
    onAddToCollection: (CollectionSummary) -> Unit,
    onCopyInfo: () -> Unit,
    onViewTags: () -> Unit,
    onShare: () -> Unit
) {
    var pickingCollection by remember { mutableStateOf(false) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SongTheme.colors.bgApp,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 10.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(SongTheme.colors.border)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "更多操作",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = SongTheme.colors.textMain
                    )
                    Text(
                        text = "${song.title} · ${chart?.difficulty?.fullName ?: ""}",
                        fontSize = 11.5.sp,
                        color = SongTheme.colors.textMuted
                    )
                }

                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(SongTheme.colors.bgCardSub)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "✕", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = SongTheme.colors.textMuted)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (pickingCollection) {
                    if (collections.isEmpty()) {
                        Text(
                            text = "暂无合集，请先新建",
                            fontSize = 12.sp,
                            color = SongTheme.colors.textMuted,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        collections.forEach { col ->
                            MoreActionItem(
                                iconBg = SongTheme.colors.primary.copy(alpha = 0.12f),
                                title = col.name,
                                subtitle = "${col.songCount} 首",
                                onClick = {
                                    onAddToCollection(col)
                                    onDismiss()
                                }
                            )
                        }
                    }
                } else {
                    MoreActionItem(
                        icon = "🧮",
                        iconBg = SongTheme.colors.primary.copy(alpha = 0.12f),
                        title = "达成率计算器",
                        subtitle = "",
                        onClick = {
                            onDismiss()
                            onOpenCalculator()
                        }
                    )
                    MoreActionItem(
                        icon = "▶️",
                        iconBg = SongTheme.colors.primary.copy(alpha = 0.12f),
                        title = "谱面预览",
                        subtitle = "",
                        onClick = {
                            onDismiss()
                            onOpenChartPreview()
                        }
                    )
                    MoreActionItem(
                        icon = "📈",
                        iconBg = SongTheme.colors.primary.copy(alpha = 0.12f),
                        title = "查看历史定数",
                        subtitle = "",
                        onClick = {
                            onDismiss()
                            onViewLevelHistory()
                        }
                    )
                    MoreActionItem(
                        iconBg = Color(0xFF2563EB).copy(alpha = 0.12f),
                        title = "添加到合集",
                        subtitle = "将当前谱面加入已有合集",
                        onClick = { pickingCollection = true }
                    )
                    MoreActionItem(
                        icon = "🖼️",
                        iconBg = SongTheme.colors.primary.copy(alpha = 0.12f),
                        title = "分享图片",
                        subtitle = "",
                        onClick = {
                            onDismiss()
                            onShare()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun MoreActionItem(
    icon: String? = null,
    iconBg: Color,
    title: String,
    subtitle: String,
    badge: String? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SongTheme.colors.bgCard)
            .border(1.dp, SongTheme.colors.border, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (icon != null) Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            Text(text = icon, fontSize = 18.sp)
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
                    text = title,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = SongTheme.colors.textMain
                )
                if (badge != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(SongTheme.colors.primary.copy(alpha = 0.15f))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = badge,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = SongTheme.colors.primary
                        )
                    }
                }
            }

            Text(
                text = subtitle,
                fontSize = 11.sp,
                color = SongTheme.colors.textMuted,
                lineHeight = 14.sp
            )
        }

        Text(text = "›", fontSize = 18.sp, color = SongTheme.colors.textMuted)
    }
}
