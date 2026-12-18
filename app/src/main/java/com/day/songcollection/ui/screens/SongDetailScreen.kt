package com.day.songcollection.ui.screens

import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.day.songcollection.calculator.AchievementCalculator
import com.day.songcollection.calculator.NoteCounts
import com.day.songcollection.data.DataSourceRegistry
import com.day.songcollection.data.model.ScoreSource
import com.day.songcollection.model.*
import com.day.songcollection.theme.SongTheme
import com.day.songcollection.ui.components.*
import com.day.songcollection.ui.dialogs.AchievementCalculatorBottomSheet
import androidx.compose.runtime.saveable.rememberSaveable
import com.day.songcollection.ui.dialogs.MoreActionsBottomSheet
import com.day.songcollection.ui.dialogs.LevelHistoryBottomSheet
import com.day.songcollection.ui.sharing.shareSongCard
import com.day.songcollection.viewmodel.SongDetailViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SongDetailScreen(
    song: Song,
    viewModel: SongDetailViewModel,
    collections: List<CollectionSummary>,
    onBack: () -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val coroutineScope = rememberCoroutineScope()

    var showMoreActionsSheet by remember { mutableStateOf(false) }
    var showAchievementCalculatorSheet by remember { mutableStateOf(false) }
    var showLevelHistorySheet by remember(song.id) { mutableStateOf(false) }
    var showChartPreview by rememberSaveable(song.id) { mutableStateOf(false) }
    val detailScroll = rememberScrollState()
    var isSharing by remember { mutableStateOf(false) }

    fun copyToClipboard(label: String, text: String) {
        if (text.isBlank()) return
        clipboardManager.setText(AnnotatedString(text))
        Toast.makeText(context, "已复制${label}：$text", Toast.LENGTH_SHORT).show()
    }

    val uiState by viewModel.uiState.collectAsState()
    val selectedDiff = uiState.selectedDifficulty
    val selectedChartType = uiState.selectedChartType

    if (showChartPreview) {
        ChartPreviewScreen(song, selectedChartType, selectedDiff, onBack = { showChartPreview = false }, modifier = modifier)
        return
    }

    val currentChart = song.chart(selectedChartType, selectedDiff)
    val userScore = remember(song, selectedChartType, selectedDiff, uiState.scoreVersion) {
        viewModel.scoreForChart(song, selectedChartType, selectedDiff)
    }
    val tagIndex by viewModel.tagIndex.collectAsState()
    val chartTagGroups = remember(tagIndex, song.id, song.title, currentChart) {
        viewModel.chartTagGroups(tagIndex, song, currentChart)
    }
    var selectedTag by remember { mutableStateOf<TagItem?>(null) }

    fun shareSong() {
        if (isSharing) return
        isSharing = true
        coroutineScope.launch {
            try {
                shareSongCard(context, song, selectedChartType, selectedDiff, currentChart, userScore)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w("SongDetailScreen", "Could not share song card", error)
                onMessage("无法分享曲目图片，请重试")
            } finally {
                isSharing = false
            }
        }
    }

    val diffCardBg = if (SongTheme.colors.isDark) {
        selectedDiff.color.copy(alpha = 0.10f)
    } else {
        when (selectedDiff) {
            Difficulty.BASIC -> Color(0xFFF0FDF4)
            Difficulty.ADVANCED -> Color(0xFFFFFBEB)
            Difficulty.EXPERT -> Color(0xFFFFF1F2)
            Difficulty.MASTER -> Color(0xFFFAF5FF)
            Difficulty.REMASTER -> Color(0xFFFDF4FF)
            Difficulty.UTAGE -> Color(0xFFFDF4FF)
        }
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(SongTheme.colors.bgApp)
    ) {
        // Top Nav Bar
        SongDetailTopAppBar(
            onBackClick = onBack,
            onShareClick = { shareSong() }
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(detailScroll)
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Song Hero Section
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SongTheme.colors.bgCard)
                    .border(1.dp, SongTheme.colors.border, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Jacket & ID Column
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SongCoverImage(
                        songId = song.id,
                        disabled = song.disabled,
                        modifier = Modifier.size(80.dp),
                        shape = RoundedCornerShape(12.dp),
                        fallbackColor = song.jacketBgColor,
                        fallbackText = "🎵"
                    )

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(SongTheme.colors.bgCardSub)
                            .border(1.dp, SongTheme.colors.border, RoundedCornerShape(6.dp))
                            .clickable { copyToClipboard("歌曲ID", song.id) }
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "#${song.id}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = SongTheme.colors.textMuted
                        )
                        Text(
                            text = "📋",
                            fontSize = 9.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                // Hero Meta Col
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { copyToClipboard("曲名", song.title) },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = song.title,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Black,
                            color = SongTheme.colors.textMain,
                            maxLines = 1,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .basicMarquee(iterations = Int.MAX_VALUE)
                        )
                    }
                    MetaLineItem(label = "类别", value = song.genre, barColor = selectedDiff.color)
                    MetaLineItem(label = "BPM", value = "${song.bpm}", barColor = selectedDiff.color)
                    MetaLineItem(label = "版本", value = song.version, barColor = selectedDiff.color)
                    MetaLineItem(label = "曲师", value = song.artist, barColor = selectedDiff.color)
                }
            }

            // 2. Type & Source Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Chart Type Segment
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(SongTheme.colors.bgCard)
                        .border(1.dp, SongTheme.colors.border, RoundedCornerShape(8.dp))
                        .padding(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    listOf(ChartType.STANDARD to "标准", ChartType.DX to "DX")
                        .filter { song.hasChartType(it.first) || song.charts.isEmpty() }
                        .ifEmpty { listOf(ChartType.STANDARD to "标准", ChartType.DX to "DX") }
                        .forEach { (type, label) ->
                        val isSelected = selectedChartType == type
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (isSelected) selectedDiff.color else Color.Transparent)
                                .clickable { viewModel.setChartType(song, type) }
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = label,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) Color.White else SongTheme.colors.textMuted
                            )
                        }
                    }
                }

                ScoreSourceDropdown(
                    selected = uiState.selectedSource,
                    sources = uiState.selectableSources,
                    switching = uiState.switchingSource,
                    onSelect = { viewModel.selectSource(it, onMessage) }
                )
            }

            // 3. Difficulty Selector Cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val diffs = listOf(
                    Difficulty.BASIC to "Basic",
                    Difficulty.ADVANCED to "Advan",
                    Difficulty.EXPERT to "Expert",
                    Difficulty.MASTER to "Master",
                    Difficulty.REMASTER to "Re:MAS"
                )
                diffs.forEach { (diff, shortLabel) ->
                    val chart = song.chart(selectedChartType, diff)
                    val exists = chart != null
                    val isSelected = selectedDiff == diff && exists
                    val levelStr = chart?.level ?: "—"

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .alpha(if (exists) 1f else 0.4f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) diff.color else SongTheme.colors.bgCard)
                            .border(
                                1.dp,
                                if (isSelected) diff.color else SongTheme.colors.border,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable(enabled = exists) { viewModel.setDifficulty(song, diff) }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = shortLabel,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isSelected) Color.White else diff.color
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = levelStr,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) Color.White else diff.color
                            )
                        }
                    }
                }
            }

            // 4. Chart Specs & Notes Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SongTheme.colors.bgCard)
                    .border(1.dp, SongTheme.colors.border, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Metrics Row 1
                Row(modifier = Modifier.fillMaxWidth()) {
                    SpecColumn(
                        label = "官方定数",
                        value = "${currentChart?.officialConstant ?: "—"}",
                        modifier = Modifier.weight(1f)
                    )

                    val delta = BigDecimal.valueOf(currentChart?.officialConstant?: 0.0)
                        .minus(BigDecimal.valueOf(currentChart?.fitConstant ?: 0.0).setScale(2,
                            RoundingMode.CEILING))
                    val sign = if(delta < BigDecimal.ZERO) "+" else "-"
                    val fitStr = if (currentChart != null) {
                        String.format(Locale.getDefault(),"%.2f (%s%.2f)",currentChart.fitConstant,sign,delta.abs())
                    } else "—"
                    SpecColumn(
                        label = "拟合难度",
                        value = fitStr,
                        valueColor = selectedDiff.color,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Metrics Row 2
                Row(modifier = Modifier.fillMaxWidth()) {
                    val charter = currentChart?.charter?.ifBlank { "-" } ?: "-"
                    SpecColumn(
                        label = "谱面谱师",
                        value = charter,
                        onClick = { copyToClipboard("谱师", charter) },
                        modifier = Modifier.weight(1f)
                    )
                    SpecColumn(
                        label = "平均达成率",
                        value = currentChart?.avgAchievement?.takeIf { it > 0 }?.let { "%.2f%%".format(it) } ?: "—",
                        modifier = Modifier.weight(1f)
                    )
                }

                // Notes Distribution
                val notes = currentChart?.notes ?: NoteDistribution()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    NoteCountItem("TAP", "${notes.tap}", Modifier.weight(1f))
                    NoteCountItem("HOLD", "${notes.hold}", Modifier.weight(1f))
                    NoteCountItem("SLIDE", "${notes.slide}", Modifier.weight(1f))
                    NoteCountItem("BREAK", "${notes.breakCount}", Modifier.weight(1f))
                    NoteCountItem("TOUCH", "${notes.touch}", Modifier.weight(1f))
                }
            }

            // 5. Player Best Score Section
            if (userScore != null && userScore.isPlayed) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(SongTheme.colors.bgCard)
                        .border(1.dp, SongTheme.colors.border, RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "玩家最佳成绩",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = SongTheme.colors.textMain
                    )

                    // Score Display Box
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(diffCardBg)
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "历史最佳达成率",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                color = SongTheme.colors.textMuted
                            )
                            Text(
                                text = String.format("%.4f%%", userScore.achievement),
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                color = selectedDiff.color
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "DX Rating:",
                                    fontSize = 10.sp,
                                    color = SongTheme.colors.textSubtle
                                )
                                Text(
                                    text = "${userScore.rating}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SongTheme.colors.textMain
                                )
                                userScore.playCount?.let { count ->
                                    Text(text = "·", fontSize = 10.sp, color = SongTheme.colors.textSubtle)
                                    Text(
                                        text = "游玩次数:",
                                        fontSize = 10.sp,
                                        color = SongTheme.colors.textMuted
                                    )
                                    Text(
                                        text = "$count 次",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SongTheme.colors.textMain
                                    )
                                }
                            }
                        }

                        AssetRankBadge(
                            rank = userScore.rank,
                            modifier = Modifier
                                .width(60.dp)
                                .height(28.dp)
                        )
                    }

                    // Medals Strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(SongTheme.colors.bgCardSub)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        // FC Medal Group
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            AssetFcMedalBadge(
                                medal = userScore.comboMedal,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (userScore.comboMedal != ComboMedal.NONE) userScore.comboMedal.label else "—",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = SongTheme.colors.textMain
                            )
                        }

                        // Sync Medal Group
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            AssetSyncMedalBadge(
                                medal = userScore.syncMedal,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (userScore.syncMedal != SyncMedal.NONE) userScore.syncMedal.label else "—",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = selectedDiff.color
                            )
                        }

                        // DX Score Stars Group
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (userScore.dxStars > 0) {
                                AssetDxStarsBadge(
                                    stars = userScore.dxStars,
                                    modifier = Modifier.height(13.dp)
                                )
                            }
                            Text(
                                text = String.format("%,d", userScore.dxScore),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = SongTheme.colors.textMain
                            )
                            Text(
                                text = "/ ${userScore.maxDxScore}",
                                fontSize = 10.sp,
                                color = SongTheme.colors.textMuted
                            )
                        }
                    }
                }
            }

            // 6. Tolerance Section
            val notesCounts = remember(currentChart) {
                NoteCounts(
                    tap = currentChart?.notes?.tap ?: 0,
                    hold = currentChart?.notes?.hold ?: 0,
                    slide = currentChart?.notes?.slide ?: 0,
                    touch = currentChart?.notes?.touch ?: 0,
                    breakCount = currentChart?.notes?.breakCount ?: 0
                )
            }
            val totalWeight = remember(notesCounts) {
                AchievementCalculator.calcTotal(notesCounts)
            }
            val breakCount = notesCounts.breakCount

            val tol100 = remember(totalWeight, breakCount) {
                if (totalWeight > 0 && breakCount > 0) {
                    val t = AchievementCalculator.calcTapGreatTolerance(101.0, totalWeight)
                    if (t.achievable) t.tolerance.toString() else "不可达"
                } else "-"
            }
            val tol80 = remember(totalWeight, breakCount) {
                if (totalWeight > 0 && breakCount > 0) {
                    val cp = Math.round(breakCount * 0.8).toInt()
                    val pf = breakCount - cp
                    val bonus = (cp * 1.0 + pf * 0.75) / breakCount
                    val startAch = Math.round((100.0 + bonus) * 10000.0) / 10000.0
                    val t = AchievementCalculator.calcTapGreatTolerance(startAch, totalWeight)
                    if (t.achievable) t.tolerance.toString() else "不可达"
                } else "-"
            }
            val tol50 = remember(totalWeight, breakCount) {
                if (totalWeight > 0 && breakCount > 0) {
                    val cp = Math.round(breakCount * 0.5).toInt()
                    val pf = breakCount - cp
                    val bonus = (cp * 1.0 + pf * 0.75) / breakCount
                    val startAch = Math.round((100.0 + bonus) * 10000.0) / 10000.0
                    val t = AchievementCalculator.calcTapGreatTolerance(startAch, totalWeight)
                    if (t.achievable) t.tolerance.toString() else "不可达"
                } else "-"
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SongTheme.colors.bgCard)
                    .border(1.dp, SongTheme.colors.border, RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "绝赞鸟加容错",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = SongTheme.colors.textMain
                    )

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(SongTheme.colors.primary.copy(alpha = 0.12f))
                            .clickable { showAchievementCalculatorSheet = true }
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(text = "🧮", fontSize = 10.sp)
                        Text(text = "达成率计算器", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = SongTheme.colors.primary)
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ToleranceRow(badgeText = "绝赞全大", ratioText = "(100% 大P)", valueText = tol100)
                    ToleranceRow(badgeText = "绝赞 80% 大", ratioText = "(80% 大P)", valueText = tol80)
                    ToleranceRow(badgeText = "绝赞 50% 大", ratioText = "(50% 大P)", valueText = tol50)
                }
            }

            // 7. Aliases & Tags Section
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Aliases Card
                val aliasList = song.aliases
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(SongTheme.colors.bgCard)
                        .border(1.dp, SongTheme.colors.border, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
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
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color(0xFF10B981))
                            )
                            Text(
                                text = "曲目别名",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = SongTheme.colors.textMain
                            )
                        }
                        Text(
                            text = "${aliasList.size} 个常用别名",
                            fontSize = 10.sp,
                            color = SongTheme.colors.textMuted
                        )
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        aliasList.take(5).forEach { alias ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(SongTheme.colors.bgCardSub)
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = alias,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = SongTheme.colors.textMain
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "谱面标签",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = SongTheme.colors.textMuted,
                    modifier = Modifier.padding(start = 2.dp, top = 2.dp)
                )

                if (chartTagGroups.isEmpty()) {
                    Text(
                        text = "暂无标签信息",
                        fontSize = 12.sp,
                        color = SongTheme.colors.textSubtle,
                        modifier = Modifier.padding(start = 2.dp, bottom = 4.dp)
                    )
                } else {
                    chartTagGroups.forEach { (group, tags) ->
                        CategoryTagCard(
                            title = group.name,
                            dotColor = hexColor(group.color),
                            chipBg = hexColor(group.color).copy(alpha = 0.15f),
                            chipTextCol = SongTheme.colors.textMain,
                            tags = tags,
                            onTagClick = { selectedTag = it }
                        )
                    }
                }
            }

            // 8. Bottom Action Button
            Button(
                onClick = { showMoreActionsSheet = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .padding(bottom = 4.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = selectedDiff.color)
            ) {
                Text(
                    text = "更多操作",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }

        if (showMoreActionsSheet) {
            MoreActionsBottomSheet(
                song = song,
                chart = currentChart,
                collections = collections,
                onDismiss = { showMoreActionsSheet = false },
                onOpenCalculator = { showAchievementCalculatorSheet = true },
                onOpenChartPreview = { showMoreActionsSheet = false; showChartPreview = true },
                onViewLevelHistory = { showLevelHistorySheet = true },
                onAddToCollection = { col ->
                    currentChart?.let { chart ->
                        viewModel.addScoreToCollection(col.name, song, chart)?.let(onMessage)
                    }
                },
                onCopyInfo = {
                    val info = "${song.title} [${selectedDiff.fullName} ${currentChart?.level ?: ""}] 定数: ${currentChart?.officialConstant ?: ""} 谱师: ${currentChart?.charter ?: "无"} 物量: ${currentChart?.notes?.totalNotes ?: 0}"
                    copyToClipboard("谱面信息", info)
                },
                onViewTags = {
                    val names = chartTagGroups.flatMap { it.second }.map { it.name }
                    if (names.isNotEmpty()) {
                        copyToClipboard("谱面标签", names.joinToString(", "))
                    } else {
                        Toast.makeText(context, "当前谱面暂无标签", Toast.LENGTH_SHORT).show()
                    }
                },
                onShare = { shareSong() }
            )
        }

        selectedTag?.let { tag ->
            AlertDialog(
                onDismissRequest = { selectedTag = null },
                title = { Text(tag.name) },
                text = { Text(tag.description.ifBlank { "暂无说明" }) },
                confirmButton = {
                    TextButton(onClick = { selectedTag = null }) { Text("关闭") }
                }
            )
        }

        if (showLevelHistorySheet) {
            val history = remember(tagIndex, song.id, currentChart) {
                viewModel.chartLevelHistory(tagIndex, song, currentChart)
            }
            LevelHistoryBottomSheet(
                song = song,
                chart = currentChart,
                history = history,
                hasSnapshot = tagIndex.isDxRatingSnapshot,
                onDismiss = { showLevelHistorySheet = false }
            )
        }

        if (showAchievementCalculatorSheet) {
            AchievementCalculatorBottomSheet(
                song = song,
                chart = currentChart,
                onDismiss = { showAchievementCalculatorSheet = false }
            )
        }

    }
}

