package com.day.songcollection.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.day.songcollection.model.CollectionSummary
import com.day.songcollection.theme.SongTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollectionSelectorDialog(
    collections: List<CollectionSummary>,
    selectedCollection: CollectionSummary,
    onSelect: (CollectionSummary) -> Unit,
    onCreateCollection: (name: String) -> Unit,
    onUpdateCollection: (id: String, name: String) -> Unit,
    onRefreshCollection: (id: String) -> Unit,
    onDeleteCollection: (id: String) -> Unit,
    onDismiss: () -> Unit
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingTarget by remember { mutableStateOf<CollectionSummary?>(null) }
    var deletingTarget by remember { mutableStateOf<CollectionSummary?>(null) }

    val systemCollections = remember(collections) { collections.filter { it.isSystem } }
    val customCollections = remember(collections) { collections.filter { !it.isSystem } }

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header with Action Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "合集管理",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = SongTheme.colors.textMain
                    )
                    Text(
                        text = "共 ${collections.size} 个合集",
                        fontSize = 11.sp,
                        color = SongTheme.colors.textMuted
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Create Action Button
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(SongTheme.colors.primary)
                            .clickable { showCreateDialog = true }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "新建合集",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }

                    // Close Button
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
            }

            if (systemCollections.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "系统内置",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = SongTheme.colors.textMain
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(SongTheme.colors.bgCardSub)
                            .padding(horizontal = 6.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = "${systemCollections.size}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = SongTheme.colors.textMuted
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(SongTheme.colors.bgCard)
                        .border(1.dp, SongTheme.colors.border, RoundedCornerShape(12.dp))
                ) {
                    systemCollections.forEachIndexed { index, col ->
                        val isSelected = col.id == selectedCollection.id
                        CollectionItemRow(
                            collection = col,
                            isSelected = isSelected,
                            onSelect = { onSelect(col) },
                            onRefresh = { onRefreshCollection(col.id) },
                            onEdit = null,
                            onDelete = null
                        )
                        if (index < systemCollections.lastIndex) {
                            HorizontalDivider(color = SongTheme.colors.border, thickness = 0.8.dp)
                        }
                    }
                }
            }

            // Partition 2: 用户自定义
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "用户自定义",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = SongTheme.colors.textMain
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(SongTheme.colors.primary.copy(alpha = 0.12f))
                                .padding(horizontal = 6.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "${customCollections.size}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = SongTheme.colors.primary
                            )
                        }
                    }
                }

                if (customCollections.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(SongTheme.colors.bgCard)
                            .border(1.dp, SongTheme.colors.border, RoundedCornerShape(12.dp))
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "暂无自定义合集",
                                fontSize = 13.sp,
                                color = SongTheme.colors.textMuted
                            )
                            Text(
                                text = "点击右上角「新建合集」",
                                fontSize = 11.sp,
                                color = SongTheme.colors.textSubtle
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(SongTheme.colors.bgCard)
                            .border(1.dp, SongTheme.colors.border, RoundedCornerShape(12.dp))
                    ) {
                        customCollections.forEachIndexed { index, col ->
                            val isSelected = col.id == selectedCollection.id
                            CollectionItemRow(
                                collection = col,
                                isSelected = isSelected,
                                onSelect = { onSelect(col) },
                                onRefresh = { onRefreshCollection(col.id) },
                                onEdit = { editingTarget = col },
                                onDelete = { deletingTarget = col }
                            )
                            if (index < customCollections.lastIndex) {
                                HorizontalDivider(color = SongTheme.colors.border, thickness = 0.8.dp)
                            }
                        }
                    }
                }
            }
        }
    }

    // Create Collection Dialog
    if (showCreateDialog) {
        CollectionFormDialog(
            dialogTitle = "新建自定义合集",
            initialName = "",
            confirmButtonText = "创建",
            onConfirm = { name ->
                onCreateCollection(name)
                showCreateDialog = false
            },
            onDismiss = { showCreateDialog = false }
        )
    }

    // Edit Collection Dialog
    editingTarget?.let { target ->
        CollectionFormDialog(
            dialogTitle = "编辑合集信息",
            initialName = target.name,
            confirmButtonText = "保存修改",
            onConfirm = { name ->
                onUpdateCollection(target.id, name)
                editingTarget = null
            },
            onDismiss = { editingTarget = null }
        )
    }

    // Delete Confirmation Dialog
    deletingTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingTarget = null },
            title = {
                Text(
                    text = "删除合集确认",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = SongTheme.colors.textMain
                )
            },
            text = {
                Text(
                    text = "确定要删除合集「${target.name}」吗？此操作无法撤销。",
                    fontSize = 13.sp,
                    color = SongTheme.colors.textMuted
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteCollection(target.id)
                        deletingTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(text = "确认删除", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { deletingTarget = null },
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(text = "取消", fontSize = 12.sp, color = SongTheme.colors.textMain)
                }
            },
            containerColor = SongTheme.colors.bgApp,
            shape = RoundedCornerShape(14.dp)
        )
    }
}

@Composable
private fun CollectionItemRow(
    collection: CollectionSummary,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onRefresh: () -> Unit,
    onEdit: (() -> Unit)?,
    onDelete: (() -> Unit)?
) {
    val bg = if (isSelected) SongTheme.colors.primary.copy(alpha = 0.08f) else Color.Transparent

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(bg)
            .clickable(onClick = onSelect)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = collection.name,
                        modifier = Modifier.weight(1f, fill = false),
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isSelected) SongTheme.colors.primary else SongTheme.colors.textMain
                    )
                    if (isSelected) {
                        Text(
                            text = "当前",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = SongTheme.colors.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(SongTheme.colors.primary.copy(alpha = 0.12f))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${collection.songCount} 首 · 均 ${String.format("%.2f%%", collection.avgAchievement)} · AP ${collection.apCount}",
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    fontSize = 11.sp,
                    color = SongTheme.colors.textMuted
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CollectionRowAction("更新", onRefresh)
            // Action buttons for custom collections
            if (onEdit != null) {
                CollectionRowAction("编辑", onEdit)
            }

            if (onDelete != null) {
                CollectionRowAction("删除", onDelete)
            }
        }
    }
}

@Composable
private fun CollectionRowAction(label: String, onClick: () -> Unit) {
    Text(
        text = label,
        fontSize = 11.sp,
        color = SongTheme.colors.primary,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(SongTheme.colors.bgCardSub)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp)
    )
}

@Composable
private fun CollectionFormDialog(
    dialogTitle: String,
    initialName: String,
    confirmButtonText: String,
    onConfirm: (name: String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialName) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = SongTheme.colors.bgApp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Title
                Text(
                    text = dialogTitle,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = SongTheme.colors.textMain
                )

                // Name Input
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "合集名称",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = SongTheme.colors.textMuted
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(SongTheme.colors.bgCard)
                            .border(1.dp, SongTheme.colors.border, RoundedCornerShape(8.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        if (name.isEmpty()) {
                            Text(
                                text = "例如：13+ 冲刺单、底力练习曲...",
                                fontSize = 13.sp,
                                color = SongTheme.colors.textSubtle
                            )
                        }
                        BasicTextField(
                            value = name,
                            onValueChange = { name = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = SongTheme.colors.textMain,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // Buttons Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(text = "取消", color = SongTheme.colors.textMuted, fontSize = 13.sp)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (name.isNotBlank()) {
                                onConfirm(name.trim())
                            }
                        },
                        enabled = name.isNotBlank(),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SongTheme.colors.primary)
                    ) {
                        Text(
                            text = confirmButtonText,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}
