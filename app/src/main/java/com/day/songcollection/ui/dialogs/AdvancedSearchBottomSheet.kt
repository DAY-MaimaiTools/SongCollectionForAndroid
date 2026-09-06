package com.day.songcollection.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.day.songcollection.model.AdvancedSearchState
import com.day.songcollection.theme.SongTheme
import com.day.songcollection.viewmodel.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdvancedSearchBottomSheet(
    advancedSearchState: AdvancedSearchState,
    viewModel: MainViewModel? = null,
    matchCount: Int = 124,
    onDismiss: () -> Unit,
    onApply: (AdvancedSearchState) -> Unit,
    onReset: () -> Unit
) {
    var state by remember(advancedSearchState) { mutableStateOf(advancedSearchState) }
    var minBpm by remember(advancedSearchState) { mutableFloatStateOf(advancedSearchState.minBpm.toFloat()) }
    var maxBpm by remember(advancedSearchState) { mutableFloatStateOf(advancedSearchState.maxBpm.toFloat()) }
    var inputTag by remember { mutableStateOf("") }

    val rawGenres = viewModel?.genres?.collectAsState()?.value ?: emptyList()
    val genreList = remember(rawGenres) {
        if (rawGenres.isNotEmpty()) {
            listOf("全部" to "全部") + rawGenres.map { it.label to it.value }
        } else {
            listOf(
                "全部" to "全部",
                "POPS" to "POPSアニメ",
                "nico" to "niconicoボーカロイド",
                "东方" to "東方Project",
                "音击中二" to "オンゲキCHUNITHM",
                "maimai" to "maimai",
                "宴会场" to "宴会場"
            )
        }
    }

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
                        text = "高级检索与多维筛选",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = SongTheme.colors.textMain
                    )
                }

                Text(
                    text = "重置条件",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = SongTheme.colors.primary,
                    modifier = Modifier.clickable {
                        onReset()
                        minBpm = 50f
                        maxBpm = 350f
                        state = AdvancedSearchState()
                    }
                )
            }

            // BPM Section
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
                        text = "⏱ 曲目速度区间 (BPM)",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = SongTheme.colors.textMain
                    )
                    Text(
                        text = "${minBpm.toInt()} ~ ${maxBpm.toInt()} BPM",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SongTheme.colors.primary
                    )
                }

                // BPM Presets
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val presets = listOf(
                        "全部" to (50f to 350f),
                        "<140" to (50f to 140f),
                        "150-180" to (150f to 180f),
                        "190-220" to (190f to 220f),
                        "230+" to (230f to 350f)
                    )
                    presets.forEach { (label, range) ->
                        val isSelected = minBpm == range.first && maxBpm == range.second
                        ChipButton(
                            label = label,
                            selected = isSelected,
                            onClick = {
                                minBpm = range.first
                                maxBpm = range.second
                                state = state.copy(minBpm = minBpm.toInt(), maxBpm = maxBpm.toInt())
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Dual Slider BPM
                RangeSlider(
                    value = minBpm..maxBpm,
                    onValueChange = { range ->
                        minBpm = range.start
                        maxBpm = range.endInclusive
                        state = state.copy(minBpm = minBpm.toInt(), maxBpm = maxBpm.toInt())
                    },
                    valueRange = 50f..350f,
                    steps = 30,
                    colors = SliderDefaults.colors(
                        thumbColor = SongTheme.colors.primary,
                        activeTrackColor = SongTheme.colors.primary
                    )
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    listOf("50", "120", "180", "240", "350").forEach { label ->
                        Text(text = label, fontSize = 9.sp, color = SongTheme.colors.textSubtle)
                    }
                }
            }

            // Tags Section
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
                        text = "🏷️ 组合标签 (Tags)",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = SongTheme.colors.textMain
                    )
                    Row(
                        modifier = Modifier.clickable {
                            state = state.copy(matchAllTags = !state.matchAllTags)
                        },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (state.matchAllTags) "✓ 满足所有标签" else "○ 满足任一标签",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = SongTheme.colors.primary
                        )
                    }
                }

                // Active Tags and quick tags
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("紫14.8", "底分推分", "14+", "经典曲目").forEach { tag ->
                        val isSelected = state.tags.contains(tag)
                        ChipButton(
                            label = if (isSelected) "$tag ✕" else tag,
                            selected = isSelected,
                            onClick = {
                                val newTags = state.tags.toMutableList()
                                if (isSelected) newTags.remove(tag) else newTags.add(tag)
                                state = state.copy(tags = newTags)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Genre Section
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
                    text = "🎵 乐曲分类 (Genre)",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = SongTheme.colors.textMain
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    genreList.forEach { (label, value) ->
                        val isSelected = (state.selectedGenre == null && value == "全部") ||
                                state.selectedGenre == value ||
                                state.selectedGenre == label
                        ChipButton(
                            label = label,
                            selected = isSelected,
                            onClick = {
                                state = state.copy(
                                    selectedGenre = if (value == "全部" || isSelected) null else value
                                )
                            }
                        )
                    }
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
                        onApply(state)
                        onDismiss()
                    },
                    modifier = Modifier.weight(2f),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SongTheme.colors.primary)
                ) {
                    Text(
                        text = "应用高级检索 (匹配 $matchCount 首)",
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun ChipButton(
    label: String,
    selected: Boolean,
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
            .padding(vertical = 6.dp, horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = textCol
        )
    }
}
