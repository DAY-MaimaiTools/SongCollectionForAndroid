package com.day.songcollection.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.day.songcollection.model.SortDirection
import com.day.songcollection.model.SortField
import com.day.songcollection.model.SortState
import com.day.songcollection.theme.SongTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SortBottomSheet(
    sortState: SortState,
    hasPlayCounts: Boolean,
    onDismiss: () -> Unit,
    onApply: (SortState) -> Unit,
    onReset: () -> Unit,
    defaultSort: SortState = SortState(),
    sortFields: List<SortField> = SortField.collectionFields
) {
    var currentSort by remember(sortState, hasPlayCounts) { mutableStateOf(sortState) }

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
                    Text(text = "⇅", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text(
                        text = "曲目排序选项",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = SongTheme.colors.textMain
                    )
                }

                Text(
                    text = "恢复默认",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = SongTheme.colors.primary,
                    modifier = Modifier.clickable {
                        onReset()
                        currentSort = defaultSort
                    }
                )
            }

            // Direction Segment
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(SongTheme.colors.bgCardSub)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SortDirection.entries.forEach { dir ->
                    val isSelected = currentSort.direction == dir
                    val bg = if (isSelected) SongTheme.colors.bgCard else Color.Transparent
                    val border = if (isSelected) Modifier.border(1.dp, SongTheme.colors.border, RoundedCornerShape(8.dp)) else Modifier

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .then(border)
                            .background(bg)
                            .clickable { currentSort = currentSort.copy(direction = dir) }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = dir.label,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) SongTheme.colors.primary else SongTheme.colors.textMuted
                        )
                    }
                }
            }

            // Sort Options List
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(SongTheme.colors.bgCard)
                    .border(1.dp, SongTheme.colors.border, RoundedCornerShape(12.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                sortFields.filter { hasPlayCounts || it != SortField.PLAY_COUNT }.forEach { field ->
                    val isSelected = currentSort.field == field
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { currentSort = currentSort.copy(field = field) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(text = field.icon, fontSize = 16.sp)
                            Column {
                                Text(
                                    text = field.label,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isSelected) SongTheme.colors.primary else SongTheme.colors.textMain
                                )
                                Text(
                                    text = field.description,
                                    fontSize = 10.5.sp,
                                    color = SongTheme.colors.textMuted
                                )
                            }
                        }

                        RadioButton(
                            selected = isSelected,
                            onClick = { currentSort = currentSort.copy(field = field) },
                            colors = RadioButtonDefaults.colors(selectedColor = SongTheme.colors.primary)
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
                        onApply(currentSort)
                        onDismiss()
                    },
                    modifier = Modifier.weight(2f),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SongTheme.colors.primary)
                ) {
                    Text(
                        text = "应用排序规则",
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
