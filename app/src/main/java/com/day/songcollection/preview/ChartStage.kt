package com.day.songcollection.preview

import android.content.Context
import android.graphics.*
import android.view.Choreographer
import android.view.Surface
import android.view.TextureView
import kotlin.math.*

internal data class StageDisplay(val mirror: Int = 0, val judgment: Int = 2, val effects: Boolean = true,
    val rotation: Boolean = true, val pink: Boolean = false, val highlight: Boolean = false,
    val normalBreak: Boolean = false, val fireworks: Boolean = true, val fps: Int = 0, val quality: Int = 1)

internal class ChartStage(context: Context, private val assets: PreviewAssets) : TextureView(context), TextureView.SurfaceTextureListener, Choreographer.FrameCallback {
    private val frames = Choreographer.getInstance()
    private var surface: Surface? = null
    private var posted = false
    private var due = 0L
    init { surfaceTextureListener = this }
    var settings = StageDisplay()
        set(value) { val resize = field.quality != value.quality; field = value; if (resize) resizeBuffer() }
    private fun resizeBuffer() {
        val scale = when(settings.quality) { 0 -> .65f; 1 -> .85f; else -> 1f }
        surfaceTexture?.setDefaultBufferSize((width*scale).roundToInt().coerceAtLeast(1), (height*scale).roundToInt().coerceAtLeast(1))
    }
    fun requestFrame() { if (!posted && surface != null) { posted = true; frames.postFrameCallback(this) } }
    override fun onSurfaceTextureAvailable(texture: SurfaceTexture, w: Int, h: Int) { resizeBuffer(); surface = Surface(texture); requestFrame() }
    override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, w: Int, h: Int) { resizeBuffer(); requestFrame() }
    override fun onSurfaceTextureUpdated(texture: SurfaceTexture) = Unit
    override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean {
        frames.removeFrameCallback(this); posted = false; surface?.release(); surface = null; return true
    }
    override fun doFrame(frameTimeNanos: Long) {
        posted = false
        val target = surface ?: return
        if (!running || settings.fps == 0 || frameTimeNanos + 500_000 >= due) {
            val c = target.lockHardwareCanvas()
            try { drawStage(c) } finally { target.unlockCanvasAndPost(c) }
            val interval = if (settings.fps > 0) 1_000_000_000L/settings.fps else 0L
            due = if (due in (frameTimeNanos-interval)..(frameTimeNanos+500_000)) due+interval else frameTimeNanos+interval
        }
        if (running) requestFrame()
    }
    var scrollSpeed = 6f
    var slideDelayStep = 0
    var clock: () -> Int = { 0 }
    var running = false
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val path = Path()
    private val keysX = FloatArray(9, ::x); private val keysY = FloatArray(9, ::y)
    private val notes = assets.notes
    private val latest = DoubleArray(notes.size).apply {
        for (i in indices) this[i] = maxOf(notes[i].end, if (i > 0) this[i-1] else Double.NEGATIVE_INFINITY)
    }
    private val longestApproach = notes.maxOf { 5400.0 / abs(it.speed).coerceIn(.15, 8.0) }
    private fun approach(n: PreviewNote) = 5400.0 / (scrollSpeed * abs(n.speed).coerceIn(.15, 8.0))
    private fun ink(color: Int, width: Float = 0f) {
        paint.color = color; paint.style = if (width > 0) Paint.Style.STROKE else Paint.Style.FILL; paint.strokeWidth = width
    }
    private val sensorRect = RectF(-1.13f,-1.11f,1.13f,1.15f)
    private fun drawStage(c: Canvas) {
        c.drawColor(Color.BLACK)
        val t = clock().toDouble(); val radius = min(c.width, c.height) * .437f
        c.save(); c.translate(c.width / 2f, c.height / 2f)
        c.scale(if (settings.mirror and 1 != 0) -radius else radius, if (settings.mirror and 2 != 0) -radius else radius)
        if (settings.judgment == 3) { ink(Color.WHITE); paint.isFilterBitmap = true; c.drawBitmap(assets.sensor, null, sensorRect, paint) }
        if (settings.judgment >= 2) { ink(Color.WHITE, .012f); c.drawCircle(0f, 0f, 1f, paint) }
        ink(Color.WHITE)
        if (settings.judgment != 0) for (k in 1..8) { c.drawCircle(keysX[k], keysY[k], .024f, paint) }
        var lo = 0; var hi = notes.size
        while (lo < hi) { val mid = (lo + hi) ushr 1; if (latest[mid] + 160 < t) lo = mid + 1 else hi = mid }
        var last = lo
        while (last < notes.size && notes[last].time <= t + longestApproach / scrollSpeed) last++
        for (i in lo until last) {
            val n = notes[i]
            if (n.tracks.isEmpty()) continue
            val window = approach(n)
            if (n.time - t > window) continue
            val appearAt = n.time - window + window * (slideDelayStep + 10) / 21
            for (track in n.tracks) if (t <= track.end) drawTrack(c, track, t, n, appearAt)
        }
        for (i in last - 1 downTo lo) drawNote(c, notes[i], t)
        c.restore()
    }
    private fun trackAlpha(time: Double, now: Double, appearAt: Double, wifi: Boolean): Int {
        val elapsed = now - appearAt
        if (wifi && elapsed <= 0) return 0
        if (now + 50 >= time) return if (wifi) 120 else 255
        if (elapsed <= 0) return 0
        if (wifi && elapsed > 200) return if (time - now + 200 <= now) 128 else 120
        val fade = if (wifi || time - appearAt >= 200) elapsed / 200 else 1 - (time - now) / elapsed
        return (127.5 * fade.coerceIn(0.0, 1.0)).roundToInt()
    }
    private fun drawTrack(c: Canvas, track: Track, t: Double, note: PreviewNote, appearAt: Double) {
        val progress = ((t - track.start) / (track.end - track.start).coerceAtLeast(1.0)).coerceIn(0.0, 1.0)
        val total = track.legs.sumOf { assets.geometry.points(it).size / 2 - 1 }
        var cursor = progress * total
        val color = if (track.isBreak && !settings.normalBreak) ORANGE else if (note.simultaneous) GOLD else BLUE
        for (leg in track.legs) {
            val xy = assets.geometry.points(leg); val count = xy.size / 2 - 1
            if (cursor < count || cursor == count.toDouble() && leg === track.legs.last()) {
                val at = cursor.coerceAtLeast(0.0); val step = at.toInt().coerceAtMost(count-1); val f = (at - step).toFloat()
                val px = xy[2*step] + (xy[2*step+2] - xy[2*step])*f
                val py = xy[2*step+1] + (xy[2*step+3] - xy[2*step+1])*f
                val wifi = leg.shape == "w"
                ink(color, if (wifi) .058f else .019f)
                paint.alpha = trackAlpha(note.time, t, appearAt, leg.shape == "w")
                val bars = assets.geometry.bars(leg); val offset = min(at.toInt()*8, bars.size)
                if (paint.alpha > 0 && offset < bars.size) c.drawLines(bars, offset, bars.size-offset, paint)
                if (cursor >= 0 && t >= track.start) {
                    val starColor = if (settings.pink && color == BLUE) PINK else color
                    if (wifi) for (delta in -1..1) {
                        val to = (leg.to+delta+7)%8+1; val p = (at/count).toFloat()
                        val dx = keysX[to]-keysX[leg.from]; val dy = keysY[to]-keysY[leg.from]
                        star(c, keysX[leg.from]+dx*p, keysY[leg.from]+dy*p, .08f, starColor, heading(dx,dy))
                    } else star(c,px,py,.08f,starColor,heading(xy[2*step+2]-xy[2*step],xy[2*step+3]-xy[2*step+1]))
                }
            }
            cursor -= count
        }
    }
    private fun drawNote(c: Canvas, n: PreviewNote, t: Double) {
        val headEnd = if (n.tracks.isEmpty()) n.end else n.time
        if (t > headEnd + 160 || n.time - t > approach(n) || '?' in n.flags || '!' in n.flags) return
        val p = (1 - (n.time-t)/approach(n)).coerceIn(0.0,1.0).toFloat()
        val size = (p * 2).coerceAtMost(1f) * .071f
        fun distance(time: Double): Float {
            val a = (1 - (time-t)/approach(n)).coerceIn(.5,1.0).toFloat()
            return if (n.speed < 0) 1f + (1-a)*1.5f else .25f + (a-.5f)*1.5f
        }
        val region = n.region; val key = n.key
        val d = when(region) { 'A' -> 400f/480; 'B' -> 220f/480; 'C' -> 0f; 'D' -> 410f/480; 'E' -> 310f/480; else -> distance(n.time) }
        val angle = (key-3)*PI/4
        val px = d * (if (region == 'D' || region == 'E') cos(angle).toFloat() else keysX[key]); val py = d * (if (region == 'D' || region == 'E') sin(angle).toFloat() else keysY[key])
        val color = when { 'b' in n.flags -> ORANGE; n.simultaneous -> GOLD; region != null || n.tracks.isNotEmpty() && !settings.pink -> BLUE; else -> PINK }
        if (t > headEnd) {
            val f = ((t-headEnd)/160).toFloat(); ink(color,.021f); paint.alpha = ((1-f)*255).toInt()
            if (settings.effects) c.drawCircle(px,py,.075f+.11f*f,paint)
            if (settings.fireworks && 'f' in n.flags) for (i in 1..8) c.drawLine(px+keysX[i]*.13f,py+keysY[i]*.13f,px+keysX[i]*(.14f+.17f*f),py+keysY[i]*(.14f+.17f*f),paint)
            return
        }
        if (region != null) {
            val gap = .025f + (1-p)*.16f; ink(color,.018f)
            for (i in 0..3) { c.save(); c.rotate(90f*i,px,py); path.rewind(); path.moveTo(px,py-gap); path.lineTo(px-.036f,py-gap-.055f); path.lineTo(px+.036f,py-gap-.055f); path.close(); c.drawPath(path,paint); c.restore() }
            if (n.end > n.time && t >= n.time) c.drawArc(px-.085f,py-.085f,px+.085f,py+.085f,-90f,(360*(t-n.time)/(n.end-n.time)).toFloat(),false,paint)
        } else if ((n.tracks.isNotEmpty() && '@' !in n.flags) || '$' in n.flags) star(c,px,py,size*1.35f,color, if (settings.rotation) ((t-n.time)*.18).toFloat() else 0f)
        else {
            if (n.end > n.time && n.tracks.isEmpty()) {
                ink(color,size*1.8f); c.drawLine(px,py,keysX[key]*distance(n.end),keysY[key]*distance(n.end),paint)
            }
            ink(color,size*.5f); c.drawCircle(px,py,size,paint)
            ink(Color.WHITE,.009f); c.drawCircle(px,py,size,paint)
        }
        if ('x' in n.flags) { ink(Color.WHITE,if (settings.highlight) .032f else .013f); c.drawCircle(px,py,size*1.35f,paint) }
    }
    private fun heading(dx: Float, dy: Float) = if (settings.rotation) atan2(dy,dx)*180f/PI.toFloat()+90f else 0f
    private val starPath = Path().apply {
        for (i in 0..9) { val a = i*PI/5-PI/2; val d = if (i%2==0) 1f else .48f
            val px = cos(a).toFloat()*d; val py = sin(a).toFloat()*d; if (i==0) moveTo(px,py) else lineTo(px,py) }; close()
    }
    private fun star(c: Canvas, x: Float, y: Float, r: Float, color: Int, rotation: Float) {
        if (r <= 0) return
        c.save(); c.translate(x,y); c.rotate(rotation); c.scale(r,r)
        ink(color); c.drawPath(starPath,paint); ink(Color.WHITE,.012f/r); c.drawPath(starPath,paint); c.restore()
    }
    private val ORANGE = 0xffff8836.toInt()
    private val GOLD = 0xffffd43b.toInt()
    private val PINK = 0xffff6caf.toInt()
    private val BLUE = 0xff56d8ff.toInt()
}
