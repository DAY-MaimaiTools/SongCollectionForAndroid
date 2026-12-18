package com.day.songcollection.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.day.songcollection.data.*
import com.day.songcollection.model.*
import com.day.songcollection.theme.SongTheme
import com.day.songcollection.ui.components.*
import com.day.songcollection.viewmodel.PlateViewModel
import java.util.Locale

@Composable
fun PlateScreen(
    viewModel: PlateViewModel,
    onSelectSong: (Song, ChartType, Difficulty) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    val progress by viewModel.progress.collectAsState()
    val tableGroups by viewModel.tableGroups.collectAsState()

    val selectedVersion = uiState.selectedVersion
    val availableKinds = remember(selectedVersion?.key) {
        PlateKind.availableFor(selectedVersion?.key ?: "")
    }
    val collapsedGroups = remember { mutableStateMapOf<String, Boolean>() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(SongTheme.colors.bgApp)
    ) {
        // Top App Bar
        PlateTopAppBar(
            version = selectedVersion,
            kind = uiState.selectedKind,
            onVersionClick = { viewModel.showVersionPicker(true) }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 1. Selector Card: Version, Kind, Difficulty
            item(key = "selector_card") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(SongTheme.colors.bgCard)
                        .border(1.dp, SongTheme.colors.border, RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Row 1: Version & Kind
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Version Pill Button
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(SongTheme.colors.primary.copy(alpha = 0.12f))
                                .border(1.dp, SongTheme.colors.primary.copy(alpha = 0.3f), RoundedCornerShape(10.dp))
                                .clickable { viewModel.showVersionPicker(true) }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "版本",
                                    fontSize = 10.sp,
                                    color = SongTheme.colors.textMuted
                                )
                                Text(
                                    text = selectedVersion?.displayTitle ?: "选择版本",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SongTheme.colors.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "▼",
                                fontSize = 10.sp,
                                color = SongTheme.colors.primary
                            )
                        }

                        // Kind Chips (将、神、舞舞、极)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            availableKinds.forEach { kind ->
                                val selected = uiState.selectedKind == kind
                                Column(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (selected) SongTheme.colors.primary else SongTheme.colors.bgCardSub
                                        )
                                        .border(
                                            1.dp,
                                            if (selected) SongTheme.colors.primary else SongTheme.colors.border,
                                            RoundedCornerShape(10.dp)
                                        )
                                        .clickable { viewModel.selectKind(kind) }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = kind.label,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) Color.White else SongTheme.colors.textMain
                                    )
                                    Text(
                                        text = kind.hint,
                                        fontSize = 9.sp,
                                        color = if (selected) Color.White.copy(alpha = 0.85f) else SongTheme.colors.textMuted
                                    )
                                }
                            }
                        }
                    }

                    // Row 2: Difficulty Filter
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val allSelected = uiState.selectedDifficulty == null
                        DifficultyFilterChip(
                            label = "全部",
                            color = SongTheme.colors.primary,
                            selected = allSelected,
                            onClick = { viewModel.selectDifficulty(null) }
                        )
                        val diffList = buildList {
                            add(Difficulty.BASIC)
                            add(Difficulty.ADVANCED)
                            add(Difficulty.EXPERT)
                            add(Difficulty.MASTER)
                            if (selectedVersion?.withReMaster == true) add(Difficulty.REMASTER)
                        }
                        diffList.forEach { diff ->
                            DifficultyFilterChip(
                                label = diff.fullName,
                                color = diff.color,
                                selected = uiState.selectedDifficulty == diff,
                                onClick = { viewModel.selectDifficulty(diff) }
                            )
                        }
                    }
                }
            }

            // 2. Progress Card (inspired by UsagiCard PlateSummary)
            progress?.let { prog ->
                item(key = "progress_card") {
                    PlateSummaryCard(
                        progress = prog,
                        selectedDifficulty = uiState.selectedDifficulty,
                        onSelectDifficulty = { viewModel.selectDifficulty(it) }
                    )
                }
            }

            // 3. Options Row (Level/Constant + Hide Completed)
            item(key = "options_row") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(SongTheme.colors.bgCard)
                        .border(1.dp, SongTheme.colors.border, RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left: Group Mode (按 Level / 按定数)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PlateGroupMode.entries.forEach { mode ->
                            val selected = uiState.groupMode == mode
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) SongTheme.colors.primary else SongTheme.colors.bgCardSub)
                                    .border(
                                        1.dp,
                                        if (selected) SongTheme.colors.primary else SongTheme.colors.border,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .clickable { viewModel.setGroupMode(mode) }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = mode.label,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) Color.White else SongTheme.colors.textMuted
                                )
                            }
                        }
                    }

                    // Right: Hide Completed Toggle
                    val hide = uiState.hideCompleted
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (hide) SongTheme.colors.primary.copy(alpha = 0.12f) else SongTheme.colors.bgCardSub)
                            .border(
                                1.dp,
                                if (hide) SongTheme.colors.primary else SongTheme.colors.border,
                                RoundedCornerShape(16.dp)
                            )
                            .clickable { viewModel.toggleHideCompleted() }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(if (hide) SongTheme.colors.primary else SongTheme.colors.border),
                            contentAlignment = Alignment.Center
                        ) {
                            if (hide) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(10.dp)
                                )
                            }
                        }
                        Text(
                            text = "隐藏已完成",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (hide) SongTheme.colors.primary else SongTheme.colors.textMuted
                        )
                    }
                }
            }

            // 4. Song Grid / Empty State
            if (progress != null && progress!!.totalSongCount == 0) {
                item(key = "empty_version") {
                    EmptyPlateCard(
                        title = "该版本暂无谱面数据",
                        actionText = null,
                        onAction = null
                    )
                }
            } else if (tableGroups.isEmpty() && progress != null) {
                item(key = "all_done") {
                    EmptyPlateCard(
                        title = if (uiState.selectedDifficulty == null) "已全部完成，恭喜！" else "该难度已全部达成，恭喜！",
                        actionText = if (uiState.hideCompleted) "显示已完成" else null,
                        onAction = if (uiState.hideCompleted) { { viewModel.toggleHideCompleted() } } else null
                    )
                }
            } else {
                items(
                    items = tableGroups,
                    key = { it.label }
                ) { group ->
                    val isCollapsed = collapsedGroups[group.label] == true
                    PlateGroupCard(
                        group = group,
                        kind = uiState.selectedKind,
                        filtered = uiState.selectedDifficulty != null,
                        collapsed = isCollapsed,
                        onToggleCollapse = { collapsedGroups[group.label] = !isCollapsed },
                        onSelectItem = { item ->
                            val song = viewModel.resolveSongForDetail(
                                item.songEntry.song.id,
                                item.chart.chartType,
                                item.chart.difficulty
                            )
                            if (song != null) {
                                onSelectSong(song.first, item.chart.chartType, song.second)
                            }
                        }
                    )
                }
            }
        }
    }

    if (uiState.showVersionPicker) {
        PlateVersionPickerDialog(
            versions = uiState.versionOptions,
            selected = selectedVersion,
            onSelect = { viewModel.selectVersion(it) },
            onDismiss = { viewModel.showVersionPicker(false) }
        )
    }
}

