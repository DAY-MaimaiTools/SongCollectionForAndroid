package com.day.songcollection.ui.screens

import android.media.AudioTrack
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import com.day.songcollection.ui.dialogs.PreviewOptions
import com.day.songcollection.ui.dialogs.SimaiLines
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Playback(assets: PreviewAssets, onError: (String) -> Unit) {
    val owner = LocalLifecycleOwner.current
    var track by remember { mutableStateOf<AudioTrack?>(null) }
    val context = LocalContext.current.applicationContext
    val options = remember { PreviewOptions(context.getSharedPreferences("chart_preview", 0)) }
    var source by remember { mutableStateOf<PreviewAudio?>(null) }
    var duration by remember { mutableIntStateOf(0) }; var position by remember { mutableIntStateOf(0) }
    var playing by remember { mutableStateOf(false) }; var drag by remember { mutableStateOf<Int?>(null) }
    var startMs by remember { mutableIntStateOf(0) }; var speed by remember { mutableFloatStateOf(1f) }
    val clock = remember { PreviewClock() }
    fun playbackMs(frame: Long) = clock.at(frame).toInt().coerceIn(0, duration)
    LaunchedEffect(assets) {
        try {
            PreviewAudio.useAudio(context, assets.music, assets.events) { audio ->
                audio.music = options.music; audio.answer = options.answer; audio.hit = options.hit
                audio.musicOffset = options.musicOffset; audio.soundOffset = options.soundOffset
                source = audio; duration = audio.durationMs()
                audio.decoded.await()
                if (duration > 0) duration = audio.durationMs()
                awaitCancellation()
            }
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { onError("无法准备预览音频：${e.localizedMessage}") }
    }
    fun pause() {
        track?.let { it.pause(); position = playbackMs(System.nanoTime()) }
        playing = false; clock.reset(position)
    }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE && playing) pause()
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
                position = position.coerceAtMost(duration)
                if (!playing) clock.reset(position)
            }
        }
    }
    var seekVersion by remember { mutableIntStateOf(0) }
    LaunchedEffect(playing, seekVersion) {
        val audio = source ?: return@LaunchedEffect
        if (!playing) return@LaunchedEffect
        val base = startMs
        try {
            val output = audio.openTrack()
            try {
                track = output
                output.playbackParams = output.playbackParams.setSpeed(speed)
                output.play()
                audio.stream(output, base)
                if (playing && track === output) {
                    playing = false; position = duration; clock.reset(position)
                }
            } finally {
                if (track === output) track = null
                output.pause(); output.flush(); output.release()
            }
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { onError("无法播放预览音频：${e.localizedMessage}") }
    }
    LaunchedEffect(track, playing, seekVersion) {
        val output = track ?: return@LaunchedEffect
        val audio = source ?: return@LaunchedEffect
        val base = startMs
        var nextCheck = 0L
        var head = base
        while (playing && output === track) {
            val now = System.nanoTime()
            if (now >= nextCheck) {
                val ms = (base + audio.elapsedMs(output)).coerceIn(0, duration)
                clock.sync(ms, now, speed)
                nextCheck = now + if (ms > head) 200_000_000L else 16_000_000L
                head = ms
            }
            position = playbackMs(now)
            delay(if (head == base) 16L else 50L)
        }
    }
    fun seek(target: Int) {
        val ms = target.coerceIn(0, duration)
        track?.pause(); track = null
        clock.reset(ms); startMs = ms; position = ms; seekVersion++
    }
    AndroidView(factory = { ChartStage(it, assets) }, modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp).aspectRatio(1f).clipToBounds(), update = { stage ->
        stage.scrollSpeed = options.scroll; stage.settings = options.display
        stage.slideDelayStep = options.slideDelayStep
        val preview = drag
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
    Slider(value = (drag ?: position).toFloat().coerceIn(0f,duration.toFloat()), valueRange = 0f..duration.toFloat(),
        onValueChange = { drag = it.toInt() }, onValueChangeFinished = {
            drag?.let(::seek); drag = null
        })
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = {
            if (playing) pause() else { seek(if (position >= duration) 0 else position); playing = true }
        }) { Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, if (playing) "暂停" else "播放") }
        Text("${clockText(drag ?: position)} / ${clockText(duration)}", modifier = Modifier.weight(1f))
        PlaybackSpeedMenu(speed) { selectedSpeed ->
            if (playing) track?.let {
                it.playbackParams = it.playbackParams.setSpeed(selectedSpeed)
                clock.changeSpeed(System.nanoTime(), selectedSpeed)
            }
            speed = selectedSpeed
        }
    }
    var panel by remember { mutableStateOf<String?>(null) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (label in listOf("Simai 原文", "游戏设置", "显示设置", "音频设置")) {
            FilterChip(selected = panel == label, onClick = { panel = if (panel == label) null else label }, label = { Text(label) })
        }
    }
    when (panel) {
        "Simai 原文" -> SimaiLines(assets.lines, drag ?: position, playing && drag == null, ::playbackMs, ::seek)
        "游戏设置" -> options.GameControls()
        "显示设置" -> options.DisplayControls()
        "音频设置" -> options.AudioControls()
    }
}

private val playbackSpeeds = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f)

@Composable
private fun PlaybackSpeedMenu(speed: Float, onSpeedChange: (Float) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { expanded = true }, modifier = Modifier.widthIn(min = 112.dp)) {
            Text("倍速 ${playbackSpeedText(speed)}")
            Icon(Icons.Default.ArrowDropDown, contentDescription = null, modifier = Modifier.size(18.dp))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            playbackSpeeds.forEach { option ->
                val isSelected = option == speed
                val label = if (option == 1f) "1×（正常）" else playbackSpeedText(option)
                DropdownMenuItem(
                    text = { Text(label) },
                    onClick = {
                        expanded = false
                        if (!isSelected) onSpeedChange(option)
                    },
                    modifier = Modifier.semantics { selected = isSelected },
                    trailingIcon = {
                        if (isSelected) Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        else Spacer(Modifier.size(24.dp))
                    }
                )
            }
        }
    }
}

private fun playbackSpeedText(speed: Float) = "${speed.toString().removeSuffix(".0")}×"

private fun clockText(ms: Int) = "${ms/60000}:${(ms/1000%60).toString().padStart(2, '0')}"
