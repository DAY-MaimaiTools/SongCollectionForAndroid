package com.day.songcollection.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.day.songcollection.model.CollectionSummary
import com.day.songcollection.theme.SongTheme

@Composable
fun CollectionTopAppBar(
    currentCollection: CollectionSummary,
    onCollectionClick: () -> Unit,
    onStatsClick: () -> Unit,
    onAddCollectionClick: () -> Unit = onCollectionClick,
    onImportClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f, fill = false).padding(end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Collection selector pill
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(SongTheme.colors.bgCard)
                    .border(1.dp, SongTheme.colors.border, RoundedCornerShape(20.dp))
                    .clickable(onClick = onCollectionClick)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(text = currentCollection.icon, fontSize = 14.sp)
                Text(
                    text = "${currentCollection.name} (${currentCollection.songCount})",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = SongTheme.colors.textMain,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
                Text(
                    text = "▼",
                    fontSize = 9.sp,
                    color = SongTheme.colors.textMuted
                )
            }

            // Quick Add Collection button
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(SongTheme.colors.bgCard)
                    .border(1.dp, SongTheme.colors.border, RoundedCornerShape(15.dp))
                    .clickable(onClick = onAddCollectionClick),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "＋",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = SongTheme.colors.textMain
                )
            }
        }

        // Right Actions: Import & Stats Buttons
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Import Button
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(SongTheme.colors.primary.copy(alpha = 0.1f))
                    .border(1.dp, SongTheme.colors.primary.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
                    .clickable(onClick = onImportClick)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(text = "📥", fontSize = 12.sp)
                Text(
                    text = "导入",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SongTheme.colors.primary
                )
            }

            // Stats Button
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(SongTheme.colors.primary.copy(alpha = 0.1f))
                    .border(1.dp, SongTheme.colors.primary.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
                    .clickable(onClick = onStatsClick)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(text = "📊", fontSize = 12.sp)
                Text(
                    text = "统计",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SongTheme.colors.primary
                )
            }
        }
    }
}

@Composable
fun SearchTopAppBar(
    totalCountText: String = "共 1,420 首",
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "曲库检索与分析",
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = SongTheme.colors.textMain
        )

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(SongTheme.colors.bgCardSub)
                .border(1.dp, SongTheme.colors.border, RoundedCornerShape(12.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = totalCountText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = SongTheme.colors.textMuted
            )
        }
    }
}

@Composable
fun SettingsTopAppBar(
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "设置与数据同步",
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = SongTheme.colors.textMain
        )

        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF10B981).copy(alpha = 0.1f))
                .border(1.dp, Color(0xFF10B981).copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(text = "☁", fontSize = 11.sp, color = Color(0xFF10B981))
            Text(
                text = "服务已就绪",
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = Color(0xFF10B981)
            )
        }
    }
}

@Composable
fun SongDetailTopAppBar(
    onBackClick: () -> Unit,
    onShareClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(SongTheme.colors.bgCard)
                .border(1.dp, SongTheme.colors.border, RoundedCornerShape(8.dp))
                .clickable(onClick = onBackClick)
                .padding(vertical = 6.dp, horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "‹",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = SongTheme.colors.textMain
            )
            Text(
                text = "曲目详情",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = SongTheme.colors.textMain
            )
        }

        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(SongTheme.colors.bgCard)
                .border(1.dp, SongTheme.colors.border, RoundedCornerShape(8.dp))
                .clickable(onClick = onShareClick),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "↗",
                fontSize = 14.sp,
                color = SongTheme.colors.textMuted,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