@Composable
private fun ScoreSourceDropdown(
    selected: ScoreSource,
    sources: List<ScoreSource>,
    switching: Boolean,
    onSelect: (ScoreSource) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(SongTheme.colors.bgCard)
                .border(1.dp, SongTheme.colors.border, RoundedCornerShape(8.dp))
                .clickable(enabled = sources.isNotEmpty() && !switching) { expanded = true }
                .heightIn(min = 32.dp)
                .padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("数据源:", fontSize = 11.sp, color = SongTheme.colors.textMuted)
            Text(
                text = when {
                    sources.isEmpty() -> "无成绩源"
                    selected !in sources -> "未选择"
                    else -> DataSourceRegistry.sourceLabel(selected)
                },
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = SongTheme.colors.textMain
            )
            if (sources.isNotEmpty()) Text("⌄", fontSize = 10.sp, color = SongTheme.colors.textMuted)
        }
        DropdownMenu(expanded = expanded && sources.isNotEmpty(), onDismissRequest = { expanded = false }) {
            sources.forEach { source ->
                DropdownMenuItem(
                    text = { Text(DataSourceRegistry.sourceLabel(source)) },
                    trailingIcon = if (source == selected) {
                        { Text("✓", color = SongTheme.colors.primary) }
                    } else null,
                    onClick = {
                        expanded = false
                        onSelect(source)
                    }
                )
            }
        }
    }
}

