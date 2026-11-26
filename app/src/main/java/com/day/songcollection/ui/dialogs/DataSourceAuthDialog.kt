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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.day.songcollection.MainActivity
import com.day.songcollection.data.extractUsagiUuid
import com.day.songcollection.theme.SongTheme
import com.day.songcollection.viewmodel.SettingsViewModel
import kotlinx.coroutines.launch

data class ScoreAuthConfig(
    val sourceId: String,
    val title: String,
    val subtitle: String,
    val credentialLabel: String,
    val placeholder: String,
    val helpUrl: String,
    val emptyError: String,
    val errorCode: String,
    val showNfc: Boolean = false
)

fun scoreAuthConfig(sourceId: String): ScoreAuthConfig = when (sourceId) {
    "lxns" -> ScoreAuthConfig(
        sourceId = "lxns",
        title = "🔑 落雪查分数据源认证",
        subtitle = "请输入您的落雪账号个人 API 密钥，可前往落雪控制台生成。",
        credentialLabel = "落雪 API 密钥 (Token / Secret Key)",
        placeholder = "lxns_sec_9f82a17c4b0e5d893f21a8...",
        helpUrl = "https://maimai.lxns.net/user/profile",
        emptyError = "请填写落雪账号个人 API 密钥",
        errorCode = "ERR_INVALID_TOKEN"
    )
    "diving_fish", "divingfish" -> ScoreAuthConfig(
        sourceId = "divingfish",
        title = "🔑 水鱼查分数据源认证",
        subtitle = "请输入您的水鱼账号成绩导入 Token 以同步最新成绩。",
        credentialLabel = "成绩导入 Token",
        placeholder = "请输入水鱼导入 Token...",
        helpUrl = "https://www.diving-fish.com/maimaidx/prober/#Profile",
        emptyError = "请填写水鱼导入 Token",
        errorCode = "ERR_INVALID_TOKEN"
    )
    else -> ScoreAuthConfig(
        sourceId = "usagi",
        title = "🔑 UsagiCard 兔卡认证",
        subtitle = "请输入您的 UsagiCard 卡片 UUID，或使用设备 NFC 贴卡自动读取。",
        credentialLabel = "卡片 UUID",
        placeholder = "xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx",
        helpUrl = "https://uc.turou.fun/",
        emptyError = "请先填写兔卡 UUID 凭证",
        errorCode = "ERR_INVALID_UUID",
        showNfc = true
    )
}

