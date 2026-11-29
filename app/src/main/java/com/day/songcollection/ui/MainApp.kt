package com.day.songcollection.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.day.songcollection.theme.SongCollectionTheme
import com.day.songcollection.theme.SongTheme
import com.day.songcollection.ui.components.BottomNavBar
import com.day.songcollection.ui.screens.*
import com.day.songcollection.viewmodel.*

@Composable
fun MainApp(
    mainViewModel: MainViewModel = viewModel(),
    plateViewModel: PlateViewModel = viewModel(),
    collectionViewModel: CollectionViewModel = viewModel(),
    searchViewModel: SearchViewModel = viewModel(),
    detailViewModel: SongDetailViewModel = viewModel(),
    settingsViewModel: SettingsViewModel = viewModel()
) {
    val mainState by mainViewModel.uiState.collectAsState()
    val collectionState by collectionViewModel.uiState.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }
    val tabStateHolder = rememberSaveableStateHolder()

    BackHandler(
        enabled = mainState.selectedSong != null || mainState.tabHistory.isNotEmpty(),
        onBack = mainViewModel::goBack
    )

    LaunchedEffect(mainState.snackbarMessage) {
        mainState.snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            mainViewModel.clearSnackbar()
        }
    }

    val isSystemDark = androidx.compose.foundation.isSystemInDarkTheme()
    val darkTheme = when (mainState.themeMode) {
        "dark" -> true
        "light" -> false
        else -> isSystemDark
    }

    val openSongDetail: (com.day.songcollection.model.Song) -> Unit = { song ->
        detailViewModel.bindSong(song)
        mainViewModel.selectSong(song)
    }

    val openPlateSongDetail: (com.day.songcollection.model.Song, com.day.songcollection.model.ChartType, com.day.songcollection.model.Difficulty) -> Unit = { song, chartType, difficulty ->
        detailViewModel.bindSong(song)
        detailViewModel.setChartType(song, chartType)
        detailViewModel.setDifficulty(song, difficulty)
        mainViewModel.selectSong(song)
    }

    SongCollectionTheme(darkTheme = darkTheme) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (mainState.selectedSong == null) {
                    BottomNavBar(
                        selectedTab = mainState.activeTab,
                        onTabSelected = { mainViewModel.setTab(it) }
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
                val selectedSong = mainState.selectedSong
                if (selectedSong != null) {
                    SongDetailScreen(
                        song = selectedSong,
                        viewModel = detailViewModel,
                        collections = collectionState.collections,
                        onBack = mainViewModel::goBack,
                        onMessage = { mainViewModel.showMessage(it) }
                    )
                } else {
                    tabStateHolder.SaveableStateProvider(mainState.activeTab.name) {
                        when (mainState.activeTab) {
                            MainTab.PLATE -> PlateScreen(
                                viewModel = plateViewModel,
                                onSelectSong = openPlateSongDetail
                            )
                            MainTab.COLLECTION -> CollectionScreen(
                                viewModel = collectionViewModel,
                                onSelectSong = openSongDetail,
                                onMessage = { mainViewModel.showMessage(it) }
                            )
                            MainTab.SEARCH -> SearchScreen(
                                viewModel = searchViewModel,
                                onSelectSong = openSongDetail,
                                onMessage = { mainViewModel.showMessage(it) }
                            )
                            MainTab.SETTINGS -> SettingsScreen(
                                viewModel = settingsViewModel,
                                themeMode = mainState.themeMode,
                                onThemeModeChange = { mainViewModel.setThemeMode(it) },
                                onMessage = { mainViewModel.showMessage(it) }
                            )
                        }
                    }
                }
            }
        }
    }
}