@Composable
private fun PlateTopAppBar(
    version: PlateVersionOption?,
    kind: PlateKind,
    onVersionClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "完成表",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = SongTheme.colors.textMain
        )

        if (version != null) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(SongTheme.colors.bgCard)
                    .border(1.dp, SongTheme.colors.border, RoundedCornerShape(16.dp))
                    .clickable(onClick = onVersionClick)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "${version.key}${kind.label}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = SongTheme.colors.primary
                )
                Text(
                    text = "· ${version.subtitle}",
                    fontSize = 11.sp,
                    color = SongTheme.colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun DifficultyFilterChip(
    label: String,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) color else SongTheme.colors.bgCardSub)
            .border(1.dp, if (selected) color else SongTheme.colors.border, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = if (selected) Color.White else SongTheme.colors.textMuted
        )
    }
}

@Composable
private fun PlateSummaryCard(
    progress: PlateProgressResult,
    selectedDifficulty: Difficulty?,
    onSelectDifficulty: (Difficulty) -> Unit
) {
    val activeStat = remember(progress, selectedDifficulty) {
        if (selectedDifficulty == null) {
            progress.allDoneCount to progress.totalSongCount
        } else {
            val stat = progress.levels.firstOrNull { it.difficulty == selectedDifficulty }
            (stat?.done ?: 0) to (stat?.total ?: 0)
        }
    }
    val done = activeStat.first
    val total = activeStat.second
    val ratio = if (total > 0) done.toFloat() / total else 0f
    val pctText = String.format(Locale.US, "%.2f%%", ratio * 100f)
    val completed = total > 0 && done == total

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SongTheme.colors.bgCard)
            .border(1.dp, SongTheme.colors.border, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${if (progress.version.withReMaster) "旧框全曲" else "版本牌子"} · 全谱面 ${progress.kind.hint}",
                    fontSize = 11.sp,
                    color = SongTheme.colors.textMuted
                )
                Text(
                    text = "${progress.version.label} · ${progress.kind.label}牌",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = SongTheme.colors.textMain
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                if (completed) {
                    Text(
                        text = "COMPLETED!",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black,
                        color = Color(0xFF10B981)
                    )
                } else {
                    Text(
                        text = "$done / $total 首",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = SongTheme.colors.textMain
                    )
                }
                Text(
                    text = if (selectedDifficulty == null) pctText else "$pctText · ${selectedDifficulty.fullName}",
                    fontSize = 11.sp,
                    color = SongTheme.colors.textMuted
                )
            }
        }

        // Progress Bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(SongTheme.colors.bgCardSub)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(ratio.coerceIn(0f, 1f))
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(SongTheme.colors.primary, Color(0xFF8B5CF6))
                        )
                    )
            )
        }

        // Per-difficulty mini stat cards
        if (progress.levels.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                progress.levels.forEach { stat ->
                    val isActive = selectedDifficulty == stat.difficulty
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (isActive) stat.difficulty.color.copy(alpha = 0.14f) else SongTheme.colors.bgCardSub
                            )
                            .border(
                                width = if (isActive) 1.5.dp else 1.dp,
                                color = if (isActive) stat.difficulty.color else stat.difficulty.color.copy(alpha = 0.35f),
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable { onSelectDifficulty(stat.difficulty) }
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stat.difficulty.shortName,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = stat.difficulty.color
                            )
                            if (stat.done == stat.total && stat.total > 0) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = Color(0xFF10B981),
                                    modifier = Modifier.size(11.dp)
                                )
                            }
                        }
                        Text(
                            text = "${stat.done}/${stat.total}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = SongTheme.colors.textMain
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(SongTheme.colors.border)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(stat.percent.coerceIn(0f, 1f))
                                    .background(stat.difficulty.color)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlateGroupCard(
    group: PlateTableGroup,
    kind: PlateKind,
    filtered: Boolean,
    collapsed: Boolean,
    onToggleCollapse: () -> Unit,
    onSelectItem: (PlateTableItem) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SongTheme.colors.bgCard)
            .border(1.dp, SongTheme.colors.border, RoundedCornerShape(14.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Group Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleCollapse),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = group.label,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black,
                    color = SongTheme.colors.textMain
                )
                Text(
                    text = "${group.doneCount}/${group.totalCount} 首",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = SongTheme.colors.textMuted
                )
            }
            Icon(
                imageVector = if (collapsed) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowUp,
                contentDescription = if (collapsed) "展开" else "收起",
                tint = SongTheme.colors.textMuted,
                modifier = Modifier.size(18.dp)
            )
        }

        AnimatedVisibility(visible = !collapsed) {
            val columns = 5
            val rows = remember(group.items) { group.items.chunked(columns) }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                rows.forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        rowItems.forEach { item ->
                            PlateSongCell(
                                item = item,
                                kind = kind,
                                filtered = filtered,
                                onClick = { onSelectItem(item) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(columns - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlateSongCell(
    item: PlateTableItem,
    kind: PlateKind,
    filtered: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val chart = item.chart
    val score = chart.score
    val borderColor = if (filtered) chart.difficulty.color else {
        if (item.done) Color(0xFF10B981) else SongTheme.colors.border
    }

    val hasCenterOverlay = if (filtered && score != null && score.isPlayed) {
        when (kind) {
            PlateKind.JIANG -> true
            PlateKind.JI, PlateKind.SHEN -> comboOf(score.fc) != ComboMedal.NONE
            PlateKind.WUWU -> syncOf(score.fs) != SyncMedal.NONE
        }
    } else {
        false
    }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(8.dp))
            .border(1.5.dp, borderColor.copy(alpha = 0.85f), RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
    ) {
        SongCoverImage(
            songId = chart.song.id.toString(),
            disabled = chart.song.disabled,
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(8.dp)
        )

        // 仅在曲绘中央实际叠加成绩图标时添加半透明遮罩，未叠加图标时保持曲绘原亮度
        if (hasCenterOverlay) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.38f))
            )
        }

        if (hasCenterOverlay && score != null) {
            // Center status icon based on plate kind
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                when (kind) {
                    PlateKind.JIANG -> {
                        val rank = Rank.fromRateType(score.rateType) ?: Rank.fromAchievement(score.achievements)
                        AssetRankBadge(
                            rank = rank,
                            modifier = Modifier
                                .fillMaxWidth(0.8f)
                                .height(22.dp)
                        )
                    }
                    PlateKind.JI, PlateKind.SHEN -> {
                        val medal = comboOf(score.fc)
                        if (medal != ComboMedal.NONE) {
                            AssetFcMedalBadge(
                                medal = medal,
                                modifier = Modifier
                                    .fillMaxWidth(0.75f)
                                    .height(22.dp)
                            )
                        }
                    }
                    PlateKind.WUWU -> {
                        val medal = syncOf(score.fs)
                        if (medal != SyncMedal.NONE) {
                            AssetSyncMedalBadge(
                                medal = medal,
                                modifier = Modifier
                                    .fillMaxWidth(0.75f)
                                    .height(22.dp)
                            )
                        }
                    }
                }
            }
        }

        // Top-right check mark when qualified in single-difficulty mode
        if (filtered && chart.qualified) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(16.dp)
                    .clip(RoundedCornerShape(bottomStart = 6.dp))
                    .background(Color(0xFF10B981)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "已达成",
                    tint = Color.White,
                    modifier = Modifier.size(11.dp)
                )
            }
        }

        // Bottom difficulty completion bars when showing all difficulties
        if (!filtered) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.6f))
                    .padding(horizontal = 2.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                item.songEntry.charts.forEach { part ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(5.dp)
                            .clip(RoundedCornerShape(1.dp))
                            .then(
                                if (part.qualified) {
                                    Modifier.background(part.difficulty.color)
                                } else {
                                    Modifier.border(1.dp, part.difficulty.color.copy(alpha = 0.85f), RoundedCornerShape(1.dp))
                                }
                            )
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyPlateCard(
    title: String,
    actionText: String?,
    onAction: (() -> Unit)?
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SongTheme.colors.bgCard)
            .border(1.dp, SongTheme.colors.border, RoundedCornerShape(14.dp))
            .padding(vertical = 28.dp, horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = SongTheme.colors.textMain
        )
        if (actionText != null && onAction != null) {
            Text(
                text = actionText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = SongTheme.colors.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(SongTheme.colors.primary.copy(alpha = 0.12f))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun PlateVersionPickerDialog(
    versions: List<PlateVersionOption>,
    selected: PlateVersionOption?,
    onSelect: (PlateVersionOption) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SongTheme.colors.bgCard,
        title = {
            Text(
                text = "选择版本",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = SongTheme.colors.textMain
            )
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(versions, key = { it.key + it.startVersion }) { version ->
                    val isSelected = selected?.key == version.key
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (isSelected) SongTheme.colors.primary.copy(alpha = 0.12f)
                                else SongTheme.colors.bgCardSub
                            )
                            .border(
                                1.dp,
                                if (isSelected) SongTheme.colors.primary else SongTheme.colors.border,
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { onSelect(version) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${version.key} · ${version.label}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) SongTheme.colors.primary else SongTheme.colors.textMain
                            )
                            Text(
                                text = version.subtitle,
                                fontSize = 11.sp,
                                color = SongTheme.colors.textMuted
                            )
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = SongTheme.colors.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("关闭", color = SongTheme.colors.primary)
            }
        }
    )
}
