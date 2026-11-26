package com.day.songcollection.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.day.songcollection.model.AdvancedSearchState
import com.day.songcollection.model.GenreItem
import com.day.songcollection.model.SEARCH_TAG_PRESETS
import com.day.songcollection.model.SearchTag
import com.day.songcollection.model.VersionItem
import com.day.songcollection.model.canCommitRawTag
import com.day.songcollection.model.rawSearchTag
import com.day.songcollection.model.suggestSearchTags
import com.day.songcollection.theme.SongTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdvancedSearchBottomSheet(
    advancedSearchState: AdvancedSearchState,
    genres: List<GenreItem> = emptyList(),
    versions: List<VersionItem> = emptyList(),
    hasScoreSource: () -> Boolean = { true },
    onNeedScoreSource: () -> Unit = {},
    matchCount: Int = 124,
    onDismiss: () -> Unit,
    onApply: (AdvancedSearchState) -> Unit,
    onReset: () -> Unit
) {
    var state by remember(advancedSearchState) { mutableStateOf(advancedSearchState) }
    var minBpm by remember(advancedSearchState) { mutableFloatStateOf(advancedSearchState.minBpm.toFloat()) }
    var maxBpm by remember(advancedSearchState) { mutableFloatStateOf(advancedSearchState.maxBpm.toFloat()) }
    var tagQuery by remember { mutableStateOf("") }

    val rawGenres = genres
    val rawVersions = versions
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
                        text = "高级筛选",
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
                        tagQuery = ""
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

                TagInputCombobox(
                    selected = state.tags,
                    query = tagQuery,
                    versions = rawVersions,
                    onQueryChange = { tagQuery = it },
                    onAdd = { tag ->
                        if (tag.needDs && !hasScoreSource()) {
                            onNeedScoreSource()
                            return@TagInputCombobox
                        }
                        if (state.tags.none { it.label == tag.label }) {
                            state = state.copy(tags = state.tags + tag)
                        }
                        tagQuery = ""
                    },
                    onRemove = { tag ->
                        state = state.copy(tags = state.tags.filter { it.label != tag.label })
                    },
                    onClear = {
                        state = state.copy(tags = emptyList())
                        tagQuery = ""
                    }
                )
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
private fun TagInputCombobox(
    selected: List<SearchTag>,
    query: String,
    versions: List<com.day.songcollection.model.VersionItem>,
    onQueryChange: (String) -> Unit,
    onAdd: (SearchTag) -> Unit,
    onRemove: (SearchTag) -> Unit,
    onClear: () -> Unit
) {
    val suggestions = remember(query, selected, versions) {
        suggestSearchTags(query, selected, versions)
    }

    fun tryCommit() {
        val text = query.trim()
        when {
            suggestions.size == 1 -> onAdd(suggestions.first())
            canCommitRawTag(text) -> onAdd(rawSearchTag(text))
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(SongTheme.colors.bgCardSub)
                .border(1.dp, SongTheme.colors.border, RoundedCornerShape(8.dp))
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (selected.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    selected.forEach { tag ->
                        val colors = tagBadgeColors(tag.label)
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(colors.first)
                                .border(1.dp, colors.second, RoundedCornerShape(4.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = tag.label,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.third
                            )
                            Text(
                                text = "✕",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.third,
                                modifier = Modifier.clickable { onRemove(tag) }
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = if (selected.isEmpty()) "输入标签 (如: 紫14.8 / 鸟加 / BUDDiES)..." else "继续添加...",
                            fontSize = 11.sp,
                            color = SongTheme.colors.textSubtle
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = TextStyle(color = SongTheme.colors.textMain, fontSize = 12.sp),
                        cursorBrush = SolidColor(SongTheme.colors.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { tryCommit() }),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (selected.isNotEmpty()) {
                    Text(
                        text = "清空",
                        fontSize = 10.sp,
                        color = SongTheme.colors.textMuted,
                        modifier = Modifier.clickable(onClick = onClear)
                    )
                }
            }
        }

        if (query.isNotBlank()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(SongTheme.colors.bgCard)
                    .border(1.dp, SongTheme.colors.border, RoundedCornerShape(8.dp))
                    .padding(6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (suggestions.isEmpty()) {
                    Text(
                        text = "无直接匹配，回车尝试添加 \"$query\"",
                        fontSize = 11.sp,
                        color = SongTheme.colors.textSubtle,
                        modifier = Modifier.padding(8.dp)
                    )
                } else {
                    suggestions.take(8).forEach { tag ->
                        val colors = tagBadgeColors(tag.label)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onAdd(tag) }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = tag.label,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.third,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(colors.first)
                                        .border(1.dp, colors.second, RoundedCornerShape(4.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                                if (!tag.alias.isNullOrBlank() && tag.alias != tag.label) {
                                    Text(
                                        text = "(${tag.alias})",
                                        fontSize = 10.sp,
                                        color = SongTheme.colors.textSubtle
                                    )
                                }
                            }
                            Text(text = "↵", fontSize = 10.sp, color = SongTheme.colors.textSubtle)
                        }
                    }
                }
            }
        } else {
            SEARCH_TAG_PRESETS.forEach { section ->
                Text(
                    text = section.group,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = SongTheme.colors.textMuted
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    section.tags.forEach { tag ->
                        val selectedNow = selected.any { it.label == tag.label }
                        val colors = tagBadgeColors(tag.label)
                        val bg = if (selectedNow) colors.first else SongTheme.colors.bgCardSub
                        val border = if (selectedNow) colors.second else SongTheme.colors.border
                        val textCol = if (selectedNow) colors.third else SongTheme.colors.textMain
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(bg)
                                .border(1.dp, border, RoundedCornerShape(6.dp))
                                .clickable {
                                    if (selectedNow) onRemove(tag) else onAdd(tag)
                                }
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = tag.label,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = textCol
                            )
                            if (!tag.alias.isNullOrBlank() && tag.alias != tag.label) {
                                Text(
                                    text = "· ${tag.alias}",
                                    fontSize = 9.sp,
                                    color = textCol.copy(alpha = 0.75f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun tagBadgeColors(label: String): Triple<Color, Color, Color> = when {
    label.startsWith("紫") -> Triple(Color(0xFFF3E8FF), Color(0xFFD8B4FE), Color(0xFF9333EA))
    label.startsWith("红") -> Triple(Color(0xFFFEF2F2), Color(0xFFFECACA), Color(0xFFDC2626))
    label.startsWith("黄") -> Triple(Color(0xFFFFFBEB), Color(0xFFFDE68A), Color(0xFFD97706))
    label.startsWith("绿") -> Triple(Color(0xFFECFDF5), Color(0xFFA7F3D0), Color(0xFF059669))
    label.startsWith("白") -> Triple(Color(0xFFF1F5F9), Color(0xFFCBD5E1), Color(0xFF334155))
    label.contains("-") && label.substringBefore("-").toDoubleOrNull() != null ->
        Triple(Color(0xFFEEF2FF), Color(0xFFC7D2FE), Color(0xFF4F46E5))
    else -> Triple(Color(0xFFEFF6FF), Color(0xFFBFDBFE), Color(0xFF2563EB))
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
