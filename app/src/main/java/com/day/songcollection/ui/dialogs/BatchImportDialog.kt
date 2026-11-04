package com.day.songcollection.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.day.songcollection.model.BatchImportChartItem
import com.day.songcollection.model.CollectionSummary
import com.day.songcollection.theme.SongTheme
import com.day.songcollection.viewmodel.MainViewModel
import java.util.Locale
import kotlin.math.roundToInt

private data class DiffOption(
    val id: Int,
    val label: String,
    val activeBg: Color,
    val activeBorder: Color
)

private data class LevelPreset(
    val label: String,
    val start: Double,
    val end: Double
)

private val DIFF_OPTIONS = listOf(
    DiffOption(0, "BASIC", Color(0xFF22C55E), Color(0xFF22C55E)),
    DiffOption(1, "ADVANCED", Color(0xFFF59E0B), Color(0xFFF59E0B)),
    DiffOption(2, "EXPERT", Color(0xFFF43F5E), Color(0xFFF43F5E)),
    DiffOption(3, "MASTER", Color(0xFF9333EA), Color(0xFF9333EA)),
    DiffOption(4, "Re:MASTER", Color(0xFFC084FC), Color(0xFFC084FC)),
    DiffOption(-1, "宴", Color(0xFF0891B2), Color(0xFF0891B2))
)

private val LEVEL_PRESETS = listOf(
    LevelPreset("12", 12.0, 12.5),
    LevelPreset("12+", 12.6, 12.9),
    LevelPreset("13", 13.0, 13.5),
    LevelPreset("13+", 13.6, 13.9),
    LevelPreset("14", 14.0, 14.5),
    LevelPreset("14+", 14.6, 14.9),
    LevelPreset("15", 15.0, 15.5)
)

/**
 * Custom vertical scrollbar for LazyColumn
 */
