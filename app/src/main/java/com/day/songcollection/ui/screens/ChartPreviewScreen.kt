package com.day.songcollection.ui.screens

import android.media.MediaPlayer
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import com.day.songcollection.ui.dialogs.PreviewOptions
import com.day.songcollection.ui.dialogs.SimaiLines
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
import kotlinx.coroutines.awaitCancellation

@Composable
internal fun ChartPreviewScreen(song: Song, type: ChartType, difficulty: Difficulty, onBack: () -> Unit, modifier: Modifier = Modifier) {
    BackHandler(onBack = onBack)
    Column(modifier.fillMaxSize().background(SongTheme.colors.bgApp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回曲目详情", tint = SongTheme.colors.textMain) }
            Text("谱面预览", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = SongTheme.colors.textMain)
        }
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
    var source by remember { mutableStateOf<PreviewAudio?>(null) }
    var duration by remember { mutableIntStateOf(0) }; var position by remember { mutableIntStateOf(0) }
    var playing by remember { mutableStateOf(false) }; var drag by remember { mutableStateOf<Int?>(null) }
    var seeking by remember { mutableStateOf<Int?>(null) }; var speed by remember { mutableFloatStateOf(1f) }
    val clock = remember { PreviewClock() }
    fun playbackMs() = clock.at(System.nanoTime()).toInt().coerceIn(0, duration)
    LaunchedEffect(assets) {
        try {
            PreviewAudio.useAudio(context, assets.music, assets.events) { audio ->
                audio.music = options.music; audio.answer = options.answer; audio.hit = options.hit
                audio.musicOffset = options.musicOffset; audio.soundOffset = options.soundOffset
                source = audio; player.setDataSource(audio); player.prepareAsync()
                audio.decoded.await()
                if (duration > 0) duration = audio.durationMs()
                awaitCancellation()
            }
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { onError("无法准备预览音频：${e.localizedMessage}") }
    }
    DisposableEffect(player) {
        player.setOnPreparedListener { duration = source?.durationMs() ?: it.duration }
        player.setOnSeekCompleteListener { position = it.currentPosition; clock.reset(position, speed = if (playing) speed else 0f); seeking = null }
        player.setOnCompletionListener { playing = false; position = duration; clock.reset(position) }
        player.setOnErrorListener { _, _, _ -> onError("无法播放预览音频"); true }
        onDispose { player.setOnErrorListener(null); player.setOnCompletionListener(null); player.setOnPreparedListener(null); player.setOnSeekCompleteListener(null); source?.close(); player.release() }
    }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE && playing) { player.pause(); position = player.currentPosition; clock.reset(position); playing = false }
        }
        owner.lifecycle.addObserver(observer); onDispose { owner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(source,options.music,options.answer,options.hit) {
        source?.let { it.music = options.music; it.answer = options.answer; it.hit = options.hit }
    }
    LaunchedEffect(source,options.musicOffset,options.soundOffset) {
        val audio = source ?: return@LaunchedEffect
        if (audio.musicOffset != options.musicOffset || audio.soundOffset != options.soundOffset) {
            audio.musicOffset = options.musicOffset; audio.soundOffset = options.soundOffset
            if (duration > 0) {
                duration = audio.durationMs()
                val target = (seeking ?: player.currentPosition).coerceIn(0,duration)
                seeking = target; clock.reset(target); player.seekTo(target.toLong(),MediaPlayer.SEEK_CLOSEST)
            }
        }
    }
    LaunchedEffect(playing) { while (playing) {
        if (seeking == null) {
            val ms = player.currentPosition
            clock.sync(ms, System.nanoTime(), if (player.isPlaying) speed else 0f)
            position = ms.coerceIn(0, duration)
            if (ms >= duration) { player.pause(); playing = false; position = duration; clock.reset(position); break }
        }
        delay(100)
    } }
    fun seek(target: Int) {
        val ms = target.coerceIn(0, duration)
        clock.reset(ms); seeking = ms; player.seekTo(ms.toLong(), MediaPlayer.SEEK_CLOSEST)
    }
    AndroidView(factory = { ChartStage(it, assets) }, modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp).aspectRatio(1f).clipToBounds(), update = { stage ->
        stage.scrollSpeed = options.scroll; stage.settings = options.display
        stage.slideDelayStep = options.slideDelayStep
        val preview = drag ?: seeking
        val end = duration.toDouble()
        stage.clock = { frame -> preview?.toDouble() ?: clock.at(frame).coerceIn(0.0, end) }
        stage.running = playing && preview == null; stage.requestFrame()
    })
    if (duration <= 0) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CircularProgressIndicator(Modifier.size(24.dp)); Text("正在准备播放音频…")
        }
        return
    }
    Slider(value = (drag ?: seeking ?: position).toFloat().coerceIn(0f,duration.toFloat()), valueRange = 0f..duration.toFloat(),
        onValueChange = { drag = it.toInt() }, onValueChangeFinished = {
            drag?.let(::seek); drag = null
        })
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = {
            if (playing) { player.pause(); position = player.currentPosition; clock.reset(position) } else {
                if (position >= duration && seeking == null) seek(0)
                player.start(); player.playbackParams = player.playbackParams.setSpeed(speed)
                if (seeking == null) clock.reset(player.currentPosition, speed = speed)
            }
            playing = !playing
        }) { Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, if (playing) "暂停" else "播放") }
        Text("${clockText(drag ?: seeking ?: position)} / ${clockText(duration)}", modifier = Modifier.weight(1f))
        TextButton(onClick = {
            val speeds = listOf(.5f, .75f, 1f, 1.25f, 1.5f); speed = speeds[(speeds.indexOf(speed)+1)%speeds.size]
            if (playing) { player.playbackParams = player.playbackParams.setSpeed(speed); clock.reset(player.currentPosition, speed = speed) }
        }) { Text("${speed}×") }
    }
    var panel by remember { mutableStateOf<String?>(null) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (label in listOf("Simai 原文", "预览设置")) {
            FilterChip(selected = panel == label, onClick = { panel = if (panel == label) null else label }, label = { Text(label) })
        }
    }
    when (panel) {
        "Simai 原文" -> SimaiLines(assets.lines, drag ?: seeking ?: position, playing && drag == null && seeking == null, ::playbackMs, ::seek)
        "预览设置" -> options.Controls()
    }
}

private fun clockText(ms: Int) = "${ms/60000}:${(ms/1000%60).toString().padStart(2, '0')}"
