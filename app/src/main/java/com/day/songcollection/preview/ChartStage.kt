package com.day.songcollection.preview

import android.content.Context
import android.graphics.*
import android.view.Choreographer
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import kotlin.math.*

internal data class StageDisplay(val mirror: Int = 0, val judgment: Int = 2, val effects: Boolean = true,
    val rotation: Boolean = true, val pink: Boolean = false, val highlight: Boolean = false,
    val fireworks: Boolean = true, val fps: Int = 0, val quality: Int = 1, val showFps: Boolean = false)

// Web engine: the displayed speed is converted to hiSpeed before dividing the 2250 ms window.
internal fun approachMs(scrollSpeed: Float, localSpeed: Double): Double {
    val multiplier = if (localSpeed == 0.0) 1.0 else abs(localSpeed)
    return 2250.0 / (scrollSpeed * ((2.0 / 3) * .9)) / multiplier
}

private const val FRAME_TOLERANCE_NS = 500_000L
private const val FPS_SAMPLE_NS = 1_000_000_000L

internal fun nextFrameDeadline(frame: Long, due: Long, interval: Long): Long {
    if (interval == 0L) return 0L
    val elapsed = frame + FRAME_TOLERANCE_NS - due
    if (due == 0L || elapsed < 0L) return frame + interval
    return due + (elapsed / interval + 1) * interval
}