@Composable
fun DataSourceAuthDialog(
    sourceId: String,
    viewModel: SettingsViewModel,
    onMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val config = remember(sourceId) { scoreAuthConfig(sourceId) }
    val saved = viewModel.credentialOf(config.sourceId)
    var input by remember(saved) { mutableStateOf(saved) }
    var rememberCredential by remember { mutableStateOf(true) }
    var showPassword by remember { mutableStateOf(false) }
    var isSyncing by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var errorCode by remember { mutableStateOf<String?>(null) }
    var nfcNoticeVisible by remember { mutableStateOf(false) }
    var nfcNotice by remember { mutableStateOf("请将 UsagiCard 贴近设备 NFC 识别区域...") }
    var oauthMode by remember { mutableStateOf(false) }
    var authorizationCode by remember { mutableStateOf("") }

    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val activity = context as? MainActivity

    DisposableEffect(activity, config.showNfc) {
        if (config.showNfc) activity?.setNfcListening(true)
        onDispose { activity?.setNfcListening(false) }
    }

    fun startSync(value: String) {
        isSyncing = true
        errorMessage = null
        errorCode = null
        coroutineScope.launch {
            val result = if (oauthMode) viewModel.completeLxnsOAuth(value, onMessage)
                else viewModel.syncScoreSource(config.sourceId, value, rememberCredential, onMessage)
            isSyncing = false
            result.fold(
                onSuccess = { onDismiss() },
                onFailure = { err ->
                    errorMessage = err.message ?: "同步失败，请检查凭证是否有效"
                    errorCode = config.errorCode
                }
            )
        }
    }

    if (config.showNfc) {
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
                    input = uuid
                    errorMessage = null
                    nfcNotice = "读取成功：$uuid"
                    nfcNoticeVisible = true
                    if (!isSyncing) startSync(uuid)
                }
            }
        }
    }

    Dialog(
        onDismissRequest = { if (!isSyncing) onDismiss() },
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
                            text = config.title,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = SongTheme.colors.textMain
                        )
                        Text(
                            text = config.subtitle,
                            fontSize = 11.sp,
                            color = SongTheme.colors.textMuted,
                            lineHeight = 15.sp
                        )
                    }
                    Box(
                        modifier = Modifier
                            .padding(start = 8.dp)
                            .size(28.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(SongTheme.colors.bgCardSub)
                            .clickable(enabled = !isSyncing, onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("✕", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = SongTheme.colors.textMuted)
                    }
                }

                HorizontalDivider(thickness = 1.dp, color = SongTheme.colors.border.copy(alpha = 0.6f))

                if (config.sourceId == "lxns") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(enabled = !isSyncing, onClick = { oauthMode = false; errorMessage = null }) {
                            Text("个人密钥")
                        }
                        TextButton(enabled = !isSyncing, onClick = { oauthMode = true; errorMessage = null }) {
                            Text("OAuth 授权")
                        }
                    }
                    if (oauthMode) {
                        Text("在浏览器完成授权后，返回 App 填写授权码。OAuth 令牌将保存在本地。", fontSize = 11.sp, color = SongTheme.colors.textMuted)
                        OutlinedButton(enabled = !isSyncing, onClick = {
                            isSyncing = true
                            coroutineScope.launch {
                                try {
                                    val url = viewModel.beginLxnsOAuth()
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                    authorizationCode = ""
                                    errorMessage = null
                                } catch (e: Exception) {
                                    errorMessage = e.message ?: "无法打开浏览器授权"
                                } finally {
                                    isSyncing = false
                                }
                            }
                        }) { Text("打开浏览器授权") }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (oauthMode) "落雪 OAuth 授权码" else config.credentialLabel,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = SongTheme.colors.textMain
                        )
                        Text(
                            text = "如何获取密钥？ ↗",
                            fontSize = 11.sp,
                            color = SongTheme.colors.primary,
                            modifier = Modifier.clickable {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(config.helpUrl)))
                                }
                            }
                        )
                    }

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
                                 if ((if (oauthMode) authorizationCode else input).isEmpty()) {
                                    Text(
                                        text = if (oauthMode) "请输入授权码..." else config.placeholder,
                                        fontSize = 12.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = SongTheme.colors.textSubtle,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = if (oauthMode) authorizationCode else input,
                                    onValueChange = {
                                        if (oauthMode) authorizationCode = it else input = it
                                        errorMessage = null
                                    },
                                    singleLine = true,
                                    enabled = !isSyncing,
                                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                    textStyle = TextStyle(
                                        color = SongTheme.colors.textMain,
                                        fontSize = 12.sp,
                                        fontFamily = FontFamily.Monospace
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            Text(
                                text = if (showPassword) "🙈" else "👁",
                                fontSize = 13.sp,
                                modifier = Modifier
                                    .padding(start = 6.dp)
                                    .clickable { showPassword = !showPassword }
                            )
                        }
                    }
                }

                if (config.showNfc) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                                Text("📱", fontSize = 16.sp)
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
                                                runCatching { context.startActivity(Intent(Settings.ACTION_NFC_SETTINGS)) }
                                            }
                                            else -> {
                                                nfcNotice = "请将 UsagiCard 贴近设备 NFC 识别区域..."
                                                nfcNoticeVisible = true
                                                activity?.setNfcListening(true)
                                            }
                                        }
                                    }
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                Text("通过 NFC 扫卡", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = SongTheme.colors.primary)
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
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "ℹ️ $nfcNotice",
                                    fontSize = 10.5.sp,
                                    color = SongTheme.colors.primary,
                                    lineHeight = 14.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "✕",
                                    fontSize = 11.sp,
                                    color = SongTheme.colors.primary,
                                    modifier = Modifier.clickable { nfcNoticeVisible = false }
                                )
                            }
                        }
                    }
                }

                if (!oauthMode) Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !isSyncing) { rememberCredential = !rememberCredential },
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
                    Text("记住凭证（保存在本地存储中）", fontSize = 11.5.sp, color = SongTheme.colors.textMain)
                }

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
                                Text("⚠️", fontSize = 12.sp)
                                Text("同步校验失败", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = errorTitleColor)
                            }
                            Text("错误代码: ${errorCode ?: "ERR_SYNC_FAILED"}", fontSize = 10.sp, color = Color(0xFFEF4444))
                        }
                        Text(errorMessage ?: "", fontSize = 10.5.sp, color = errorTextColor, lineHeight = 15.sp)
                    }
                }

                HorizontalDivider(thickness = 1.dp, color = SongTheme.colors.border.copy(alpha = 0.6f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(SongTheme.colors.bgCardSub)
                            .border(1.dp, SongTheme.colors.border, RoundedCornerShape(6.dp))
                            .clickable(enabled = !isSyncing) {
                                input = ""
                                authorizationCode = ""
                                errorMessage = null
                                errorCode = null
                                nfcNoticeVisible = false
                                viewModel.clearScoreCredential(config.sourceId, onMessage)
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text("清除历史凭证", fontSize = 11.5.sp, color = SongTheme.colors.textMuted)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(SongTheme.colors.bgCardSub)
                                .border(1.dp, SongTheme.colors.border, RoundedCornerShape(6.dp))
                                .clickable(enabled = !isSyncing, onClick = onDismiss)
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text("取消", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = SongTheme.colors.textMain)
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (isSyncing) SongTheme.colors.primary.copy(alpha = 0.6f) else SongTheme.colors.primary)
                                .clickable(enabled = !isSyncing) {
                                    val trimmed = (if (oauthMode) authorizationCode else input).trim()
                                    if (trimmed.isEmpty()) {
                                        errorMessage = if (oauthMode) "请填写授权码" else config.emptyError
                                        errorCode = "ERR_EMPTY"
                                        return@clickable
                                    }
                                    startSync(trimmed)
                                }
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (isSyncing) {
                                    CircularProgressIndicator(modifier = Modifier.size(13.dp), strokeWidth = 2.dp, color = Color.White)
                                    Text("验证同步中...", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                } else {
                                    Text("🔄", fontSize = 12.sp)
                                    Text("验证并同步更新", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
