package com.day.songcollection.ui.dialogs

import android.content.SharedPreferences
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.day.songcollection.preview.Simai
import com.day.songcollection.preview.StageDisplay
import com.day.songcollection.theme.SongTheme
import kotlin.math.roundToInt

internal class PreviewOptions(private val prefs: SharedPreferences) {
    var scroll by mutableFloatStateOf(prefs.getFloat("scroll", 6f)); private set
    var slideDelayStep by mutableIntStateOf(prefs.getInt("slideDelayStep", 0).coerceIn(-10, 10)); private set
    var display by mutableStateOf(StageDisplay(
        mirror = prefs.getInt("mirrorMode", if (prefs.getBoolean("mirror",false)) 1 else 0),
        judgment = prefs.getInt("judgment",2), effects = prefs.getBoolean("effects",true),
        rotation = prefs.getBoolean("rotation",true), pink = prefs.getBoolean("pink",false),
        highlight = prefs.getBoolean("highlight",false), fireworks = prefs.getBoolean("fireworks",true),
        fps = prefs.getInt("fps",0), quality = prefs.getInt("quality",1)
    )); private set
    private fun save(value: StageDisplay) {
        display = value
        with(value) { prefs.edit().putInt("mirrorMode",mirror).putInt("judgment",judgment).putBoolean("effects",effects)
            .putBoolean("rotation",rotation).putBoolean("pink",pink).putBoolean("highlight",highlight)
            .putBoolean("fireworks",fireworks).putInt("fps",fps).putInt("quality",quality).apply() }
    }
    var music by mutableFloatStateOf(prefs.getFloat("music", .8f)); private set
    var answer by mutableFloatStateOf(prefs.getFloat("answer", .6f)); private set
    var hit by mutableFloatStateOf(prefs.getFloat("hit", 1f)); private set
    var musicOffset by mutableIntStateOf(prefs.getInt("musicOffset",0).coerceIn(-2000,2000)); private set
    var soundOffset by mutableIntStateOf(prefs.getInt("soundOffset",0).coerceIn(-200,200)); private set

    @Composable
    fun Controls() {
        Text("音符流速 · $scroll")
        Slider(scroll, { scroll = it }, valueRange = 3f..9f, steps = 23,
            onValueChangeFinished = { prefs.edit().putFloat("scroll", scroll).apply() })
        Text("星星延迟 · ${slideDelayStep / 10f}")
        Slider(slideDelayStep / 10f, { slideDelayStep = (it * 10).roundToInt() }, valueRange = -1f..1f, steps = 19,
            onValueChangeFinished = { prefs.edit().putInt("slideDelayStep", slideDelayStep).apply() })
        Text("显示设置")
        Mode("镜像",listOf("无","左右反","上下反","全反"),display.mirror) { save(display.copy(mirror=it)) }
        Mode("判定线",listOf("无","判定点","判定线","判定区"),display.judgment) { save(display.copy(judgment=it)) }
        Toggle("显示判定点打击特效",display.effects) { save(display.copy(effects=it)) }
        Toggle("星星头旋转",display.rotation) { save(display.copy(rotation=it)) }
        Toggle("使用粉色星星头",display.pink) { save(display.copy(pink=it)) }
        Toggle("高亮保护套",display.highlight) { save(display.copy(highlight=it)) }
        Toggle("显示烟花特效",display.fireworks) { save(display.copy(fireworks=it)) }
        val rates = listOf(0,120,60)
        Mode("帧率限制",listOf("不限制","120 FPS","60 FPS"),rates.indexOf(display.fps)) { save(display.copy(fps=rates[it])) }
        Mode("预览画质",listOf("流畅","均衡","高画质"),display.quality) { save(display.copy(quality=it)) }
        Volume("音乐", music, { music = it }) { prefs.edit().putFloat("music", music).apply() }
        Volume("正解音", answer, { answer = it }) { prefs.edit().putFloat("answer", answer).apply() }
        Volume("击打音", hit, { hit = it }) { prefs.edit().putFloat("hit", hit).apply() }
        OffsetControl("音乐偏移",musicOffset,2000,10) { musicOffset = it; prefs.edit().putInt("musicOffset",it).apply() }
        OffsetControl("音效偏移",soundOffset,200,5) { soundOffset = it; prefs.edit().putInt("soundOffset",it).apply() }
    }
}

@Composable
private fun OffsetControl(label: String, value: Int, limit: Int, step: Int, commit: (Int) -> Unit) {
    var draft by remember(value) { mutableIntStateOf(value) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("$label · ${if (draft > 0) "+" else ""}$draft ms",Modifier.weight(1f))
        TextButton(onClick = { draft = 0; commit(0) }, enabled = draft != 0) { Text("归零") }
    }
    Slider(draft.toFloat(), { draft = (it/step).roundToInt()*step }, valueRange = -limit.toFloat()..limit.toFloat(),
        onValueChangeFinished = { commit(draft) })
}

@Composable
private fun Mode(label: String, items: List<String>, selected: Int, choose: (Int) -> Unit) {
    Text(label)
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        items.forEachIndexed { i, text -> SegmentedButton(i == selected, { choose(i) }, SegmentedButtonDefaults.itemShape(i,items.size), icon = {}) { Text(text) } }
    }
}

@Composable
private fun Toggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) { Text(label, Modifier.weight(1f)); Switch(checked, onChange) }
}

@Composable
private fun Volume(label: String, value: Float, onChange: (Float) -> Unit, onFinish: () -> Unit) {
    Text("$label · ${(value * 100).roundToInt()}%")
    Slider(value, onChange, onValueChangeFinished = onFinish)
}

@Composable
internal fun SimaiLines(lines: List<Simai.Line>, position: Int, seek: (Int) -> Unit) {
    val state = rememberLazyListState()
    var low = 0; var high = lines.size
    while (low < high) {
        val mid = (low + high) ushr 1
        if (lines[mid].time <= position) low = mid + 1 else high = mid
    }
    val current = low - 1
    LaunchedEffect(current) {
        if (current >= 0 && state.layoutInfo.visibleItemsInfo.none { it.index == current }) state.scrollToItem(current)
    }
    LazyColumn(Modifier.fillMaxWidth().height(200.dp), state = state) {
        items(lines.size) { i ->
            Text(lines[i].text, Modifier.fillMaxWidth().clickable { seek(lines[i].time.roundToInt()) }.padding(6.dp),
                fontFamily = FontFamily.Monospace, color = if (i == current) SongTheme.colors.primary else SongTheme.colors.textMain)
        }
    }
}