@Composable
private fun ToleranceRow(
    badgeText: String,
    ratioText: String,
    valueText: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(SongTheme.colors.bgCardSub)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFFFCE7F3))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = badgeText,
                    color = Color(0xFFBE185D),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = ratioText,
                color = SongTheme.colors.textSubtle,
                fontSize = 11.sp
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = valueText,
                color = Color(0xFFDB2777),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "个粉",
                color = SongTheme.colors.textMuted,
                fontSize = 11.sp
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryTagCard(
    title: String,
    dotColor: Color,
    chipBg: Color,
    chipTextCol: Color,
    tags: List<TagItem>,
    onTagClick: (TagItem) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SongTheme.colors.bgCard)
            .border(1.dp, SongTheme.colors.border, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(dotColor)
            )
            Text(
                text = title,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = SongTheme.colors.textMain
            )
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            tags.forEach { tag ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(chipBg)
                        .clickable { onTagClick(tag) }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = tag.name,
                        color = chipTextCol,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun MetaLineItem(
    label: String,
    value: String,
    barColor: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(text = "▮", fontSize = 10.sp, color = barColor)
        Text(text = "$label:", fontSize = 10.sp, color = SongTheme.colors.textMuted)
        Text(text = value, fontSize = 10.sp, fontWeight = FontWeight.Medium, color = SongTheme.colors.textMain)
    }
}

@Composable
private fun SpecColumn(
    label: String,
    value: String,
    valueColor: Color? = null,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .then(
                if (onClick != null) {
                    Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onClick)
                } else Modifier
            )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(text = label, fontSize = 10.sp, color = SongTheme.colors.textMuted)
            if (onClick != null) {
                Text(text = "📋", fontSize = 9.sp)
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = valueColor ?: SongTheme.colors.textMain,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun NoteCountItem(
    label: String,
    count: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(SongTheme.colors.bgCardSub)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = label, fontSize = 9.sp, fontWeight = FontWeight.Medium, color = SongTheme.colors.textMuted)
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = count, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = SongTheme.colors.textMain)
    }
}

private fun hexColor(hex: String): Color = try {
    Color(android.graphics.Color.parseColor(hex))
} catch (_: Exception) {
    Color(0xFF94A3B8)
}
