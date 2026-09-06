package com.day.songcollection.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.day.songcollection.model.*
import com.day.songcollection.theme.SongTheme
import com.day.songcollection.viewmodel.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilterBottomSheet(
    filterState: FilterState,
    viewModel: MainViewModel? = null,
    matchCount: Int = 42,
    onDismiss: () -> Unit,
    onApply: (FilterState) -> Unit,
    onReset: () -> Unit
) {
    var currentFilter by remember(filterState) { mutableStateOf(filterState) }
    var minVal by remember(filterState) { mutableFloatStateOf(filterState.minConstant) }
    var maxVal by remember(filterState) { mutableFloatStateOf(filterState.maxConstant) }
    var showMapSelectorDialog by remember { mutableStateOf(false) }

    val rawGenres = viewModel?.genres?.collectAsState()?.value ?: emptyList()
    val rawVersions = viewModel?.versions?.collectAsState()?.value ?: emptyList()
    val rawMapRegions = viewModel?.mapRegions?.collectAsState()?.value ?: emptyList()

    val genreList = remember(rawGenres) {
        if (rawGenres.isNotEmpty()) {
            listOf("全部" to "全部") + rawGenres.map { it.label to it.value }
        } else {
            listOf(
                "全部" to "全部",
                "舞萌" to "maimai",
                "流行＆动漫" to "POPSアニメ",
                "其它游戏" to "ゲームバラエティ",
                "niconico" to "niconicoボーカロイド",
                "东方Project" to "東方Project",
                "音击中二" to "オンゲキCHUNITHM",
                "宴会场" to "宴会場"
            )
        }
    }

    val (vRow1, vRow2) = remember(rawVersions) { rawVersions.splitVersionRows() }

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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(text = "⚙", fontSize = 16.sp)
                    Text(
                        text = "高级筛选与多维检索",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = SongTheme.colors.textMain
                    )
                    if (currentFilter.activeCount > 0) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(SongTheme.colors.primary.copy(alpha = 0.15f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "${currentFilter.activeCount}项生效",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = SongTheme.colors.primary
                            )
                        }
                    }
                }

                Text(
                    text = "重置所有",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = SongTheme.colors.primary,
                    modifier = Modifier.clickable {
                        onReset()
                        minVal = 1.0f
                        maxVal = 15.0f
                        currentFilter = FilterState()
                    }
                )
            }

            // Section 1: Difficulty & Constant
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
                    Text(
                        text = "🎯 难度等级 & 谱面定数",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = SongTheme.colors.textMain
                    )
                    Text(
                        text = "范围: ${String.format("%.1f", minVal)} ~ ${String.format("%.1f", maxVal)}",
                        fontSize = 11.sp,
                        color = SongTheme.colors.textMuted
                    )
                }

                // Diff Chips Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val isAllDiff = currentFilter.selectedDifficulty == null
                    FilterChip(
                        label = "全部",
                        selected = isAllDiff,
                        onClick = { currentFilter = currentFilter.copy(selectedDifficulty = null) },
                        modifier = Modifier.weight(1f)
                    )
                    Difficulty.entries.filter { it != Difficulty.UTAGE }.forEach { diff ->
                        val selected = currentFilter.selectedDifficulty == diff
                        FilterChip(
                            label = diff.shortName,
                            selected = selected,
                            badgeColor = diff.color,
                            onClick = {
                                currentFilter = currentFilter.copy(
                                    selectedDifficulty = if (selected) null else diff
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Constant Presets
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val presets = listOf(
                        "13.0+" to (13.0f to 15.0f),
                        "13.7-13.9" to (13.7f to 13.9f),
                        "14.0-14.6" to (14.0f to 14.6f),
                        "14.7-14.9" to (14.7f to 14.9f),
                        "15.0" to (15.0f to 15.0f)
                    )
                    presets.forEach { (label, range) ->
                        val isSelected = minVal == range.first && maxVal == range.second
                        FilterChip(
                            label = label,
                            selected = isSelected,
                            onClick = {
                                minVal = range.first
                                maxVal = range.second
                                currentFilter = currentFilter.copy(minConstant = minVal, maxConstant = maxVal)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Dual Slider Constant
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "自定义双滑条定数:",
                            fontSize = 11.sp,
                            color = SongTheme.colors.textMuted
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(SongTheme.colors.primary.copy(alpha = 0.1f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "${String.format("%.1f", minVal)} ~ ${String.format("%.1f", maxVal)}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = SongTheme.colors.primary
                            )
                        }
                    }

                    RangeSlider(
                        value = minVal..maxVal,
                        onValueChange = { range ->
                            minVal = range.start
                            maxVal = range.endInclusive
                            currentFilter = currentFilter.copy(minConstant = minVal, maxConstant = maxVal)
                        },
                        valueRange = 1.0f..15.0f,
                        steps = 28,
                        colors = SliderDefaults.colors(
                            thumbColor = SongTheme.colors.primary,
                            activeTrackColor = SongTheme.colors.primary
                        )
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        listOf("1.0", "12.0", "13.0", "14.0", "15.0").forEach { label ->
                            Text(text = label, fontSize = 9.sp, color = SongTheme.colors.textSubtle)
                        }
                    }
                }
            }

            // Section 2: Category, Version & Map Region
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(SongTheme.colors.bgCard)
                    .border(1.dp, SongTheme.colors.border, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "🎵 乐曲分类、版本与所属区域",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = SongTheme.colors.textMain
                )

                // Category (Genre) Chips (Horizontal Scrollable)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    genreList.forEach { (label, value) ->
                        val isSelected = (currentFilter.selectedGenre == null && value == "全部") ||
                                currentFilter.selectedGenre == value ||
                                currentFilter.selectedGenre == label

                        FilterChip(
                            label = label,
                            selected = isSelected,
                            onClick = {
                                currentFilter = currentFilter.copy(
                                    selectedGenre = if (value == "全部" || isSelected) null else value
                                )
                            }
                        )
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(text = "版本:", fontSize = 11.sp, color = SongTheme.colors.textMuted)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val allSelected = currentFilter.selectedVersion == null
                        FilterChip(
                            label = "全部",
                            selected = allSelected,
                            onClick = { currentFilter = currentFilter.copy(selectedVersion = null) }
                        )
                        vRow1.forEach { v ->
                            val selected = currentFilter.selectedVersion == v.id
                            FilterChip(
                                label = v.labelFull,
                                selected = selected,
                                onClick = {
                                    currentFilter = currentFilter.copy(
                                        selectedVersion = if (selected) null else v.id
                                    )
                                }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        vRow2.forEach { v ->
                            val selected = currentFilter.selectedVersion == v.id
                            FilterChip(
                                label = v.labelFull,
                                selected = selected,
                                onClick = {
                                    currentFilter = currentFilter.copy(
                                        selectedVersion = if (selected) null else v.id
                                    )
                                }
                            )
                        }
                    }
                }

                // Map Region Section
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "所属区域 (Map):",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = SongTheme.colors.textMuted
                        )
                        Text(
                            text = "支持多选区域标签",
                            fontSize = 9.sp,
                            color = SongTheme.colors.textSubtle
                        )
                    }

                    // Map Combobox Box
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(SongTheme.colors.bgCardSub)
                            .border(1.dp, SongTheme.colors.border, RoundedCornerShape(8.dp))
                            .clickable { showMapSelectorDialog = true }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        if (currentFilter.selectedMapRegions.isEmpty()) {
                            Text(
                                text = "点击选择区域标签 (如 10周年, CHUNITHM...)",
                                fontSize = 11.sp,
                                color = SongTheme.colors.textSubtle
                            )
                        } else {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                currentFilter.selectedMapRegions.forEach { region ->
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(Color(0xFFEFF6FF))
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text(
                                            text = region,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = SongTheme.colors.primary
                                        )
                                        Text(
                                            text = "✕",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = SongTheme.colors.primary,
                                            modifier = Modifier.clickable {
                                                val set = currentFilter.selectedMapRegions.toMutableSet()
                                                set.remove(region)
                                                currentFilter = currentFilter.copy(selectedMapRegions = set)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        Text(
                            text = "▾",
                            fontSize = 12.sp,
                            color = SongTheme.colors.textMuted,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }
                }
            }

            // Section 3: Score, Medals & DX Score
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(SongTheme.colors.bgCard)
                    .border(1.dp, SongTheme.colors.border, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "🏆 DX Score 、连击或同步",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = SongTheme.colors.textMain
                )

                // FC levels
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = "连击:", fontSize = 11.sp, color = SongTheme.colors.textMuted)
                    listOf(ComboMedal.AP_PLUS, ComboMedal.AP, ComboMedal.FC_PLUS, ComboMedal.FC).forEach { medal ->
                        val selected = currentFilter.selectedComboMedals.contains(medal)
                        FilterChip(
                            label = medal.label,
                            selected = selected,
                            onClick = {
                                val set = currentFilter.selectedComboMedals.toMutableSet()
                                if (selected) set.remove(medal) else set.add(medal)
                                currentFilter = currentFilter.copy(selectedComboMedals = set)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Sync levels
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = "同步:", fontSize = 11.sp, color = SongTheme.colors.textMuted)
                    listOf(SyncMedal.FDX_PLUS, SyncMedal.FDX, SyncMedal.FS_PLUS, SyncMedal.FS, SyncMedal.SYNC).forEach { medal ->
                        val selected = currentFilter.selectedSyncMedals.contains(medal)
                        FilterChip(
                            label = medal.label,
                            selected = selected,
                            onClick = {
                                val set = currentFilter.selectedSyncMedals.toMutableSet()
                                if (selected) set.remove(medal) else set.add(medal)
                                currentFilter = currentFilter.copy(selectedSyncMedals = set)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Dx Score 6-Levels Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Dx Score:",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = SongTheme.colors.textMuted
                    )
                    val dxOptions = listOf(5 to "5星", 4 to "4星", 3 to "3星", 2 to "2星", 1 to "1星", 0 to "无")
                    dxOptions.forEach { (stars, label) ->
                        val isSelected = currentFilter.selectedDxStars.contains(stars)
                        val btnBg = if (isSelected) Color(0xFFFEF3C7) else SongTheme.colors.bgCardSub
                        val btnTextCol = if (isSelected) Color(0xFFD97706) else SongTheme.colors.textMuted
                        val btnBorder = if (isSelected) Color(0xFFF59E0B) else SongTheme.colors.border

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(4.dp))
                                .background(btnBg)
                                .border(1.dp, btnBorder, RoundedCornerShape(4.dp))
                                .clickable {
                                    val set = currentFilter.selectedDxStars.toMutableSet()
                                    if (isSelected) set.remove(stars) else set.add(stars)
                                    currentFilter = currentFilter.copy(selectedDxStars = set)
                                }
                                .padding(vertical = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                fontSize = 9.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = btnTextCol
                            )
                        }
                    }
                }
            }

            // Section 4: Chart Type & Unplayed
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
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = "⚙️ 谱面类型:", fontSize = 11.sp, color = SongTheme.colors.textMuted)
                    listOf(ChartType.DX, ChartType.STANDARD, ChartType.UTAGE).forEach { type ->
                        val selected = currentFilter.selectedChartTypes.contains(type)
                        FilterChip(
                            label = type.label,
                            selected = selected,
                            onClick = {
                                val set = currentFilter.selectedChartTypes.toMutableSet()
                                if (selected) set.remove(type) else set.add(type)
                                currentFilter = currentFilter.copy(selectedChartTypes = set)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "包含未游玩谱面",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = SongTheme.colors.textMain
                        )
                        Text(
                            text = "显示尚未游玩的灰色定数卡片",
                            fontSize = 10.sp,
                            color = SongTheme.colors.textSubtle
                        )
                    }
                    Switch(
                        checked = currentFilter.includeUnplayed,
                        onCheckedChange = { currentFilter = currentFilter.copy(includeUnplayed = it) }
                    )
                }
            }

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(text = "取消", color = SongTheme.colors.textMain)
                }

                Button(
                    onClick = {
                        onApply(currentFilter)
                        onDismiss()
                    },
                    modifier = Modifier.weight(2f),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SongTheme.colors.primary)
                ) {
                    Text(
                        text = "应用多维筛选 (匹配 $matchCount 首)",
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    // Map Region Selector Dialog
    if (showMapSelectorDialog) {
        MapRegionSelectorDialog(
            allRegions = rawMapRegions,
            selectedRegions = currentFilter.selectedMapRegions,
            onToggleRegion = { region ->
                val set = currentFilter.selectedMapRegions.toMutableSet()
                if (set.contains(region)) set.remove(region) else set.add(region)
                currentFilter = currentFilter.copy(selectedMapRegions = set)
            },
            onDismiss = { showMapSelectorDialog = false }
        )
    }
}

@Composable
private fun MapRegionSelectorDialog(
    allRegions: List<MapRegionItem>,
    selectedRegions: Set<String>,
    onToggleRegion: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val filteredRegions = remember(searchQuery, allRegions) {
        if (searchQuery.isBlank()) allRegions
        else allRegions.filter { it.label.contains(searchQuery.trim(), ignoreCase = true) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "选择所属区域 (Map)",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = SongTheme.colors.textMain
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("搜索区域名称...", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(filteredRegions, key = { it.value }) { region ->
                        val isSelected = selectedRegions.contains(region.value)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (isSelected) SongTheme.colors.primary.copy(alpha = 0.12f) else Color.Transparent)
                                .clickable { onToggleRegion(region.value) }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = region.label,
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) SongTheme.colors.primary else SongTheme.colors.textMain
                            )
                            if (isSelected) {
                                Text(
                                    text = "✓",
                                    color = SongTheme.colors.primary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("完成", fontWeight = FontWeight.Bold, color = SongTheme.colors.primary)
            }
        }
    )
}

@Composable
private fun FilterChip(
    label: String,
    selected: Boolean,
    badgeColor: Color? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (selected) SongTheme.colors.primary.copy(alpha = 0.15f) else SongTheme.colors.bgCardSub
    val border = if (selected) SongTheme.colors.primary else SongTheme.colors.border
    val textCol = if (selected) SongTheme.colors.primary else SongTheme.colors.textMain

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (badgeColor != null) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(badgeColor)
                )
            }
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = textCol
            )
        }
    }
}
