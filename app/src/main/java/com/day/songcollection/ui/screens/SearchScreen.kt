package com.day.songcollection.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.day.songcollection.model.Song
import com.day.songcollection.model.SortDirection
import com.day.songcollection.model.SortField
import com.day.songcollection.model.splitVersionRows
import com.day.songcollection.theme.SongTheme
import com.day.songcollection.ui.components.SearchResultCard
import com.day.songcollection.ui.components.SearchTopAppBar
import com.day.songcollection.ui.dialogs.AdvancedSearchBottomSheet
import com.day.songcollection.ui.dialogs.SortBottomSheet
import com.day.songcollection.viewmodel.DEFAULT_SEARCH_SORT
import com.day.songcollection.viewmodel.SearchViewModel

@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    onSelectSong: (Song) -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    val searchResults by viewModel.searchResults.collectAsState()
    val searchQuery = uiState.query
    val selectedVersion = uiState.selectedVersion
    val rawVersions = viewModel.metadata.versions
    var showSortSheet by remember { mutableStateOf(false) }

    val (vRow1, vRow2) = remember(rawVersions) { rawVersions.splitVersionRows() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(SongTheme.colors.bgApp)
    ) {
        // Top App Bar
        SearchTopAppBar(totalCountText = "共 1,420 首")

        // Search Input Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Search Input Box
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(SongTheme.colors.bgCard)
                    .border(1.dp, SongTheme.colors.border, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(text = "🔍", fontSize = 14.sp)
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = "输入曲名、拼音、曲师、别名...",
                            fontSize = 13.sp,
                            color = SongTheme.colors.textSubtle
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { viewModel.setQuery(it) },
                        singleLine = true,
                        textStyle = TextStyle(color = SongTheme.colors.textMain, fontSize = 13.sp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    Text(
                        text = "✕",
                        fontSize = 12.sp,
                        color = SongTheme.colors.textMuted,
                        modifier = Modifier.clickable { viewModel.setQuery("") }
                    )
                }
            }

            // Advanced Search Btn
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(SongTheme.colors.bgCard)
                    .border(1.dp, SongTheme.colors.border, RoundedCornerShape(10.dp))
                    .clickable { viewModel.showAdvancedSearch(true) }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(text = "⚙", fontSize = 12.sp)
                Text(
                    text = "高级",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SongTheme.colors.textMain
                )
            }
        }

        // Version Filter Section
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "所属版本 (Version)",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = SongTheme.colors.textMain
                )
                Text(
                    text = "横向滑动查看更多 ➔",
                    fontSize = 10.sp,
                    color = SongTheme.colors.textSubtle
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                VersionChip(
                    label = "全部",
                    selected = selectedVersion == "全部",
                    onClick = { viewModel.setSelectedVersion("全部") }
                )
                vRow1.forEach { v ->
                    VersionChip(
                        label = v.labelFull,
                        selected = selectedVersion == v.id,
                        onClick = { viewModel.setSelectedVersion(v.id) }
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
                    VersionChip(
                        label = v.labelFull,
                        selected = selectedVersion == v.id,
                        onClick = { viewModel.setSelectedVersion(v.id) }
                    )
                }
            }
        }

        // Results Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "筛选结果 (${searchResults.size} 首曲目)",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = SongTheme.colors.textMain
            )

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(SongTheme.colors.bgCard)
                    .border(1.dp, SongTheme.colors.border, RoundedCornerShape(16.dp))
                    .clickable(role = Role.Button) { showSortSheet = true }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val arrow = if (uiState.sortState.direction == SortDirection.DESC) "↓" else "↑"
                Text(
                    text = "${uiState.sortState.field.shortLabel} $arrow",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = SongTheme.colors.textMain
                )
                Text(text = "▾", fontSize = 9.sp, color = SongTheme.colors.textMuted)
            }
        }

        // Search Results List
        if (searchResults.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = "🔍", fontSize = 32.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "未找到符合条件的曲目",
                        fontSize = 14.sp,
                        color = SongTheme.colors.textMuted
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp)
            ) {
                items(searchResults, key = { it.id }) { song ->
                    SearchResultCard(
                        song = song,
                        onClick = { onSelectSong(song) }
                    )
                }
            }
        }
    }

    if (uiState.showAdvancedSearchSheet) {
        AdvancedSearchBottomSheet(
            advancedSearchState = uiState.advancedSearchState,
            genres = viewModel.metadata.genres,
            versions = viewModel.metadata.versions,
            hasScoreSource = { viewModel.hasScoreSource() },
            onNeedScoreSource = { onMessage("请在设置中添加成绩数据源后再使用成绩相关标签") },
            matchCount = searchResults.size,
            onDismiss = { viewModel.showAdvancedSearch(false) },
            onApply = { viewModel.setAdvancedSearchState(it) },
            onReset = { viewModel.resetAdvancedSearchState() }
        )
    }

    if (showSortSheet) {
        SortBottomSheet(
            sortState = uiState.sortState,
            hasPlayCounts = uiState.hasPlayCounts,
            onDismiss = { showSortSheet = false },
            onApply = viewModel::setSortState,
            onReset = { viewModel.setSortState(DEFAULT_SEARCH_SORT) },
            defaultSort = DEFAULT_SEARCH_SORT,
            sortFields = SortField.entries
        )
    }
}

@Composable
private fun VersionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val bg = if (selected) SongTheme.colors.primary.copy(alpha = 0.15f) else SongTheme.colors.bgCard
    val border = if (selected) SongTheme.colors.primary else SongTheme.colors.border
    val textCol = if (selected) SongTheme.colors.primary else SongTheme.colors.textMain

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 10.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = textCol
        )
    }
}
