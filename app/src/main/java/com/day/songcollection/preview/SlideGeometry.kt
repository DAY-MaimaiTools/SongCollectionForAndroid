package com.day.songcollection.preview

import android.content.Context
import com.day.songcollection.R
import org.json.JSONObject
import kotlin.math.*

internal class SlideGeometry(private val templates: Map<String, FloatArray>) {
    companion object {
        fun load(context: Context): SlideGeometry {
            val json = context.resources.openRawResource(R.raw.preview_slide_bars).bufferedReader().use { JSONObject(it.readText()) }
            return SlideGeometry(json.keys().asSequence().associateWith { name ->
                val a = json.getJSONArray(name); FloatArray(a.length()) { a.getDouble(it).toFloat() }
            })
        }
    }

    private val cache = mutableMapOf<Leg, FloatArray>()
    private val segments = mutableMapOf<Leg, FloatArray>()
    fun bars(leg: Leg): FloatArray = segments.getOrPut(leg) {
        val xy = points(leg)
        val wifi = leg.shape == "w"
        val fractions = floatArrayOf(0f,.094f,.178f,.266f,.355f,.462f,.57f,.674f,.779f,.884f,1f)
        val dx = x(leg.to)-x(leg.from); val dy = y(leg.to)-y(leg.from)
        val cosA = cos(67.4 * PI / 180).toFloat(); val sinA = sin(67.4 * PI / 180).toFloat()
        FloatArray((if (wifi) fractions.size else xy.size / 2 - 2) * 8).also { out ->
            for (i in 0 until out.size / 8) {
                val j = 2*i+2
                val ux = if (wifi) dx else xy[j+2]-xy[j]; val uy = if (wifi) dy else xy[j+3]-xy[j+1]
                val len = hypot(ux,uy).coerceAtLeast(.001f); val u = ux/len; val v = uy/len
                val d = if (wifi) len*(.075f+.9f*fractions[i]) else 0f
                val a = if (wifi) x(leg.from)+u*d else xy[j]; val b = if (wifi) y(leg.from)+v*d else xy[j+1]
                val arm = cosA*d+.075f*(1-i/10f)
                val back = if (wifi) arm*cosA else .046f; val side = if (wifi) arm*sinA else .046f
                val k = i*8
                out[k]=a-u*back-v*side; out[k+1]=b-v*back+u*side
                out[k+2]=a; out[k+3]=b; out[k+4]=a; out[k+5]=b
                out[k+6]=a-u*back+v*side; out[k+7]=b-v*back-u*side
            }
        }
    }
    fun points(leg: Leg): FloatArray = cache.getOrPut(leg) {
        val (shape, from, to, via) = leg
        val rel = (to - from + 8) % 8 + 1
        val upper = from in 1..2 || from in 7..8
        val mirror = when (shape) {
            "-", "^" -> rel > 5
            "<" -> upper
            ">" -> !upper
            "V" -> via == (from + 1) % 8 + 1
            else -> shape in listOf("z", "q", "qq")
        }
        val n = if (mirror) (9 - rel) % 8 + 1 else rel
        val name = when (shape) {
            "-" -> "line$n"; "^", "<", ">" -> "circle$n"; "v" -> "v$n"; "V" -> "L$n"
            "p", "q" -> "pq$n"; "pp", "qq" -> "ppqq$n"; "s", "z" -> "s"; else -> "wifi"
        }
        val raw = templates[name] ?: return@getOrPut floatArrayOf(x(from), y(from), x(to), y(to))
        val angle = (from - if (mirror) 0 else 1) * PI / 4
        val c = cos(angle).toFloat(); val s = sin(angle).toFloat()
        FloatArray(raw.size + 4).also { result ->
            result[0] = x(from); result[1] = y(from)
            for (i in raw.indices step 2) {
                val a = if (mirror) -raw[i] else raw[i]; val b = raw[i + 1]
                result[i + 2] = a * c - b * s; result[i + 3] = a * s + b * c
            }
            result[result.lastIndex - 1] = x(to); result[result.lastIndex] = y(to)
        }
    }
}

internal fun x(key: Int) = cos((key - 2.5) * PI / 4).toFloat()
internal fun y(key: Int) = sin((key - 2.5) * PI / 4).toFloat()
