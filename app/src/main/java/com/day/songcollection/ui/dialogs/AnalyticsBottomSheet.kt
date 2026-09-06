package com.day.songcollection.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.day.songcollection.model.AnalyticsOverview
import com.day.songcollection.theme.SongTheme
import com.day.songcollection.ui.components.AssetImageBadge

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalyticsBottomSheet(
    analytics: AnalyticsOverview,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SongTheme.colors.bgApp,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 10.dp)
                    .width(40.dp)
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
                .verticalScroll(rememberScrollState())
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header (Desktop-style)
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                            .clip(RoundedCornerShape(10.dp))
                            .background(SongTheme.colors.primary.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(text = "📊", fontSize = 18.sp)
                    }
                    Column {
                        Text(
                            text = "全量成绩深度统计看板",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = SongTheme.colors.textMain
                        )
                        Text(
                            text = "共统计 ${analytics.songCount} 张谱面 · 平均达成率 ${String.format("%.4f%%", analytics.avgAchievement)}",
                            fontSize = 11.sp,
                            color = SongTheme.colors.textMuted
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(SongTheme.colors.bgCardSub)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "✕",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = SongTheme.colors.textMuted
                    )
                }
            }

            // 1. Top Core Metric Cards (2 Columns)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Card 1: 平均达成率 (Blue theme)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (SongTheme.colors.isDark) Color(0xFF1E3A8A).copy(alpha = 0.25f)
                            else Color(0xFFEFF6FF)
                        )
                        .border(
                            1.dp,
                            if (SongTheme.colors.isDark) Color(0xFF1E40AF).copy(alpha = 0.5f)
                            else Color(0xFFDBEAFE),
                            RoundedCornerShape(12.dp)
                        )
                        .padding(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "平均达成率",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (SongTheme.colors.isDark) Color(0xFF60A5FA) else Color(0xFF2563EB)
                        )
                        Text(
                            text = String.format("%.4f%%", analytics.avgAchievement),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = if (SongTheme.colors.isDark) Color(0xFF93C5FD) else Color(0xFF1E40AF)
                        )
                    }
                }

                // Card 2: 总累计游玩次数 (Emerald theme)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (SongTheme.colors.isDark) Color(0xFF065F46).copy(alpha = 0.25f)
                            else Color(0xFFF0FDF4)
                        )
                        .border(
                            1.dp,
                            if (SongTheme.colors.isDark) Color(0xFF047857).copy(alpha = 0.5f)
                            else Color(0xFFD1FAE5),
                            RoundedCornerShape(12.dp)
                        )
                        .padding(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "总累计游玩次数",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (SongTheme.colors.isDark) Color(0xFF34D399) else Color(0xFF16A34A)
                        )
                        Text(
                            text = "${analytics.totalPlayCount} 次",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = if (SongTheme.colors.isDark) Color(0xFFA7F3D0) else Color(0xFF166534)
                        )
                    }
                }
            }

            // 2. 达成率评级阶梯分布 (Rank distribution with asset resource badges & progress bars)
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
                        Text(text = "🏆", fontSize = 14.sp)
                        Text(
                            text = "达成率评级阶梯分布",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = SongTheme.colors.textMain
                        )
                    }
                    Text(
                        text = "SSS+ 占比: ${analytics.sssPlusRate}",
                        fontSize = 10.sp,
                        color = SongTheme.colors.textMuted
                    )
                }

                // Grid of rank items
                val half = (analytics.rankDistribution.size + 1) / 2
                val col1 = analytics.rankDistribution.take(half)
                val col2 = analytics.rankDistribution.drop(half)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        col1.forEach { item ->
                            RankCardItem(
                                rank = item.rank,
                                count = item.count,
                                percentage = item.percentage,
                                percentValue = item.percentValue
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        col2.forEach { item ->
                            RankCardItem(
                                rank = item.rank,
                                count = item.count,
                                percentage = item.percentage,
                                percentValue = item.percentValue
                            )
                        }
                    }
                }
            }

            // 3. AP / FC 全连统计 (With Asset Resource Badges)
            MetricProgressSection(
                title = "AP / FC 全连统计",
                titleIcon = "🏅",
                items = analytics.apFcStats.map { item ->
                    val assetName = when (item.tag) {
                        "AP+" -> "UI_CHR_PlayBonus_APp.png"
                        "AP" -> "UI_CHR_PlayBonus_AP.png"
                        "FC+" -> "UI_CHR_PlayBonus_FCp.png"
                        "FC" -> "UI_CHR_PlayBonus_FC.png"
                        else -> "UI_CHR_PlayBonus_Empty.png"
                    }
                    val barColor = when (item.tag) {
                        "AP+" -> Color(0xFFEAB308)
                        "AP" -> Color(0xFFFACC15)
                        "FC+" -> Color(0xFF22C55E)
                        "FC" -> Color(0xFF16A34A)
                        else -> Color(0xFF94A3B8)
                    }
                    MetricProgressItem(
                        label = item.tag,
                        assetPath = "resource/$assetName",
                        count = item.count,
                        percentage = item.percentage,
                        percentValue = item.percentValue,
                        barColor = barColor
                    )
                }
            )

            // 4. FS / FDX 同步统计 (With Asset Resource Badges)
            MetricProgressSection(
                title = "FS / FDX 同步统计",
                titleIcon = "✨",
                items = analytics.syncStats.map { item ->
                    val assetName = when (item.tag) {
                        "FDX+" -> "UI_CHR_PlayBonus_FSDp.png"
                        "FDX" -> "UI_CHR_PlayBonus_FSD.png"
                        "FS+" -> "UI_CHR_PlayBonus_FSp.png"
                        "FS" -> "UI_CHR_PlayBonus_FS.png"
                        else -> "UI_CHR_PlayBonus_Sync.png"
                    }
                    val barColor = when (item.tag) {
                        "FDX+" -> Color(0xFFA855F7)
                        "FDX" -> Color(0xFFC084FC)
                        "FS+" -> Color(0xFF0EA5E9)
                        "FS" -> Color(0xFF38BDF8)
                        else -> Color(0xFF60A5FA)
                    }
                    MetricProgressItem(
                        label = item.tag,
                        assetPath = "resource/$assetName",
                        count = item.count,
                        percentage = item.percentage,
                        percentValue = item.percentValue,
                        barColor = barColor
                    )
                }
            )

            // 5. DX 分星级分布 (With Asset Resource Badges)
            MetricProgressSection(
                title = "DX 分星级分布",
                titleIcon = "🌟",
                items = analytics.dxStarStats.map { item ->
                    val starNum = item.tag.filter { it.isDigit() }.toIntOrNull() ?: 1
                    val assetName = "UI_GAM_DXScoreIcon_$starNum.png"
                    MetricProgressItem(
                        label = item.tag,
                        assetPath = "resource/$assetName",
                        count = item.count,
                        percentage = item.percentage,
                        percentValue = item.percentValue,
                        barColor = Color(0xFFF59E0B),
                        isStarIcon = true
                    )
                }
            )

            // Close Button
            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = SongTheme.colors.primary)
            ) {
                Text(text = "完成", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun RankCardItem(
    rank: String,
    count: Int,
    percentage: String,
    percentValue: Float
) {
    val rankAsset = when (rank) {
        "SSS+" -> "UI_TTR_Rank_SSSp.png"
        "SSS" -> "UI_TTR_Rank_SSS.png"
        "SS+" -> "UI_TTR_Rank_SSp.png"
        "SS" -> "UI_TTR_Rank_SS.png"
        "S+" -> "UI_TTR_Rank_Sp.png"
        "S" -> "UI_TTR_Rank_S.png"
        else -> "UI_TTR_Rank_A.png"
    }

    val barColor = when (rank) {
        "SSS+" -> Color(0xFFF59E0B)
        "SSS" -> Color(0xFFEAB308)
        "SS+" -> Color(0xFFFB7185)
        "SS" -> Color(0xFFE11D48)
        "S+" -> Color(0xFFA78BFA)
        "S" -> Color(0xFF7C3AED)
        else -> Color(0xFF94A3B8)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(SongTheme.colors.bgCardSub)
            .border(1.dp, SongTheme.colors.border, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            AssetImageBadge(
                assetPath = "resource/$rankAsset",
                contentDescription = rank,
                modifier = Modifier
                    .width(42.dp)
                    .height(18.dp)
            ) {
                Text(text = rank, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = barColor)
            }

            Text(
                text = "$count 首 ($percentage)",
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = SongTheme.colors.textMain
            )
        }

        // Progress Bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(SongTheme.colors.bgApp)
        ) {
            val progress = (percentValue / 100f).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(progress)
                    .clip(RoundedCornerShape(2.dp))
                    .background(barColor)
            )
        }
    }
}

