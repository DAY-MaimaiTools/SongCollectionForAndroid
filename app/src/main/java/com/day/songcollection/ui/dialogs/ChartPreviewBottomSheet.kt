package com.day.songcollection.ui.dialogs

import android.media.MediaPlayer
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.day.songcollection.theme.SongTheme
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.day.songcollection.model.*
import com.day.songcollection.preview.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChartPreviewBottomSheet(song: Song, type: ChartType, difficulty: Difficulty, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SongTheme.colors.bgApp,
        contentColor = SongTheme.colors.textMain
    ) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("谱面预览", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = SongTheme.colors.textMain)
            Text("${song.title} · ${type.label} ${difficulty.fullName}", color = SongTheme.colors.textMuted)
            var retry by remember { mutableIntStateOf(0) }
            val resourceId = if (type == ChartType.UTAGE) song.chart(type, difficulty)?.diffId?.toString() ?: song.id else song.id
            key(resourceId, type, difficulty, retry) {
                val context = LocalContext.current.applicationContext
                var assets by remember { mutableStateOf<PreviewAssets?>(null) }
                var error by remember { mutableStateOf<String?>(null) }
                LaunchedEffect(Unit) {
                    try { assets = loadPreview(context, resourceId, type, difficulty) }
                    catch (e: CancellationException) { throw e }
                    catch (e: Exception) { error = e.localizedMessage ?: "预览加载失败" }
                }
                val loaded = assets
                when {
                    error != null -> { Text(error.orEmpty(), color = SongTheme.colors.textMain); TextButton(onClick = { retry++ }) { Text("重试") } }
                    loaded == null -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator(Modifier.size(24.dp)); Text("正在准备谱面和音频…")
                    }
                    else -> Playback(loaded) { error = it }
                }
            }
        }
    }
}

@Composable
private fun Playback(assets: PreviewAssets, onError: (String) -> Unit) {
    val owner = LocalLifecycleOwner.current
    val player = remember { MediaPlayer() }
    val context = LocalContext.current.applicationContext
    val options = remember { PreviewOptions(context.getSharedPreferences("chart_preview", 0)) }
    var soundsReady by remember { mutableStateOf(false) }
    val clock = remember { PreviewClock() }
    val sounds = remember(assets) { PreviewSounds(context, assets.events, clock) { ok ->
        soundsReady = ok
        if (!ok) onError("无法加载谱面音效")
    } }
    DisposableEffect(sounds) { onDispose { sounds.release() } }
    var duration by remember { mutableIntStateOf(0) }; var position by remember { mutableIntStateOf(0) }
    var playing by remember { mutableStateOf(false) }; var drag by remember { mutableStateOf<Int?>(null) }
    var seeking by remember { mutableStateOf<Int?>(null) }; var speed by remember { mutableFloatStateOf(1f) }
    fun transport(ms: Int, rate: Float) { clock.sync(ms,rate); sounds.transport(ms,rate) }
    DisposableEffect(player) {
        player.setOnPreparedListener { duration = it.duration }
        player.setOnSeekCompleteListener { position = it.currentPosition; transport(position, if (playing) speed else 0f); seeking = null }
        player.setOnCompletionListener { playing = false; position = duration; transport(duration,0f) }
        player.setOnErrorListener { _, _, _ -> assets.music.delete(); onError("无法播放缓存的音频"); true }
        try { player.setDataSource(assets.music.absolutePath); player.prepareAsync() }
        catch (e: Exception) { assets.music.delete(); onError("无法打开缓存的音频") }
        onDispose { player.setOnErrorListener(null); player.setOnCompletionListener(null); player.setOnPreparedListener(null); player.setOnSeekCompleteListener(null); player.release() }
    }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE && playing) { player.pause(); position = player.currentPosition; transport(position,0f); playing = false }
        }
        owner.lifecycle.addObserver(observer); onDispose { owner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(duration, options.music) { if (duration > 0) player.setVolume(options.music, options.music) }
    LaunchedEffect(options.answer, options.hit) { sounds.volume(options.answer, options.hit) }
    LaunchedEffect(playing) { while (playing) {
        if (seeking == null) { position = player.currentPosition; clock.sync(position,speed) }
        delay(100)
    } }
    if (duration <= 0 || !soundsReady) { CircularProgressIndicator(); return }
    fun seek(target: Int) {
        val ms = target.coerceIn(0, duration)
        transport(ms,0f); seeking = ms; player.seekTo(ms.toLong(), MediaPlayer.SEEK_CLOSEST)
    }
    AndroidView(factory = { ChartStage(it, assets) }, modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp).aspectRatio(1f).clipToBounds(), update = { stage ->
        stage.scrollSpeed = options.scroll; stage.settings = options.display
        stage.slideDelayStep = options.slideDelayStep
        val preview = drag ?: seeking
        stage.clock = { preview ?: clock.now() }
        stage.running = playing && preview == null; stage.requestFrame()
    })
    Slider(value = (drag ?: seeking ?: position).toFloat().coerceIn(0f,duration.toFloat()), valueRange = 0f..duration.toFloat(),
        onValueChange = { drag = it.toInt() }, onValueChangeFinished = {
            drag?.let(::seek); drag = null
        })
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = {
            if (playing) { player.pause(); position = player.currentPosition; transport(position,0f) } else {
                val start = if (position >= duration) 0 else player.currentPosition
                player.start(); player.playbackParams = player.playbackParams.setSpeed(speed)
                if (seeking == null) transport(start,speed)
            }
            playing = !playing
        }) { Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, if (playing) "暂停" else "播放") }
        Text("${clockText(drag ?: seeking ?: position)} / ${clockText(duration)}", modifier = Modifier.weight(1f))
        TextButton(onClick = {
            val speeds = listOf(.5f, .75f, 1f, 1.25f, 1.5f); speed = speeds[(speeds.indexOf(speed)+1)%speeds.size]
            if (playing) { player.playbackParams = player.playbackParams.setSpeed(speed); if (seeking == null) transport(player.currentPosition,speed) }
        }) { Text("${speed}×") }
    }
    var panel by remember { mutableStateOf<String?>(null) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (label in listOf("Simai 原文", "预览设置")) {
            FilterChip(selected = panel == label, onClick = { panel = if (panel == label) null else label }, label = { Text(label) })
        }
    }
    when (panel) {
        "Simai 原文" -> SimaiLines(assets.lines, drag ?: seeking ?: position, ::seek)
        "预览设置" -> options.Controls()
    }
}

private fun clockText(ms: Int) = "${ms/60000}:${(ms/1000%60).toString().padStart(2, '0')}"
