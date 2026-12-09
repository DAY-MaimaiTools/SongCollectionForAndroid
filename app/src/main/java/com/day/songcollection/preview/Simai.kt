package com.day.songcollection.preview

internal data class Leg(val shape: String, val from: Int, val to: Int, val via: Int?)
internal data class Track(val legs: List<Leg>, val start: Double, val end: Double, val isBreak: Boolean, val launches: Boolean, val arrives: Boolean)
internal data class PreviewNote(
    val time: Double, val end: Double, val key: Int, val region: Char?, val flags: String,
    val simultaneous: Boolean, val tracks: List<Track>, val speed: Double,
    val simultaneousSlide: Boolean = false,
)

internal object Simai {
    private val section = Regex("(?ims)^&inote_(\\d+)=(.*?)(?=^&|\\z)")
    private val controls = Regex("\\(([\\d.]+)\\)|\\{([\\d.]+)\\}|<HS\\*([-+.\\d]+)>", RegexOption.IGNORE_CASE)
    private val segment = Regex("(pp|qq|[-<>^vpqszVw])([1-8])([1-8])?([bx]*)(?:\\[([^]]+)])?([bx]*)")
    private val button = Regex("([A-E]?)([1-8]?)([bhxf?!@$]*)(?:\\[([^]]+)])?([bx]*)")

    data class Chunk(val time: Double, val text: String)
    data class Line(val time: Double, val chunks: List<Chunk>, val marker: String? = null, val comment: String? = null)
    private val markerPattern = Regex("\\(([\\d.]+)\\)(?:\\{([\\d.]+)\\})?|\\{([\\d.]+)\\}")
    data class Chart(val notes: List<PreviewNote>, val lines: List<Line>)

    fun parse(text: String, difficulty: Int?) = parseChart(text, difficulty).notes

    fun parseChart(text: String, difficulty: Int?): Chart {
        val clean = text.removePrefix("\uFEFF").replace("\r", "")
        fun meta(key: String) = Regex("(?im)^&$key=([^\\n]+)").find(clean)?.groupValues?.get(1)?.trim()?.toDoubleOrNull()
        val sections = section.findAll(clean).associate { it.groupValues[1].toInt() to it.groupValues[2] }
        val body = when {
            sections.isEmpty() -> clean.lineSequence().filterNot { it.startsWith('&') }.joinToString("\n")
            difficulty == null -> sections.getValue(sections.keys.max())
            else -> sections[difficulty] ?: error("文件中没有所选难度的谱面")
        }
        var time = (meta("first") ?: 0.0) * 1000
        var bpm = meta("bpm") ?: Double.NaN
        var divisor = 4.0
        var speed = 1.0
        val notes = mutableListOf<PreviewNote>()
        val times = mutableListOf<Double>()
        for (raw in body.lineSequence().map { it.substringBefore("||") }.joinToString("").filterNot(Char::isWhitespace).split(',')) {
            times.add(time)
            val cell = controls.replace(raw) { m ->
                m.groups[1]?.let { bpm = it.value.toDouble() }; m.groups[2]?.let { divisor = it.value.toDouble() }
                m.groups[3]?.let { speed = it.value.toDouble() }; ""
            }
            if (cell == "E") break
            require(bpm > 0 && divisor > 0) { "谱面缺少有效的 BPM 或分频" }
            val beat = 60000 / bpm
            val tokens = cell.replace("`", "/`").split('/').filter(String::isNotEmpty).flatMap { group ->
                val token = group.removePrefix("`"); val at = time + if (group.startsWith('`')) 1 else 0
                if (token.all { it in '1'..'8' }) token.map { it.toString() to at } else listOf(token to at)
            }
            val cellStart = notes.size
            for ((token, at) in tokens) {
                val pathAt = segment.find(token)?.range?.first ?: token.length
                val head = button.matchEntire(token.take(pathAt)) ?: error("无法解析音符：$token")
                val region = head.groups[1]?.value?.firstOrNull()
                val key = head.groupValues[2].toIntOrNull() ?: if (region == 'C') 1 else error("无效键位：$token")
                val flags = head.groupValues[3] + head.groupValues[5]
                val hold = head.groups[4]?.let { timing(it.value, beat).second } ?: 0.0
                val tracks = mutableListOf<Track>()
                val branches = token.drop(pathAt).split('*').filter(String::isNotEmpty)
                for (branch in branches) {
                    var from = key
                    var cursor = at
                    var pending = mutableListOf<Leg>()
                    val matches = segment.findAll(branch).toList()
                    require(matches.joinToString("") { it.value } == branch) { "无法解析轨迹：$branch" }
                    for ((i, m) in matches.withIndex()) {
                        val shape = m.groupValues[1]; val first = m.groupValues[2].toInt()
                        val dest = m.groups[3]?.value?.toInt() ?: first
                        pending.add(Leg(shape, from, dest, if (shape == "V") first else null)); from = dest
                        if (m.groups[5] != null || i == matches.lastIndex) {
                            val (delay, length) = timing(m.groups[5]?.value.orEmpty(), beat)
                            val launches = cursor == at
                            if (launches) cursor += delay
                            tracks += Track(pending, cursor, cursor + length, 'b' in branch, launches, i == matches.lastIndex)
                            cursor += length; pending = mutableListOf()
                        }
                    }
                }
                notes += PreviewNote(at, maxOf(at + hold, tracks.maxOfOrNull { it.end } ?: at), key, region, flags,
                    tokens.size > 1, tracks, speed, simultaneousSlide = branches.size > 1)
            }
            val cellSlides = (cellStart until notes.size).filter { notes[it].time == time && notes[it].tracks.isNotEmpty() }
            if (cellSlides.size > 1) {
                for (index in cellSlides) notes[index] = notes[index].copy(simultaneousSlide = true)
            }
            time += beat * 4 / divisor
        }
        require(notes.isNotEmpty()) { "谱面没有音符" }
        return Chart(notes.sortedBy { it.time }, sourceLines(body, times))
    }

