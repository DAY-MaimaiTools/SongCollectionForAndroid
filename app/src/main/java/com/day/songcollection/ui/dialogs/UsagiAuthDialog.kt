package com.day.songcollection.ui.dialogs

import androidx.compose.runtime.Composable
import com.day.songcollection.viewmodel.MainViewModel

@Composable
fun UsagiAuthDialog(
    viewModel: MainViewModel,
    onDismiss: () -> Unit
) {
    DataSourceAuthDialog(sourceId = "usagi", viewModel = viewModel, onDismiss = onDismiss)
}