internal class ChartStage(
    context: Context,
    private val assets: PreviewAssets,
    private val onRenderedFps: (Int?) -> Unit
) : SurfaceView(context), SurfaceHolder.Callback, Choreographer.FrameCallback {
    private val frames = Choreographer.getInstance()
    private var surface: Surface? = null
    private var posted = false
    private var due = 0L
    private var fpsSampleStart = 0L
    private var renderedFrames = 0
    init { holder.addCallback(this) }
    var settings = StageDisplay()
        set(value) {
            val rateChanged = field.fps != value.fps
            val resize = field.quality != value.quality
            if (resize || rateChanged || field.showFps != value.showFps) resetFpsSample()
            field = value
            if (rateChanged) {
                due = 0L
                updateFrameRate()
            }
            if (resize) resizeBuffer()
        }
    private fun resizeBuffer() {
        if (width <= 0 || height <= 0) return
        val scale = when(settings.quality) { 0 -> .65f; 1 -> .85f; else -> 1f }
        holder.setFixedSize((width*scale).roundToInt().coerceAtLeast(1), (height*scale).roundToInt().coerceAtLeast(1))
    }
    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        resizeBuffer()
    }
    private fun updateFrameRate() {
        val target = surface ?: return
        val screen = display ?: return
        val current = screen.mode
        // Idle refresh can be much lower than the fastest mode at this resolution.
        val peak = screen.supportedModes.filter {
            it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight
        }.maxOfOrNull { it.refreshRate } ?: current.refreshRate
        val rate = when {
            !running -> 0f
            settings.fps > 0 -> minOf(settings.fps.toFloat(), peak)
            else -> peak
        }
        target.setFrameRate(rate, Surface.FRAME_RATE_COMPATIBILITY_DEFAULT)
    }
    fun requestFrame() { if (!posted && surface != null) { posted = true; frames.postFrameCallback(this) } }
    override fun surfaceCreated(holder: SurfaceHolder) {
        surface = holder.surface
        updateFrameRate()
    }
    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) { requestFrame() }
    private fun recordPostedFrame() {
        if (!running || !settings.showFps) return
        val now = System.nanoTime()
        if (fpsSampleStart == 0L) {
            fpsSampleStart = now
            return
        }
        renderedFrames++
        val elapsed = now - fpsSampleStart
        if (elapsed >= FPS_SAMPLE_NS) {
            onRenderedFps((renderedFrames * FPS_SAMPLE_NS.toDouble() / elapsed).roundToInt())
            fpsSampleStart = now
            renderedFrames = 0
        }
    }
    private fun resetFpsSample() {
        fpsSampleStart = 0L
        renderedFrames = 0
        onRenderedFps(null)
    }
    override fun surfaceDestroyed(holder: SurfaceHolder) {
        frames.removeFrameCallback(this)
        posted = false
        surface = null
        due = 0L
        resetFpsSample()
    }
    override fun doFrame(frameTimeNanos: Long) {
        posted = false
        val target = surface ?: return
        // Arm the next vsync before posting this buffer, which can block on RenderThread.
        if (running) requestFrame()
        if (!running || settings.fps == 0 || frameTimeNanos + FRAME_TOLERANCE_NS >= due) {
            val c = target.lockHardwareCanvas()
            try { drawStage(c, clock(frameTimeNanos)) } finally { target.unlockCanvasAndPost(c) }
            recordPostedFrame()
            val interval = if (settings.fps > 0) 1_000_000_000L/settings.fps else 0L
            due = nextFrameDeadline(frameTimeNanos, due, interval)
        }
    }
    var scrollSpeed = 6f
    var slideDelayStep = 0
    var clock: (Long) -> Double = { 0.0 }
    var running = false
        set(value) {
            if (field == value) return
            field = value
            due = 0L
            resetFpsSample()
            updateFrameRate()
        }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val path = Path()
    private val materials = NoteMaterials(resources)
    private val keysX = FloatArray(9, ::x); private val keysY = FloatArray(9, ::y)
    private val notes = assets.notes
    private val fireworks = TouchFirework(notes)
    private val slideSpin = DoubleArray(notes.size) { i ->
        var length = 0.0
        var duration = 0.0
        // Web uses the entire first branch, excluding the delay before it moves.
        for (track in notes[i].tracks) {
            duration += track.end - track.start
            for (leg in track.legs) {
                val xy = assets.geometry.points(leg)
                for (j in 2 until xy.size step 2) length += hypot(xy[j]-xy[j-2], xy[j+1]-xy[j-1])
            }
            if (track.arrives) break
        }
        if (duration > 0) -(length * 480 / PI / duration * .9).coerceAtMost(1.08) else 0.0
    }
    private val latest = DoubleArray(notes.size).apply {
        for (i in indices) this[i] = maxOf(notes[i].end, if (i > 0) this[i-1] else Double.NEGATIVE_INFINITY)
    }
    private val longestApproach = notes.maxOf { approachMs(1f, it.speed) }
    private fun approach(n: PreviewNote) = approachMs(scrollSpeed, n.speed)
    private fun ink(color: Int, width: Float = 0f) {
        paint.color = color; paint.style = if (width > 0) Paint.Style.STROKE else Paint.Style.FILL; paint.strokeWidth = width
    }
    private val sensorRect = RectF(-1.13f,-1.11f,1.13f,1.15f)
    private fun drawStage(c: Canvas, t: Double) {
        c.drawColor(Color.BLACK)
        val radius = min(c.width, c.height) * .437f
        c.save(); c.translate(c.width / 2f, c.height / 2f)
        c.scale(if (settings.mirror and 1 != 0) -radius else radius, if (settings.mirror and 2 != 0) -radius else radius)
        if (settings.judgment == 3) { ink(Color.WHITE); paint.isFilterBitmap = true; c.drawBitmap(assets.sensor, null, sensorRect, paint) }
        if (settings.judgment >= 2) { ink(Color.WHITE, .012f); c.drawCircle(0f, 0f, 1f, paint) }
        ink(Color.WHITE)
        if (settings.judgment != 0) for (k in 1..8) { c.drawCircle(keysX[k], keysY[k], .024f, paint) }
        if (settings.fireworks) fireworks.draw(c,t)
        var lo = 0; var hi = notes.size
        while (lo < hi) { val mid = (lo + hi) ushr 1; if (latest[mid] + 160 < t) lo = mid + 1 else hi = mid }
        var last = lo
        while (last < notes.size && notes[last].time <= t + longestApproach / scrollSpeed) last++
        drawTracks(c,lo,last,t,guides=false)
        for (layer in HeadLayer.entries) {
            if (layer == HeadLayer.STAR) drawTracks(c,lo,last,t,guides=true)
            for (i in last - 1 downTo lo) if (headLayers[i] == layer) drawNote(c, i, t)
        }
        c.restore()
    }
    private enum class HeadLayer { NORMAL, STAR, TOUCH }
    private val headLayers = Array(notes.size) { i ->
        val n = notes[i]
        when {
            n.region != null -> HeadLayer.TOUCH
            (n.tracks.isNotEmpty() && '@' !in n.flags) || '$' in n.flags -> HeadLayer.STAR
            else -> HeadLayer.NORMAL
        }
    }
    private fun drawTracks(c: Canvas, lo: Int, last: Int, t: Double, guides: Boolean) {
        for (i in lo until last) {
            val n = notes[i]
            if (n.tracks.isEmpty()) continue
            val window = approach(n)
            if (n.time - t > window) continue
            val appearAt = n.time - window + window * (slideDelayStep + 10) / 21
            for (track in n.tracks) if (t <= track.end && (!guides || t >= track.start)) drawTrack(c, track, t, n, appearAt, guides)
        }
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
    private fun drawTrack(c: Canvas, track: Track, t: Double, note: PreviewNote, appearAt: Double, guides: Boolean) {
        val progress = ((t - track.start) / (track.end - track.start).coerceAtLeast(1.0)).coerceIn(0.0, 1.0)
        val total = track.legs.sumOf { assets.geometry.points(it).size / 2 - 1 }
        var cursor = progress * total
        val color = if (track.isBreak) ORANGE else if (note.simultaneous) GOLD else BLUE
        for (leg in track.legs) {
            val xy = assets.geometry.points(leg); val count = xy.size / 2 - 1
            if (cursor < count || cursor == count.toDouble() && leg === track.legs.last()) {
                val at = cursor.coerceAtLeast(0.0)
                val wifi = leg.shape == "w"
                val variant = if (color == ORANGE) 2 else if (color == GOLD) 1 else 0
                if (guides) {
                    val step = at.toInt().coerceAtMost(count-1); val f = (at - step).toFloat()
                    val px = xy[2*step] + (xy[2*step+2] - xy[2*step])*f
                    val py = xy[2*step+1] + (xy[2*step+3] - xy[2*step+1])*f
                    val starColor = if (settings.pink && color == BLUE) 3 else variant
                    if (wifi) for (delta in -1..1) {
                        val to = (leg.to+delta+7)%8+1; val p = (at/count).toFloat()
                        val dx = keysX[to]-keysX[leg.from]; val dy = keysY[to]-keysY[leg.from]
                        materials.star(c, keysX[leg.from]+dx*p, keysY[leg.from]+dy*p, GUIDE_SCALE, heading(dx,dy),starColor,0)
                    } else materials.star(c,px,py,GUIDE_SCALE,heading(xy[2*step+2]-xy[2*step],xy[2*step+3]-xy[2*step+1]),starColor,0)
                    return // Only the active leg has a guide; later legs still have track arrows.
                }
                val alpha = trackAlpha(note.time, t, appearAt, wifi)
                if (alpha > 0 && wifi) drawWifi(c,leg,(at/count).toFloat(),color,alpha)
                else if (alpha > 0) for (j in count-1 downTo at.toInt()+1) {
                    val k = 2*j
                    val deg = atan2(xy[k+3]-xy[k-1],xy[k+2]-xy[k-2])*180f/PI.toFloat()
                    materials.arrow(c,xy[k],xy[k+1],deg,variant,alpha)
                }
            }
            cursor -= count
        }
    }
    private fun drawNote(c: Canvas, index: Int, t: Double) {
        val n = notes[index]
        val headEnd = if (n.tracks.isEmpty()) n.end else n.time
        if (t > headEnd + 160 || n.time - t > approach(n) || '?' in n.flags || '!' in n.flags) return
        val p = (1 - (n.time-t)/approach(n)).coerceIn(0.0,1.0).toFloat()
        val scale = (p * 2).coerceAtMost(1f)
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
            return
        }
        val variant = if ('b' in n.flags) 2 else if (n.simultaneous) 1 else 0
        val ex = if ('x' !in n.flags) 0 else if (settings.highlight) 2 else 1
        if (region != null) {
            val window = approach(n)*.9
            val progress = (1-(n.time-t)/window).coerceIn(0.0,1.0).toFloat()
            materials.touch(c,px,py,progress,n.simultaneous,n.end>n.time,t-n.time,n.end-n.time,window)
        } else if ((n.tracks.isNotEmpty() && '@' !in n.flags) || '$' in n.flags) {
            val rotation = when {
                !settings.rotation -> 0.0
                n.tracks.isNotEmpty() -> slideSpin[index] * (t - n.time + approach(n))
                n.flags.count { it == '$' } >= 2 -> -t * .36
                else -> 0.0
            }
            materials.star(c,px,py,scale,rotation.toFloat(),
                if (variant == 0 && settings.pink) 3 else variant,ex)
        } else if (n.end > n.time && n.tracks.isEmpty()) {
            materials.hold(c,px,py,(key-2.5f)*45f,distance(n.end)-d,scale,variant,ex,t-n.time,n.end-t<=approach(n)/2)
        } else materials.tap(c,px,py,scale,key,variant,ex)
    }
    private fun heading(dx: Float, dy: Float) = if (settings.rotation) atan2(dy,dx)*180f/PI.toFloat()+90f else 0f
    private fun drawWifi(c: Canvas, leg: Leg, progress: Float, color: Int, alpha: Int) {
        val bars = assets.geometry.bars(leg)
        val dx = keysX[leg.to]-keysX[leg.from]; val dy = keysY[leg.to]-keysY[leg.from]
        val len = hypot(dx,dy); if (len == 0f) return
        val u = dx/len; val v = dy/len
        path.rewind()
        for (i in (bars.size/8-1) downTo (progress*11).toInt()) {
            val k = i*8; val ax = bars[k]; val ay = bars[k+1]; val bx = bars[k+2]; val by = bars[k+3]
            val cx = bars[k+6]; val cy = bars[k+7]
            val arm = hypot(ax-bx,ay-by); val d = arm/.384295f // cos(67.4 degrees)
            if (d <= 0f) continue
            val s = (1f-.064f*(.7f+.03f*i)/(.92321f*d)).coerceAtLeast(0f)
            val ox = bx-u*d; val oy = by-v*d
            path.moveTo(ax,ay); path.lineTo(bx,by); path.lineTo(cx,cy)
            path.lineTo(ox+(cx-ox)*s,oy+(cy-oy)*s); path.lineTo(ox+(bx-ox)*s,oy+(by-oy)*s)
            path.lineTo(ox+(ax-ox)*s,oy+(ay-oy)*s); path.close()
        }
        c.save(); c.translate(-u/60,-v/60); ink(Color.BLACK); paint.alpha = (alpha*.4f).toInt(); c.drawPath(path,paint); c.restore()
        ink(color); paint.alpha = alpha; c.drawPath(path,paint)
    }
    private val GUIDE_SCALE = 1.6f/10.42f/.115f
    private val ORANGE = 0xffff8c00.toInt()
    private val GOLD = 0xffffed24.toInt()
    private val PINK = 0xffff69b4.toInt()
    private val BLUE = 0xff01fbfd.toInt()
}
