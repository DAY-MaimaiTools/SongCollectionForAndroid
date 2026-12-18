package com.day.songcollection.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.day.songcollection.data.HistoricalLevel
import com.day.songcollection.model.Chart
import com.day.songcollection.model.Song
import com.day.songcollection.theme.SongTheme
import com.day.songcollection.ui.components.AssetImageBadge
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LevelHistoryBottomSheet(
    song: Song,
    chart: Chart?,
    history: List<HistoricalLevel>,
    hasSnapshot: Boolean,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SongTheme.colors.bgApp
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("历史定数", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = SongTheme.colors.textMain)
            Text(
                listOfNotNull(song.title, chart?.chartType?.label, chart?.difficulty?.fullName).joinToString(" · "),
                fontSize = 12.sp, color = SongTheme.colors.textMuted
            )
            if (history.isEmpty()) {
                Text(
                    if (hasSnapshot) "暂无历史定数。可在设置中更新铺面标签后重试。"
                    else "暂无历史定数数据，请在设置中更新铺面标签。",
                    modifier = Modifier.padding(vertical = 20.dp),
                    color = SongTheme.colors.textMuted
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(history, key = { _, entry -> entry.versionName }) { index, entry ->
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .background(SongTheme.colors.bgCard, RoundedCornerShape(12.dp))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                AssetImageBadge(
                                    assetPath = entry.imagePath,
                                    contentDescription = entry.versionName,
                                    modifier = Modifier.width(112.dp).height(36.dp),
                                    fallback = { Text(entry.versionName, color = SongTheme.colors.textMain, fontSize = 12.sp) }
                                )
                                if (entry.displayName != entry.versionName) {
                                    Text(entry.displayName, color = SongTheme.colors.textMuted, fontSize = 11.sp)
                                }
                            }
                            val older = history.getOrNull(index + 1)
                            if (older != null && entry.value != older.value) {
                                val delta = entry.value - older.value
                                Text(
                                    String.format(Locale.US, "%+.1f", delta),
                                    color = SongTheme.colors.textMuted, fontSize = 12.sp
                                )
                            }
                            Text(
                                String.format(Locale.US, "%.1f", entry.value),
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                color = SongTheme.colors.textMain
                            )
                        }
                    }
                }
            }
            Text("Data from DXRating (dxrating.net)", fontSize = 10.sp, color = SongTheme.colors.textMuted)
        }
    }
}