fun Modifier.drawLazyListScrollbar(
    state: LazyListState,
    color: Color = Color(0xFF94A3B8),
    width: Dp = 4.dp
): Modifier = this.drawWithContent {
    drawContent()
    val totalItems = state.layoutInfo.totalItemsCount
    val visibleItems = state.layoutInfo.visibleItemsInfo.size
    if (totalItems > 0 && visibleItems < totalItems) {
        val firstVisible = state.firstVisibleItemIndex
        val viewportHeight = size.height
        val barHeight = ((visibleItems.toFloat() / totalItems.toFloat()) * viewportHeight)
            .coerceIn(24.dp.toPx(), viewportHeight)
        val maxScrollableItems = (totalItems - visibleItems).coerceAtLeast(1)
        val progress = (firstVisible.toFloat() / maxScrollableItems.toFloat()).coerceIn(0f, 1f)
        val barTop = progress * (viewportHeight - barHeight)

        // Draw scrollbar track
        drawRoundRect(
            color = color.copy(alpha = 0.15f),
            topLeft = Offset(size.width - width.toPx() - 1.dp.toPx(), 0f),
            size = Size(width.toPx(), viewportHeight),
            cornerRadius = CornerRadius(width.toPx() / 2, width.toPx() / 2)
        )

        // Draw scrollbar thumb
        drawRoundRect(
            color = color.copy(alpha = 0.7f),
            topLeft = Offset(size.width - width.toPx() - 1.dp.toPx(), barTop),
            size = Size(width.toPx(), barHeight),
            cornerRadius = CornerRadius(width.toPx() / 2, width.toPx() / 2)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatchImportDialog(
    viewModel: MainViewModel,
    onDismiss: () -> Unit
) {
    val collections by viewModel.collections.collectAsState()
    val currentCollection by viewModel.currentCollection.collectAsState()
    val allSongCharts by viewModel.allSongCharts.collectAsState()

    var selectedDiffs by remember { mutableStateOf(setOf(3, 4)) }
    var selectedPresets by remember { mutableStateOf(setOf<String>()) }
    var sliderRange by remember { mutableStateOf(12.0f..15.0f) }
    var targetCollection by remember(collections, currentCollection) {
        mutableStateOf(currentCollection.ifEmptyOrNull(collections.firstOrNull()))
    }
    var collectionDropdownExpanded by remember { mutableStateOf(false) }

    val activeRanges = remember(selectedPresets, sliderRange) {
        if (selectedPresets.isNotEmpty()) {
            LEVEL_PRESETS.filter { it.label in selectedPresets }.map { it.start..it.end }
        } else {
            val minR = (sliderRange.start * 10).roundToInt() / 10.0
            val maxR = (sliderRange.endInclusive * 10).roundToInt() / 10.0
            listOf(minR..maxR)
        }
    }

    val inRange: (Double) -> Boolean = remember(activeRanges) {
        { lv -> activeRanges.any { range -> lv >= range.start && lv <= range.endInclusive } }
    }

    val matches = remember(allSongCharts, selectedDiffs, inRange) {
        if (selectedDiffs.isEmpty()) {
            emptyList()
        } else {
            allSongCharts.filter { item ->
                selectedDiffs.contains(item.diffIndex) && inRange(item.levelValue)
            }
        }
    }

    val totalCount = matches.size
    val previewItems = remember(matches) { matches.take(500) }
    val previewListState = rememberLazyListState()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = SongTheme.colors.bgCard),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 520.dp)
                .fillMaxHeight(0.88f)
                .border(1.dp, SongTheme.colors.border, RoundedCornerShape(16.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Header (Fixed)
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFFEFF6FF)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "📥",
                                    fontSize = 18.sp
                                )
                            }
                            Column {
                                Text(
                                    text = "批量导入至个人合集",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SongTheme.colors.textMain
                                )
                                Text(
                                    text = "按定数与难度筛选全曲库，导入将覆盖目标合集现有曲目",
                                    fontSize = 11.sp,
                                    color = SongTheme.colors.textMuted
                                )
                            }
                        }

                        // Close button
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(SongTheme.colors.bgCardSub)
                                .clickable(onClick = onDismiss),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "✕",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = SongTheme.colors.textMuted
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(
                        modifier = Modifier.fillMaxWidth(),
                        thickness = 1.dp,
                        color = SongTheme.colors.border.copy(alpha = 0.6f)
                    )
                }

                // Scrollable Body Content
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Section 1: 选择导入难度
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "选择导入难度:",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = SongTheme.colors.textMain
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            DIFF_OPTIONS.forEach { diff ->
                                val isSelected = selectedDiffs.contains(diff.id)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (isSelected) diff.activeBg else SongTheme.colors.bgCardSub)
                                        .border(
                                            1.dp,
                                            if (isSelected) diff.activeBorder else SongTheme.colors.border,
                                            RoundedCornerShape(6.dp)
                                        )
                                        .clickable {
                                            selectedDiffs = if (isSelected) {
                                                selectedDiffs - diff.id
                                            } else {
                                                selectedDiffs + diff.id
                                            }
                                        }
                                        .padding(vertical = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = diff.label,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) Color.White else SongTheme.colors.textMuted,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    // Section 2: 常见定数范围
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "常见定数范围:",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = SongTheme.colors.textMain
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            LEVEL_PRESETS.forEach { preset ->
                                val isSelected = selectedPresets.contains(preset.label)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (isSelected) Color(0xFF2563EB) else SongTheme.colors.bgCardSub)
                                        .border(
                                            1.dp,
                                            if (isSelected) Color(0xFF2563EB) else SongTheme.colors.border,
                                            RoundedCornerShape(6.dp)
                                        )
                                        .clickable {
                                            selectedPresets = if (isSelected) {
                                                selectedPresets - preset.label
                                            } else {
                                                selectedPresets + preset.label
                                            }
                                        }
                                        .padding(vertical = 5.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = preset.label,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) Color.White else SongTheme.colors.textMuted
                                    )
                                }
                            }
                        }
                    }

                    // Section 3: 自定义定数范围
                    val isPresetsActive = selectedPresets.isNotEmpty()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .alpha(if (isPresetsActive) 0.4f else 1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "自定义定数范围",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = SongTheme.colors.textMain
                            )
                            if (isPresetsActive) {
                                Text(
                                    text = "（已选常用范围，此项忽略）",
                                    fontSize = 10.5.sp,
                                    color = SongTheme.colors.textMuted,
                                    modifier = Modifier.padding(start = 4.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Min box
                            Box(
                                modifier = Modifier
                                    .width(44.dp)
                                    .height(32.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(SongTheme.colors.bgCardSub)
                                    .border(1.dp, SongTheme.colors.border, RoundedCornerShape(6.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                val minDisplay = (sliderRange.start * 10).roundToInt() / 10.0
                                Text(
                                    text = if (minDisplay % 1.0 == 0.0) "${minDisplay.toInt()}" else String.format(Locale.US, "%.1f", minDisplay),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SongTheme.colors.textMain
                                )
                            }

                            // Slider and tick marks
                            Column(modifier = Modifier.weight(1f)) {
                                RangeSlider(
                                    value = sliderRange,
                                    onValueChange = { range ->
                                        if (!isPresetsActive) {
                                            sliderRange = range
                                        }
                                    },
                                    valueRange = 12.0f..15.0f,
                                    steps = 29,
                                    enabled = !isPresetsActive,
                                    colors = SliderDefaults.colors(
                                        thumbColor = SongTheme.colors.textMain,
                                        activeTrackColor = SongTheme.colors.textMain,
                                        inactiveTrackColor = SongTheme.colors.border
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                // Scale ticks underneath (12, 13, 14, 15)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    listOf("12", "13", "14", "15").forEach { tick ->
                                        Text(
                                            text = tick,
                                            fontSize = 11.sp,
                                            color = SongTheme.colors.textMuted
                                        )
                                    }
                                }
                            }

                            // Max box
                            Box(
                                modifier = Modifier
                                    .width(44.dp)
                                    .height(32.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(SongTheme.colors.bgCardSub)
                                    .border(1.dp, SongTheme.colors.border, RoundedCornerShape(6.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                val maxDisplay = (sliderRange.endInclusive * 10).roundToInt() / 10.0
                                Text(
                                    text = if (maxDisplay % 1.0 == 0.0) "${maxDisplay.toInt()}" else String.format(Locale.US, "%.1f", maxDisplay),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SongTheme.colors.textMain
                                )
                            }
                        }
                    }

                    // Section 4: 目标合集
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "目标合集:",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = SongTheme.colors.textMain
                        )

                        Box(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(36.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(SongTheme.colors.bgCardSub)
                                    .border(1.dp, SongTheme.colors.border, RoundedCornerShape(6.dp))
                                    .clickable { collectionDropdownExpanded = true }
                                    .padding(horizontal = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f, fill = false)
                                ) {
                                    Text(text = targetCollection?.icon ?: "📁", fontSize = 13.sp)
                                    Text(
                                        text = "${targetCollection?.name ?: "请选择合集"} (${targetCollection?.songCount ?: 0})",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = SongTheme.colors.textMain,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "▼",
                                    fontSize = 9.sp,
                                    color = SongTheme.colors.textMuted
                                )
                            }

                            DropdownMenu(
                                expanded = collectionDropdownExpanded,
                                onDismissRequest = { collectionDropdownExpanded = false },
                                modifier = Modifier
                                    .background(SongTheme.colors.bgCard)
                                    .border(1.dp, SongTheme.colors.border, RoundedCornerShape(6.dp))
                            ) {
                                collections.forEach { col ->
                                    DropdownMenuItem(
                                        text = {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(text = col.icon, fontSize = 13.sp)
                                                Text(
                                                    text = "${col.name} (${col.songCount})",
                                                    fontSize = 12.sp,
                                                    color = SongTheme.colors.textMain
                                                )
                                            }
                                        },
                                        onClick = {
                                            targetCollection = col
                                            collectionDropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Section 5: 导入清单预览 (具有滚动滑条并严格限制最大宽度)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(SongTheme.colors.bgCardSub)
                            .border(1.dp, SongTheme.colors.border, RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "导入清单预览 (共 $totalCount 首谱面):",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = SongTheme.colors.textMuted
                            )

                            LazyColumn(
                                state = previewListState,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(130.dp)
                                    .drawLazyListScrollbar(previewListState, color = SongTheme.colors.textSubtle)
                                    .padding(end = 6.dp)
                            ) {
                                itemsIndexed(previewItems, key = { _, item -> item.key }) { idx, item ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 2.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // Left container with weight(1f) to guarantee it never exceeds available space
                                        Row(
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(end = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "${idx + 1}. ",
                                                fontSize = 10.sp,
                                                fontFamily = FontFamily.Monospace,
                                                color = SongTheme.colors.textSubtle
                                            )
                                            Text(
                                                text = buildAnnotatedString {
                                                    withStyle(SpanStyle(fontWeight = FontWeight.Medium, color = SongTheme.colors.textMain)) {
                                                        append(item.title)
                                                    }
                                                    withStyle(SpanStyle(color = SongTheme.colors.textMuted, fontSize = 10.sp)) {
                                                        append(" (${item.artist})")
                                                    }
                                                },
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                        }

                                        // Right side difficulty tag (shrink-0, fixed / right-aligned)
                                        Text(
                                            text = "${item.diffLabel} ${String.format(Locale.US, "%.1f", item.levelValue)}",
                                            fontSize = 10.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = SongTheme.colors.textMuted,
                                            maxLines = 1
                                        )
                                    }
                                }

                                if (totalCount > previewItems.size) {
                                    item {
                                        Text(
                                            text = "… 还有 ${totalCount - previewItems.size} 首",
                                            fontSize = 10.sp,
                                            color = SongTheme.colors.textMuted,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 4.dp),
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }

                                if (totalCount == 0) {
                                    item {
                                        Text(
                                            text = "没有符合条件的谱面",
                                            fontSize = 11.sp,
                                            color = SongTheme.colors.textMuted,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 16.dp),
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Footer Actions (Fixed)
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(
                        modifier = Modifier.fillMaxWidth(),
                        thickness = 1.dp,
                        color = SongTheme.colors.border.copy(alpha = 0.6f)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Cancel button
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(SongTheme.colors.bgCardSub)
                                .clickable(onClick = onDismiss)
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "取消",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = SongTheme.colors.textMain
                            )
                        }

                        // Confirm button
                        val canConfirm = totalCount > 0
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    if (canConfirm) Color(0xFF2563EB) else Color(0xFF2563EB).copy(alpha = 0.4f)
                                )
                                .clickable(enabled = canConfirm) {
                                    viewModel.batchImport(targetCollection, matches.map { it.key })
                                }
                                .padding(horizontal = 18.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "确认导入！",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun CollectionSummary.ifEmptyOrNull(fallback: CollectionSummary?): CollectionSummary {
    return if (this.name.isNotEmpty()) this else (fallback ?: this)
}
