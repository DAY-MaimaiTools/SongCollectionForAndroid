package com.day.songcollection.preview

import android.content.res.Resources
import android.graphics.*
import com.day.songcollection.R
import kotlin.math.*

/** Coordinates are in judgment-ring radii. Tile layout: tools/note-atlas/bake.js. */
internal class NoteMaterials(resources: Resources) {
    private val atlas = BitmapFactory.decodeResource(resources, R.drawable.preview_note_atlas)
    private val tiles = Array(40) { i ->
        val w = atlas.width / 8; val x = i % 8 * w; val y = i / 8 * w
        Rect(x, y, x+w, y+w)
    }
    private val bitmapInk = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val dst = RectF()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val edge = 2f / 300
    private val starts = intArrayOf(0xfffd197d.toInt(),0xfffcb600.toInt(),0xffffb347.toInt())
    private val ends = intArrayOf(0xffff7dd5.toInt(),0xfffffe00.toInt(),0xffff6600.toInt())
    private val overlays = intArrayOf(0xccffb4d2.toInt(),0xccfff596.toInt(),0xccffc878.toInt())
    private fun tile(c: Canvas, id: Int, x: Float, y: Float, scale: Float = 1f, deg: Float = 0f, alpha: Int = 255) {
        if (scale <= 0 || alpha <= 0) return
        val half = .25f * scale
        dst.set(x-half,y-half,x+half,y+half); bitmapInk.alpha = alpha
        c.save(); c.rotate(deg,x,y); c.drawBitmap(atlas,tiles[id],dst,bitmapInk); c.restore()
    }
    fun tap(c: Canvas,x: Float,y: Float,scale: Float,key: Int,variant: Int,ex: Int) =
        tile(c,variant*3+ex,x,y,scale,(key-1)*45f)
    fun star(c: Canvas,x: Float,y: Float,scale: Float,deg: Float,variant: Int,ex: Int) =
        tile(c,9+variant*3+ex,x,y,scale,deg)
    fun arrow(c: Canvas,x: Float,y: Float,deg: Float,variant: Int,alpha: Int) =
        tile(c,34+variant,x,y,1f,deg,alpha)

    private fun ink(color: Int, width: Float = 0f) {
        paint.shader = null; paint.color = color; paint.strokeWidth = width
        paint.style = if (width > 0) Paint.Style.STROKE else Paint.Style.FILL
    }
    fun touch(c: Canvas,x: Float,y: Float,p: Float,multi: Boolean,hold: Boolean,elapsed: Double, duration: Double, approach: Double) {
        if (hold && elapsed > 0) {
            path.rewind(); path.moveTo(x,y); path.arcTo(x-.25f,y-.25f,x+.25f,y+.25f,-90f,(360*elapsed/duration).toFloat(),false); path.close()
            c.save(); c.clipPath(path); tile(c,33,x,y); c.restore()
        }
        val dist = .176f - .072f*p*p*p*p
        val alpha = (255 * min(1f,p/.05f)).toInt()
        val petalAlpha = (alpha * (p*approach/150).coerceIn(0.0,1.0)).toInt()
        val kind = if (hold) 2 else if (multi) 1 else 0
        for (i in 0..3) {
            val a = (i*90 - if (hold) 45 else 90)*PI/180
            tile(c,21+kind*4+i,x+dist*cos(a).toFloat(),y+dist*sin(a).toFloat(),alpha=petalAlpha)
        }
        if (!hold) {
            val r = .8f/37.5f
            ink(Color.BLACK,edge*3); paint.alpha = alpha; c.drawCircle(x,y,r,paint)
            ink(if (multi) Color.YELLOW else 0xff00bfff.toInt()); paint.alpha = alpha; c.drawCircle(x,y,r,paint)
            ink(Color.WHITE,edge); paint.alpha = alpha; c.drawCircle(x,y,r,paint)
        }
    }

    // Six gradient faces between concentric hexagons; only the tail origin travels.
    private val ux = floatArrayOf(1f,.5f,-.5f,-1f,-.5f,.5f)
    private val uy = floatArrayOf(0f,.8660254f,.8660254f,0f,-.8660254f,-.8660254f)
    private val breath = floatArrayOf(.714f,.51f,.286f,.095f,0f,.01f,.095f,.293f,.552f,.762f,.917f,.976f,1f,.995f,.969f,.917f)
    private fun tint(color: Int, brightness: Float, lighten: Float = 0f): Int {
        fun channel(v: Int) = ((v+(255-v)*lighten)*brightness).roundToInt()
        return Color.rgb(channel(Color.red(color)),channel(Color.green(color)),channel(Color.blue(color)))
    }
    fun hold(c: Canvas,x: Float,y: Float,angle: Float,tail: Float,scale: Float,variant: Int,ex: Int,elapsed: Double,showTail: Boolean) {
        if (scale <= 0) return
        c.save(); c.translate(x,y); c.rotate(angle)
        val w = .12f * scale
        fun vx(i: Int,r: Float) = ux[i]*r + if (i in 2..4) tail else 0f
        fun contour(r: Float) {
            path.moveTo(vx(0,r),0f)
            for (i in 1..5) path.lineTo(vx(i,r),uy[i]*r)
            path.close()
        }
        val inner = w*.62f
        path.rewind(); contour(w)
        if (ex == 0) { ink(Color.BLACK,3*edge); c.drawPath(path,paint) }
        else {
            contour(w*1.19f*(if (ex==2) 1.2f else 1f)); path.fillType = Path.FillType.EVEN_ODD
            ink(overlays[variant]); c.drawPath(path,paint); path.fillType = Path.FillType.WINDING
        }
        path.rewind(); contour(inner); ink(Color.BLACK,3*edge); c.drawPath(path,paint)
        val frame = (max(0.0,elapsed)*.06%16).toFloat().coerceAtMost(15.999f)
        val k = frame.toInt(); val bright = if (elapsed < 0) 1f else .82f+.18f*(breath[k]+(breath[(k+1)%16]-breath[k])*(frame-k))
        val light = tint(starts[variant],bright,.18f); val dark = tint(ends[variant],bright)
        ink(Color.WHITE)
        for (i in 0..5) {
            val j = (i+1)%6; val ax = vx(i,w); val ay = uy[i]*w; val bx = vx(j,w); val by = uy[j]*w
            if (ax == bx && ay == by) continue
            path.rewind(); path.moveTo(ax,ay); path.lineTo(bx,by); path.lineTo(vx(j,inner),uy[j]*inner); path.lineTo(vx(i,inner),uy[i]*inner); path.close()
            paint.shader = LinearGradient(ax,ay,bx,by,light,dark,Shader.TileMode.CLAMP); c.drawPath(path,paint)
        }
        path.rewind(); contour(w); contour(inner); ink(tint(Color.WHITE,bright),edge); c.drawPath(path,paint)
        ink(starts[variant]); if (elapsed < 0) c.drawCircle(0f,0f,w*.15f,paint) else tile(c,37+variant,0f,0f)
        if (showTail) { ink(tint(starts[variant],bright)); c.drawCircle(tail,0f,w*.15f,paint) }
        c.restore()
    }
}