private data class MetricProgressItem(
    val label: String,
    val assetPath: String,
    val count: Int,
    val percentage: String,
    val percentValue: Float,
    val barColor: Color,
    val isStarIcon: Boolean = false
)

@Composable
private fun MetricProgressSection(
    title: String,
    titleIcon: String,
    items: List<MetricProgressItem>
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SongTheme.colors.bgCard)
            .border(1.dp, SongTheme.colors.border, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(text = titleIcon, fontSize = 14.sp)
            Text(
                text = title,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = SongTheme.colors.textMain
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items.forEach { item ->
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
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
                            if (item.isStarIcon) {
                                AssetImageBadge(
                                    assetPath = item.assetPath,
                                    contentDescription = item.label,
                                    modifier = Modifier
                                        .height(13.dp)
                                        .width(26.dp)
                                ) {
                                    Text(text = item.label, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            } else {
                                AssetImageBadge(
                                    assetPath = item.assetPath,
                                    contentDescription = item.label,
                                    modifier = Modifier.size(16.dp)
                                ) {
                                    Text(text = item.label, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Text(
                                text = item.label,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = SongTheme.colors.textMain
                            )
                        }

                        Text(
                            text = "${item.count} (${item.percentage})",
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = SongTheme.colors.textMuted
                        )
                    }

                    // Progress bar
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(SongTheme.colors.bgApp)
                    ) {
                        val progress = (item.percentValue / 100f).coerceIn(0f, 1f)
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(progress)
                                .clip(RoundedCornerShape(2.dp))
                                .background(item.barColor)
                        )
                    }
                }
            }
        }
    }
}
