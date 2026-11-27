package com.day.songcollection.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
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
import com.day.songcollection.ui.dialogs.*
import com.day.songcollection.viewmodel.CollectionViewModel

@Composable
fun CollectionScreen(
    viewModel: CollectionViewModel,
    onSelectSong: (Song) -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    val collectionMetrics by viewModel.collectionMetrics.collectAsState()
    val songs by viewModel.collectionSongs.collectAsState()
    val analytics by viewModel.analytics.collectAsState()
    val allSongCharts by viewModel.allSongCharts.collectAsState()

    val currentCollection = uiState.currentCollection
    val searchQuery = uiState.searchQuery
    val useFitConstant = uiState.useFitConstant
    val filterState = uiState.filterState
    val sortState = uiState.sortState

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
            onImportClick = { viewModel.showBatchImport(true) },
            onUpdateClick = { onMessage(viewModel.refreshCollectionSongs(currentCollection.id)) }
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
                        onValueChange = { viewModel.setSearchQuery(it) },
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
                        modifier = Modifier.clickable { viewModel.setSearchQuery("") }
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
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(10.dp)
                            )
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
                        val dirArrow = if (sortState.direction == com.day.songcollection.model.SortDirection.DESC) "↓" else "↑"
                        Text(
                            text = "${sortState.field.shortLabel} $dirArrow",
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
                        onClick = { onSelectSong(song) }
                    )
                }
            }
        }
    }

    if (uiState.showFilterSheet) {
        FilterBottomSheet(
            filterState = filterState,
            genres = viewModel.metadata.genres,
            versions = viewModel.metadata.versions,
            mapRegions = viewModel.metadata.mapRegions,
            matchCount = songs.size,
            onDismiss = { viewModel.showFilter(false) },
            onApply = { viewModel.setFilterState(it) },
            onReset = { viewModel.resetFilterState() }
        )
    }

    if (uiState.showSortSheet) {
        SortBottomSheet(
            sortState = sortState,
            hasPlayCounts = uiState.hasPlayCounts,
            onDismiss = { viewModel.showSort(false) },
            onApply = { viewModel.setSortState(it) },
            onReset = { viewModel.setSortState(com.day.songcollection.model.SortState()) }
        )
    }

    if (uiState.showAnalyticsSheet) {
        AnalyticsBottomSheet(
            analytics = analytics,
            onDismiss = { viewModel.showAnalytics(false) }
        )
    }

    if (uiState.showCollectionSelector) {
        CollectionSelectorDialog(
            collections = uiState.collections,
            selectedCollection = currentCollection,
            onSelect = { viewModel.selectCollection(it) },
            onCreateCollection = { name -> onMessage(viewModel.createCollection(name)) },
            onUpdateCollection = { id, name -> onMessage(viewModel.updateCollection(id, name)) },
            onRefreshCollection = { id -> onMessage(viewModel.refreshCollectionSongs(id)) },
            onDeleteCollection = { id -> onMessage(viewModel.deleteCollection(id)) },
            onDismiss = { viewModel.showCollectionSelector(false) }
        )
    }

    if (uiState.showBatchImportDialog) {
        BatchImportDialog(
            collections = uiState.collections,
            currentCollection = currentCollection,
            allSongCharts = allSongCharts,
            savedFilters = uiState.collections.mapNotNull { collection ->
                viewModel.savedImportFilter(collection.id)?.let { collection.id to it }
            }.toMap(),
            onConfirmImport = { target, filter -> onMessage(viewModel.batchImport(target, filter)) },
            onDismiss = { viewModel.showBatchImport(false) }
        )
    }
}