    private fun sourceLines(body: String, times: List<Double>): List<Line> = buildList {
        var cell = 0
        fun time() = times[cell.coerceAtMost(times.lastIndex)]
        for (line in body.lineSequence()) {
            val chunks = mutableListOf<Chunk>()
            fun flush(comment: String? = null) {
                if (chunks.isNotEmpty() || comment != null) {
                    add(Line(chunks.firstOrNull()?.time ?: time(), chunks.toList(), comment = comment))
                    chunks.clear()
                }
            }
            val cells = line.substringBefore("||").split(',')
            cells.forEachIndexed { index, raw ->
                var start = 0
                for (marker in markerPattern.findAll(raw)) {
                    val prefix = raw.substring(start, marker.range.first).trim()
                    if (prefix.isNotEmpty()) chunks += Chunk(time(), prefix)
                    flush()
                    val label = listOfNotNull(marker.groups[1]?.let { "BPM ${it.value}" },
                        (marker.groups[2] ?: marker.groups[3])?.let { "1/${it.value}" }).joinToString(" | ")
                    add(Line(time(), emptyList(), marker = label))
                    start = marker.range.last + 1
                }
                val text = raw.substring(start).trim()
                if (index < cells.lastIndex) {
                    chunks += Chunk(time(), "$text,")
                    cell++
                } else if (text.isNotEmpty()) chunks += Chunk(time(), text)
            }
            flush(line.indexOf("||").takeIf { it >= 0 }?.let { line.substring(it) })
        }
    }

    private fun timing(value: String, beat: Double): Pair<Double, Double> {
        if (value.isEmpty()) return beat to beat
        if (value.startsWith('#')) return beat to value.drop(1).toDouble() * 1000
        val main = value.substringBefore("##")
        val seconds = value.substringAfter("##", "").toDoubleOrNull()
        if (':' !in main && seconds != null) return main.toDouble() * 1000 to seconds * 1000
        val ratio = main.substringAfter('#').split(':')
        val delay = if ('#' in main) 60000 / main.substringBefore('#').toDouble() else beat
        val length = seconds?.times(1000) ?: (4 * beat * ratio[1].toDouble() / ratio[0].toDouble())
        require(length.isFinite() && delay.isFinite()) { "无效的音符时长" }; return delay to length
    }
}
