package com.day.songcollection.preview

import android.graphics.*
import kotlin.math.*

internal class TouchFirework(notes: List<PreviewNote>) {
    private val triggers = notes.filter { it.region != null && 'f' in it.flags }.sortedBy { it.end }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val colors = intArrayOf(0xffb3ba,0xffd0a8,0xfffab8,0xd8f0a8,0xb8e0b0,0xa8e0cc,0xa8c8e8,0xb8b0e8,
        0xd0b0e8,0xf0b0d8,0xffc9a8,0xffefa8,0xc8e8a8,0xa8e0bc,0xa8cce8)
    private val petals = colors.map { RadialGradient(0f,0f,1f,intArrayOf(it or Color.BLACK,it or Color.BLACK,it),
        floatArrayOf(0f,.9f,1f),Shader.TileMode.CLAMP) }
    private val wedge = Path().apply {
        val angle = PI / colors.size * .45
        moveTo(0f,0f); lineTo(cos(angle).toFloat(),-sin(angle).toFloat()); lineTo(cos(angle).toFloat(),sin(angle).toFloat()); close()
    }
    private fun glow(center: Int, edge: Int) = RadialGradient(0f,0f,1f,center,edge,Shader.TileMode.CLAMP)
    private val outer = glow(0xffffebc8.toInt(),0x00ffb464)
    private val inner = glow(0xfffff5dc.toInt(),0x00ffdca0)
    private val add = PorterDuffXfermode(PorterDuff.Mode.ADD)
    private val erase = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)

    fun draw(c: Canvas, time: Double) {
        var lo = 0; var hi = triggers.size
        while (lo < hi) { val mid = (lo+hi) ushr 1; if (triggers[mid].end <= time) lo = mid+1 else hi = mid }
        val n = triggers.getOrNull(lo-1) ?: return
        val age = ((time-n.end)/1000).toFloat()
        if (age <= .1f || age >= 1.1f) return
        val radius = (1f-(1f-((age-.1f)/.4f).coerceAtMost(1f)).pow(3))*5f/4.5f
        val d = when(n.region) { 'A' -> 400f; 'B' -> 220f; 'D' -> 410f; 'E' -> 310f; else -> 0f }/480f
        val angle = (n.key - (if (n.region == 'D' || n.region == 'E') 3.0 else 2.5))*PI/4
        c.save(); c.translate(d*cos(angle).toFloat(),d*sin(angle).toFloat())
        if (age > .6f) c.saveLayer(-1.17f,-1.17f,1.17f,1.17f,null)
        c.save(); c.rotate(age/1.333f*72); c.scale(radius,radius)
        paint.alpha = 150
        for (shader in petals) { paint.shader = shader; c.drawPath(wedge,paint); c.rotate(360f/colors.size) }; c.restore()
        val t = age-.1f
        fun ball(shader: Shader, max: Float, grow: Float, rise: Float, end: Float, alpha: Float) {
            if (t >= end) return
            val decay = (1f-(t-grow)/(end-grow)).coerceAtMost(1f)
            val r = max/4.5f * min(t/grow,decay)
            paint.shader = shader; paint.alpha = (255*alpha*min(t/rise,decay)).roundToInt()
            c.save(); c.scale(r,r); c.drawCircle(0f,0f,1f,paint); c.restore()
        }
        paint.xfermode = add
        ball(outer,1.3f,.06f,.04f,1.233f,.7f); ball(inner,.55f,.04f,.02f,.55f,.6f)
        if (age > .6f) {
            val u = (age-.6f)/.5f; val solid = radius*(.05f+.95f*u*u*(3-2*u)); val total = solid+radius*.5f
            paint.shader = RadialGradient(0f,0f,total,intArrayOf(Color.BLACK,Color.BLACK,Color.TRANSPARENT),floatArrayOf(0f,solid/total,1f),Shader.TileMode.CLAMP)
            paint.xfermode = erase; paint.alpha = (255*(u/.2f).coerceAtMost(1f)).roundToInt()
            c.drawCircle(0f,0f,total,paint); c.restore()
        }
        paint.xfermode = null; c.restore()
    }
}
