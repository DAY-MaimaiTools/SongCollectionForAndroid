package com.day.songcollection.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.day.songcollection.model.Song
import com.day.songcollection.theme.SongTheme
import com.day.songcollection.ui.components.*
import com.day.songcollection.viewmodel.MainViewModel

@Composable
fun CollectionScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val currentCollection by viewModel.currentCollection.collectAsState()
    val collectionMetrics by viewModel.collectionMetrics.collectAsState()
    val songs by viewModel.collectionSongs.collectAsState()
    val searchQuery by viewModel.collectionSearchQuery.collectAsState()
    val useFitConstant by viewModel.useFitConstant.collectAsState()
    val filterState by viewModel.filterState.collectAsState()
    val sortState by viewModel.sortState.collectAsState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(SongTheme.colors.bgApp)
    ) {
        // Top App Bar
        CollectionTopAppBar(
            currentCollection = currentCollection,
            onCollectionClick = { viewModel.showCollectionSelector(true) },
            onStatsClick = { viewModel.showAnalytics(true) },
            onImportClick = { viewModel.showBatchImport(true) }
        )

        // Metric Summary Strip
        MetricSummaryStrip(
            collection = collectionMetrics,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        // Search & Filter Section
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Search Input Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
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
                            text = "搜索曲名、曲师、别名...",
                            fontSize = 13.sp,
                            color = SongTheme.colors.textSubtle
                        )
                    }
                    androidx.compose.foundation.text.BasicTextField(
                        value = searchQuery,
                        onValueChange = { viewModel.setCollectionSearchQuery(it) },
                        singleLine = true,
                        textStyle = androidx.compose.ui.text.TextStyle(
                            color = SongTheme.colors.textMain,
                            fontSize = 13.sp
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    Text(
                        text = "✕",
                        fontSize = 12.sp,
                        color = SongTheme.colors.textMuted,
                        modifier = Modifier.clickable { viewModel.setCollectionSearchQuery("") }
                    )
                }
            }

            // Filter Chips Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Fit constant toggle
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (useFitConstant) SongTheme.colors.primary.copy(alpha = 0.12f) else SongTheme.colors.bgCard)
                        .border(1.dp, if (useFitConstant) SongTheme.colors.primary else SongTheme.colors.border, RoundedCornerShape(16.dp))
                        .clickable { viewModel.toggleFitConstant() }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (useFitConstant) SongTheme.colors.primary else SongTheme.colors.border),
                        contentAlignment = Alignment.Center
                    ) {
                        if (useFitConstant) {
                            Text(text = "✓", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Text(
                        text = if (useFitConstant) "拟合定数 ON" else "拟合定数 OFF",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (useFitConstant) SongTheme.colors.primary else SongTheme.colors.textMuted
                    )
                }

                // Right buttons: Filter & Sort
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Filter button
                    val hasFilter = filterState.activeCount > 0
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (hasFilter) SongTheme.colors.primary.copy(alpha = 0.12f) else SongTheme.colors.bgCard)
                            .border(1.dp, if (hasFilter) SongTheme.colors.primary else SongTheme.colors.border, RoundedCornerShape(16.dp))
                            .clickable { viewModel.showFilter(true) }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(text = "⚙", fontSize = 11.sp)
                        Text(
                            text = "筛选",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (hasFilter) SongTheme.colors.primary else SongTheme.colors.textMain
                        )
                        if (hasFilter) {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(SongTheme.colors.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${filterState.activeCount}",
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    // Sort button
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(SongTheme.colors.bgCard)
                            .border(1.dp, SongTheme.colors.border, RoundedCornerShape(16.dp))
                            .clickable { viewModel.showSort(true) }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val sortLabel = when (sortState.field) {
                            com.day.songcollection.model.SortField.CONSTANT -> "定数"
                            com.day.songcollection.model.SortField.ACHIEVEMENT -> "达成率"
                            com.day.songcollection.model.SortField.DX_SCORE -> "DX分"
                            com.day.songcollection.model.SortField.PLAY_COUNT -> "PC"
                            com.day.songcollection.model.SortField.TITLE -> "曲名"
                        }
                        val dirArrow = if (sortState.direction == com.day.songcollection.model.SortDirection.DESC) "↓" else "↑"
                        Text(
                            text = "$sortLabel $dirArrow",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = SongTheme.colors.textMain
                        )
                        Text(text = "▾", fontSize = 9.sp, color = SongTheme.colors.textMuted)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Mobile Score Cards List
        if (songs.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = "🎵", fontSize = 32.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "暂无匹配的推分曲目",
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
                items(songs, key = { it.scoreId ?: it.id }) { song ->
                    SongScoreCard(
                        song = song,
                        useFitConstant = useFitConstant,
                        onClick = { viewModel.selectSong(song) }
                    )
                }
            }
        }
    }
}
