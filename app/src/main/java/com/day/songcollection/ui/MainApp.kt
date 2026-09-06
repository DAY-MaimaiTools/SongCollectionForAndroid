package com.day.songcollection.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.day.songcollection.theme.SongCollectionTheme
import com.day.songcollection.theme.SongTheme
import com.day.songcollection.ui.components.BottomNavBar
import com.day.songcollection.ui.dialogs.*
import com.day.songcollection.ui.screens.*
import com.day.songcollection.viewmodel.MainTab
import com.day.songcollection.viewmodel.MainViewModel

@Composable
fun MainApp(
    viewModel: MainViewModel = viewModel()
) {
    val activeTab by viewModel.activeTab.collectAsState()
    val selectedSong by viewModel.selectedSong.collectAsState()

    val showFilterSheet by viewModel.showFilterSheet.collectAsState()
    val showSortSheet by viewModel.showSortSheet.collectAsState()
    val showAdvancedSearchSheet by viewModel.showAdvancedSearchSheet.collectAsState()
    val showAnalyticsSheet by viewModel.showAnalyticsSheet.collectAsState()
    val showCollectionSelector by viewModel.showCollectionSelector.collectAsState()
    val showBatchImportDialog by viewModel.showBatchImportDialog.collectAsState()

    val filterState by viewModel.filterState.collectAsState()
    val sortState by viewModel.sortState.collectAsState()
    val advancedSearchState by viewModel.advancedSearchState.collectAsState()
    val collections by viewModel.collections.collectAsState()
    val currentCollection by viewModel.currentCollection.collectAsState()
    val analytics by viewModel.analytics.collectAsState()
    val collectionSongs by viewModel.collectionSongs.collectAsState()
    val snackbarMessage by viewModel.snackbarMessage.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    val themeMode by viewModel.themeMode.collectAsState()
    val isSystemDark = androidx.compose.foundation.isSystemInDarkTheme()
    val darkTheme = when (themeMode) {
        "dark" -> true
        "light" -> false
        else -> isSystemDark
    }

    SongCollectionTheme(darkTheme = darkTheme) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                // Show bottom nav bar only when not in detail view
                if (selectedSong == null) {
                    BottomNavBar(
                        selectedTab = activeTab,
                        onTabSelected = { viewModel.setTab(it) }
                    )
                }
            }
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(SongTheme.colors.bgApp)
                    .padding(paddingValues)
            ) {
                if (selectedSong != null) {
                    SongDetailScreen(
                        song = selectedSong!!,
                        viewModel = viewModel
                    )
                } else {
                    when (activeTab) {
                        MainTab.COLLECTION -> CollectionScreen(viewModel = viewModel)
                        MainTab.SEARCH -> SearchScreen(viewModel = viewModel)
                        MainTab.SETTINGS -> SettingsScreen(viewModel = viewModel)
                    }
                }
            }

            // Bottom Sheets & Dialogs
            if (showFilterSheet) {
                FilterBottomSheet(
                    filterState = filterState,
                    viewModel = viewModel,
                    matchCount = collectionSongs.size,
                    onDismiss = { viewModel.showFilter(false) },
                    onApply = { viewModel.setFilterState(it) },
                    onReset = { viewModel.resetFilterState() }
                )
            }

            if (showSortSheet) {
                SortBottomSheet(
                    sortState = sortState,
                    onDismiss = { viewModel.showSort(false) },
                    onApply = { viewModel.setSortState(it) },
                    onReset = { viewModel.setSortState(com.day.songcollection.model.SortState()) }
                )
            }

            if (showAdvancedSearchSheet) {
                AdvancedSearchBottomSheet(
                    advancedSearchState = advancedSearchState,
                    viewModel = viewModel,
                    matchCount = 124,
                    onDismiss = { viewModel.showAdvancedSearch(false) },
                    onApply = { viewModel.setAdvancedSearchState(it) },
                    onReset = { viewModel.resetAdvancedSearchState() }
                )
            }

            if (showAnalyticsSheet) {
                AnalyticsBottomSheet(
                    analytics = analytics,
                    onDismiss = { viewModel.showAnalytics(false) }
                )
            }

            if (showCollectionSelector) {
                CollectionSelectorDialog(
                    collections = collections,
                    selectedCollection = currentCollection,
                    onSelect = { viewModel.selectCollection(it) },
                    onCreateCollection = { name, icon -> viewModel.createCollection(name, icon) },
                    onUpdateCollection = { id, name, icon -> viewModel.updateCollection(id, name, icon) },
                    onDeleteCollection = { id -> viewModel.deleteCollection(id) },
                    onDismiss = { viewModel.showCollectionSelector(false) }
                )
            }

            if (showBatchImportDialog) {
                BatchImportDialog(
                    viewModel = viewModel,
                    onDismiss = { viewModel.showBatchImport(false) }
                )
            }
        }
    }
}
