package com.day.songcollection.ui.dialogs

import android.content.Intent
import android.net.Uri
import android.provider.Settings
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.day.songcollection.MainActivity
import com.day.songcollection.data.extractUsagiUuid
import com.day.songcollection.theme.SongTheme
import com.day.songcollection.viewmodel.MainViewModel
import kotlinx.coroutines.launch

@Composable
fun UsagiAuthDialog(
    viewModel: MainViewModel,
    onDismiss: () -> Unit
) {
    val currentUuid by viewModel.usagiUuid.collectAsState()
    var uuidInput by remember(currentUuid) { mutableStateOf(currentUuid) }
    var rememberCredential by remember { mutableStateOf(true) }
    var isSyncing by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var errorCode by remember { mutableStateOf<String?>(null) }
    var nfcNoticeVisible by remember { mutableStateOf(false) }
    var nfcNotice by remember { mutableStateOf("请将 UsagiCard 贴近设备 NFC 识别区域...") }

    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val activity = context as? MainActivity

    DisposableEffect(activity) {
        activity?.setNfcListening(true)
        onDispose { activity?.setNfcListening(false) }
    }

    fun startSync(uuid: String) {
        isSyncing = true
        errorMessage = null
        errorCode = null
        coroutineScope.launch {
            val result = viewModel.syncUsagi(uuid, rememberCredential)
            isSyncing = false
            result.fold(
                onSuccess = { onDismiss() },
                onFailure = { err ->
                    errorMessage = err.message ?: "请求 Usagi API 失败，请检查 UUID 是否有效"
                    errorCode = "ERR_INVALID_UUID"
                }
            )
        }
    }

    LaunchedEffect(activity) {
        activity ?: return@LaunchedEffect
        activity.nfcPayloads.collect { raw ->
            val uuid = extractUsagiUuid(raw)
            if (uuid == null) {
                errorMessage = "无效的UsagiCard"
                errorCode = "ERR_INVALID_NFC"
                nfcNotice = "读取失败，请重试贴卡"
                nfcNoticeVisible = true
            } else {
                uuidInput = uuid
                errorMessage = null
                nfcNotice = "读取成功：$uuid"
                nfcNoticeVisible = true
                if (!isSyncing) startSync(uuid)
            }
        }
    }

    Dialog(
        onDismissRequest = {
            if (!isSyncing) onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = SongTheme.colors.bgCard),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 500.dp)
                .border(1.dp, SongTheme.colors.border, RoundedCornerShape(16.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Dialog Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "🔑 数据源更新",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = SongTheme.colors.textMain
                        )
                        Text(
                            text = "请输入对应平台的授权凭证或 API 密钥以同步最新个人成绩与数据",
                            fontSize = 11.sp,
                            color = SongTheme.colors.textMuted,
                            lineHeight = 15.sp
                        )
                    }

                    // Close button
                    Box(
                        modifier = Modifier
                            .padding(start = 8.dp)
                            .size(28.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(SongTheme.colors.bgCardSub)
                            .clickable(enabled = !isSyncing, onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "✕",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = SongTheme.colors.textMuted
                        )
                    }
                }

                HorizontalDivider(
                    thickness = 1.dp,
                    color = SongTheme.colors.border.copy(alpha = 0.6f)
                )

                // Form Section
                // Credential Field Group
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "卡片 UUID (Token / Secret Key)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = SongTheme.colors.textMain
                        )

                        Text(
                            text = "如何获取密钥？ ↗",
                            fontSize = 11.sp,
                            color = SongTheme.colors.primary,
                            modifier = Modifier.clickable {
                                try {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://uc.turou.fun/"))
                                    context.startActivity(intent)
                                } catch (_: Exception) {}
                            }
                        )
                    }

                    // Input Box
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(SongTheme.colors.bgCardSub)
                            .border(1.dp, SongTheme.colors.border, RoundedCornerShape(8.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                if (uuidInput.isEmpty()) {
                                    Text(
                                        text = "xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx",
                                        fontSize = 12.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = SongTheme.colors.textSubtle,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = uuidInput,
                                    onValueChange = {
                                        uuidInput = it
                                        errorMessage = null
                                    },
                                    singleLine = true,
                                    enabled = !isSyncing,
                                    textStyle = TextStyle(
                                        color = SongTheme.colors.textMain,
                                        fontSize = 12.sp,
                                        fontFamily = FontFamily.Monospace
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            if (uuidInput.isNotEmpty() && !isSyncing) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(SongTheme.colors.border.copy(alpha = 0.5f))
                                        .clickable {
                                            uuidInput = ""
                                            errorMessage = null
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "✕",
                                        fontSize = 10.sp,
                                        color = SongTheme.colors.textMuted
                                    )
                                }
                            }
                        }
                    }
                }

                // NFC Prompt Box
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(SongTheme.colors.bgCardSub)
                            .border(1.dp, SongTheme.colors.border, RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f, fill = false),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(text = "📱", fontSize = 16.sp)
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "支持通过设备 NFC 贴卡自动读取卡片 UUID",
                                    fontSize = 11.sp,
                                    color = SongTheme.colors.textMuted,
                                    lineHeight = 15.sp
                                )
                                Text(
                                    text = if (activity?.isNfcSupported() == true) {
                                        "贴卡后自动填入 UUID 并同步"
                                    } else {
                                        "当前设备不支持 NFC，请手动输入"
                                    },
                                    fontSize = 9.5.sp,
                                    color = SongTheme.colors.textSubtle
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .padding(start = 6.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(SongTheme.colors.bgCard)
                                .border(1.dp, SongTheme.colors.border, RoundedCornerShape(6.dp))
                                .clickable {
                                    when {
                                        activity?.isNfcSupported() != true -> {
                                            nfcNotice = "当前设备不支持 NFC，请手动输入 UUID"
                                            nfcNoticeVisible = true
                                        }
                                        activity?.isNfcEnabled() != true -> {
                                            nfcNotice = "请先在系统设置中打开 NFC"
                                            nfcNoticeVisible = true
                                            try {
                                                context.startActivity(Intent(Settings.ACTION_NFC_SETTINGS))
                                            } catch (_: Exception) {
                                            }
                                        }
                                        else -> {
                                            nfcNotice = "请将 UsagiCard 贴近设备 NFC 识别区域..."
                                            nfcNoticeVisible = true
                                            activity?.setNfcListening(true)
                                        }
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "通过 NFC 扫卡",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = SongTheme.colors.primary
                            )
                        }
                    }

                    if (nfcNoticeVisible) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(SongTheme.colors.primary.copy(alpha = 0.08f))
                                .border(1.dp, SongTheme.colors.primary.copy(alpha = 0.25f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "ℹ️ $nfcNotice",
                                fontSize = 10.5.sp,
                                color = SongTheme.colors.primary,
                                lineHeight = 14.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                modifier = Modifier
                                    .padding(start = 4.dp)
                                    .clickable { nfcNoticeVisible = false }
                            ) {
                                Text(
                                    text = "✕",
                                    fontSize = 11.sp,
                                    color = SongTheme.colors.primary
                                )
                            }
                        }
                    }
                }

                // Options Row: Remember Checkbox
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !isSyncing) {
                            rememberCredential = !rememberCredential
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Checkbox(
                        checked = rememberCredential,
                        onCheckedChange = { rememberCredential = it },
                        enabled = !isSyncing,
                        colors = CheckboxDefaults.colors(
                            checkedColor = SongTheme.colors.primary,
                            checkmarkColor = Color.White
                        )
                    )
                    Text(
                        text = "记住凭证（保存在本地存储中）",
                        fontSize = 11.5.sp,
                        color = SongTheme.colors.textMain
                    )
                }

                // Error Display Area
                if (errorMessage != null) {
                    val isDark = SongTheme.colors.isDark
                    val errorBg = if (isDark) Color(0xFF3B1D22) else Color(0xFFFEF2F2)
                    val errorBorder = if (isDark) Color(0xFF7F1D1D) else Color(0xFFFECACA)
                    val errorTitleColor = if (isDark) Color(0xFFFCA5A5) else Color(0xFF991B1B)
                    val errorTextColor = if (isDark) Color(0xFFF87171) else Color(0xFFB91C1C)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(errorBg)
                            .border(1.dp, errorBorder, RoundedCornerShape(8.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(text = "⚠️", fontSize = 12.sp)
                                Text(
                                    text = "同步校验失败",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = errorTitleColor
                                )
                            }
                            Text(
                                text = "错误代码: ${errorCode ?: "ERR_SYNC_FAILED"}",
                                fontSize = 10.sp,
                                color = Color(0xFFEF4444)
                            )
                        }

                        Text(
                            text = errorMessage ?: "",
                            fontSize = 10.5.sp,
                            color = errorTextColor,
                            lineHeight = 15.sp
                        )
                    }
                }

                HorizontalDivider(
                    thickness = 1.dp,
                    color = SongTheme.colors.border.copy(alpha = 0.6f)
                )

                // Dialog Actions (Footer)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Clear Credential Button
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(SongTheme.colors.bgCardSub)
                            .border(1.dp, SongTheme.colors.border, RoundedCornerShape(6.dp))
                            .clickable(enabled = !isSyncing) {
                                uuidInput = ""
                                errorMessage = null
                                errorCode = null
                                nfcNoticeVisible = false
                                viewModel.clearUsagiCredential()
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "清除历史凭证",
                            fontSize = 11.5.sp,
                            color = SongTheme.colors.textMuted
                        )
                    }

                    // Right Buttons
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Cancel Button
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(SongTheme.colors.bgCardSub)
                                .border(1.dp, SongTheme.colors.border, RoundedCornerShape(6.dp))
                                .clickable(enabled = !isSyncing, onClick = onDismiss)
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "取消",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = SongTheme.colors.textMain
                            )
                        }

                        // Confirm & Sync Button
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    if (isSyncing) SongTheme.colors.primary.copy(alpha = 0.6f) else SongTheme.colors.primary
                                )
                                .clickable(enabled = !isSyncing) {
                                    val trimmed = uuidInput.trim()
                                    if (trimmed.isEmpty()) {
                                        errorMessage = "请先填写兔卡 UUID 凭证"
                                        errorCode = "ERR_EMPTY_UUID"
                                        return@clickable
                                    }
                                    startSync(trimmed)
                                }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (isSyncing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(13.dp),
                                        strokeWidth = 2.dp,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "验证同步中...",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                } else {
                                    Text(text = "🔄", fontSize = 12.sp)
                                    Text(
                                        text = "验证并同步更新",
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
    }
}
