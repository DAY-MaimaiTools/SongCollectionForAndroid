package com.day.songcollection.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.day.songcollection.model.*
import com.day.songcollection.theme.SongTheme
import java.util.Locale

@Composable
fun SongScoreCard(
    song: Song,
    useFitConstant: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val userScore = song.userScore ?: return
    val chart = song.chart(userScore.chartType, userScore.difficulty) ?: song.chart(userScore.difficulty)

    val displayConstant = if (useFitConstant) {
        chart?.fitConstant ?: 0.0
    } else {
        chart?.officialConstant ?: 0.0
    }

    val fitDelta = chart?.fitDelta ?: 0.0

    val cardBg = if (SongTheme.colors.isDark) {
        userScore.difficulty.color.copy(alpha = 0.10f)
    } else {
        when (userScore.difficulty) {
            Difficulty.BASIC -> Color(0xFFF0FDF4)
            Difficulty.ADVANCED -> Color(0xFFFFFBEB)
            Difficulty.EXPERT -> Color(0xFFFFF1F2)
            Difficulty.MASTER -> Color(0xFFFAF5FF)
            Difficulty.REMASTER -> Color(0xFFFDF4FF)
            Difficulty.UTAGE -> Color(0xFFFDF4FF)
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(cardBg)
            .border(1.dp, userScore.difficulty.color.copy(alpha = 0.2f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left Jacket Box
        SongCoverImage(
            songId = song.id,
            disabled = song.disabled,
            modifier = Modifier.size(64.dp),
            fallbackColor = song.jacketBgColor,
            fallbackText = "🎵"
        )

        Spacer(modifier = Modifier.width(10.dp))

        // Center Song Info Col
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 6.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            // ID & Title Row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(userScore.difficulty.color.copy(alpha = 0.14f))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = "#${song.id}",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = userScore.difficulty.color
                    )
                }
                Text(
                    text = song.title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = SongTheme.colors.textMain,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Achievement & Rating Row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = if (userScore.isPlayed) String.format(Locale.getDefault(),"%.4f%%", userScore.achievement) else "未游玩",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = SongTheme.colors.textMain
                )
                Text(
                    text = "R: ${userScore.rating}",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = userScore.difficulty.color
                )
            }

            // Sub Meta Row (Fit Constant, PC, DX Score, Version)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Fit Constant Group
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    val displayConstantText = if (useFitConstant)
                        String.format(Locale.getDefault(), "%.2f", displayConstant)
                    else String.format(Locale.getDefault(), "%.1f", displayConstant)
                    Text(
                        text = displayConstantText,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = userScore.difficulty.color
                    )
                    if (useFitConstant && fitDelta != 0.0) {
                        val deltaColor = if (fitDelta >= 0) Color(0xFF059669) else Color(0xFFDC2626)
                        val deltaSign = if (fitDelta >= 0) "+" else ""
                        Text(
                            text = "($deltaSign${String.format(Locale.getDefault(),"%.2f", fitDelta)})",
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = deltaColor
                        )
                    }
                }

                userScore.playCount?.let { count ->
                    Text(
                        text = "pc:$count",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Medium,
                        color = SongTheme.colors.textMuted
                    )
                }
                Text(
                    text = "· ${song.version}",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Normal,
                    color = SongTheme.colors.textSubtle
                )
            }
        }

        // Right Icons Col
        Column(
            modifier = Modifier.height(64.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            AssetChartTypeBadge(
                type = userScore.chartType,
                modifier = Modifier
                    .height(14.dp)
                    .width(32.dp)
            )

            if (userScore.isPlayed) {
                AssetRankBadge(
                    rank = userScore.rank,
                    modifier = Modifier
                        .height(21.dp)
                        .width(44.dp)
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (userScore.comboMedal != ComboMedal.NONE) {
                    AssetFcMedalBadge(
                        medal = userScore.comboMedal,
                        modifier = Modifier.size(15.dp)
                    )
                }
                if (userScore.syncMedal != SyncMedal.NONE) {
                    AssetSyncMedalBadge(
                        medal = userScore.syncMedal,
                        modifier = Modifier.size(15.dp)
                    )
                }
                if (userScore.dxStars > 0) {
                    AssetDxStarsBadge(
                        stars = userScore.dxStars,
                        modifier = Modifier
                            .height(13.dp)
                            .width(24.dp)
                    )
                }
            }
        }
    }
}
