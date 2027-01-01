package com.tttt.subtitler

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader

/** رسمة الشريط الزجاجي: pos = مكان الفقاعة بوحدة «زرار» (كسر أثناء الحركة) */
class GlassNavPainter(private val d: Float) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val ic = Path()

    fun ease(t: Float): Float = if (t < .5f) 4 * t * t * t else { val u = -2 * t + 2; 1 - u * u * u / 2 }
    fun barH(w: Float): Float = minOf(62 * d, (w - 28 * d) * .165f)
    fun step(w: Float, n: Int): Float = (w - 28 * d - 2 * barH(w) * .76f) / (n - 1)
    fun iconX(w: Float, n: Int, i: Float): Float = 14 * d + barH(w) * .76f + step(w, n) * i

    private fun mix(c: Int, w: Float): Int {
        fun ch(s: Int) = (((c shr s) and 255) * (1 - w) + 255 * w).toInt()
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    fun draw(c: Canvas, w: Float, top: Float, n: Int, pos: Float, accent: Int, press: Int) {
        val h = barH(w); val l = 14 * d; val r = w - 14 * d; val b = top + h; val rad = h / 2
        val x = iconX(w, n, pos)
        val hw = minOf(h * .8f, step(w, n) * 1.25f); val dep = h * .46f
        val rl = maxOf(9 * d, minOf(rad, x - hw - l)); val rr = maxOf(9 * d, minOf(rad, r - x - hw))
        val wl = minOf(hw, x - l - rl); val wr = minOf(hw, r - x - rr)
        path.reset()
        path.moveTo(l, top + rl); path.quadTo(l, top, l + rl, top); path.lineTo(x - wl, top)
        path.cubicTo(x - wl * .5f, top, x - wl * .64f, top + dep, x, top + dep)
        path.cubicTo(x + wr * .64f, top + dep, x + wr * .5f, top, x + wr, top)
        path.lineTo(r - rr, top); path.quadTo(r, top, r, top + rr)
        path.lineTo(r, b - rad); path.quadTo(r, b, r - rad, b); path.lineTo(l + rad, b); path.quadTo(l, b, l, b - rad)
        path.close()
        val cy = top + h * .05f; val br = minOf(h * .33f, step(w, n) * .46f)
        // ظل ناعم تحت الكبسولة
        c.save(); c.translate(0f, 7 * d)
        p.style = Paint.Style.STROKE
        for (k in 16 downTo 1) { p.strokeWidth = k * 1.2f * d; p.color = 0x05000000; c.drawPath(path, p) }
        c.restore()
        // جسم الزجاج
        p.style = Paint.Style.FILL; p.color = -1
        p.shader = LinearGradient(0f, top, 0f, b, 0xC72A2628.toInt(), 0x9E8A6F5C.toInt(), Shader.TileMode.CLAMP)
        c.drawPath(path, p)
        c.save(); c.clipPath(path)
        // توهج داخلي على الحواف
        p.shader = null; p.style = Paint.Style.STROKE
        for (k in 18 downTo 1) { p.strokeWidth = k * .85f * d; p.color = 0x04FFFFFF; c.drawPath(path, p) }
        // لمعة الطرفين
        p.color = -1
        p.shader = LinearGradient(l, 0f, r, 0f, intArrayOf(0x16FFFFFF, 0x00FFFFFF, 0x00FFFFFF, 0x12FFFFFF), floatArrayOf(0f, .18f, .82f, 1f), Shader.TileMode.CLAMP)
        for (k in 8 downTo 1) { p.strokeWidth = k * 1.6f * d; c.drawPath(path, p) }
        p.shader = null
        // نور الفقاعة على التجويف
        for (k in 14 downTo 1) { p.strokeWidth = k * .8f * d; p.color = 0x05FFFFFF; c.drawCircle(x, cy, br + 7 * d, p) }
        c.restore()
        // الحرف اللامع
        p.strokeWidth = 1.5f * d; p.color = -1
        p.shader = LinearGradient(l, top, r, b, intArrayOf(0xF2FFFFFF.toInt(), 0x55FFFFFF, 0x66FFFFFF, 0xE6FFFFFF.toInt()), floatArrayOf(0f, .35f, .68f, 1f), Shader.TileMode.CLAMP)
        c.drawPath(path, p); p.shader = null
        // هالة حوالين الفقاعة
        for (k in 12 downTo 1) { p.strokeWidth = k * 1.1f * d; p.color = (mix(accent, .3f) and 0xFFFFFF) or 0x09000000; c.drawCircle(x, cy, br, p) }
        p.style = Paint.Style.FILL; p.color = -1
        p.shader = LinearGradient(x - br, cy - br, x + br, cy + br, mix(accent, .22f), accent and 0xE0FFFFFF.toInt(), Shader.TileMode.CLAMP)
        c.drawCircle(x, cy, br, p)
        // انعكاس نور من تحت ومن فوق جوه الفقاعة
        p.shader = LinearGradient(0f, cy - br, 0f, cy + br, intArrayOf(0x40FFFFFF, 0x00FFFFFF, 0x00FFFFFF, 0x66FFFFFF), floatArrayOf(0f, .3f, .62f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(x, cy, br - 2 * d, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.4f * d
        p.shader = LinearGradient(x - br, cy - br, x + br, cy + br, intArrayOf(0xD9FFFFFF.toInt(), 0x33FFFFFF, 0xB3FFFFFF.toInt()), floatArrayOf(0f, .5f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(x, cy, br, p); p.shader = null
        val s = h / 72f; val iy = top + h * .45f
        val near = Math.round(pos)
        for (i in 0 until n) {
            val a = (Math.abs(pos - i) * 2 - .7f).coerceIn(0f, 1f)
            icon(c, i, iconX(w, n, i.toFloat()), iy, s, a, if (i == press && i != near) mix(accent, .55f) else -1)
        }
        val a = maxOf(0f, 1 - Math.abs(pos - near) * 2.4f)
        icon(c, near, x, cy, s * (.45f + .65f * a), a, -1)
    }

    /** أيقونات على شبكة 24×24 */
    private fun icon(c: Canvas, i: Int, x: Float, y: Float, s: Float, a: Float, color: Int) {
        if (a <= .01f) return
        ic.reset()
        fun m(a: Float, b: Float) = ic.moveTo(a, b)
        fun t(a: Float, b: Float) = ic.lineTo(a, b)
        fun o(cx: Float, cy: Float, r: Float) = ic.addCircle(cx, cy, r, Path.Direction.CW)
        when (i) {
            0 -> { m(4f, 5f); t(20f, 5f); t(20f, 19f); t(4f, 19f); ic.close(); m(8f, 5f); t(8f, 19f); m(16f, 5f); t(16f, 19f); m(4f, 12f); t(20f, 12f) }
            1 -> { m(9f, 18f); t(9f, 5f); t(20f, 3f); t(20f, 16f); o(6f, 18f, 3f); o(17f, 16f, 3f) }
            2 -> { o(12f, 12f, 9f); m(3f, 12f); t(21f, 12f); m(12f, 3f); ic.cubicTo(15f, 6f, 15f, 18f, 12f, 21f); ic.cubicTo(9f, 18f, 9f, 6f, 12f, 3f) }
            3 -> { m(3f, 6f); t(21f, 6f); t(21f, 18f); t(3f, 18f); ic.close(); m(10f, 9f); t(15f, 12f); t(10f, 15f); ic.close() }
            4 -> { m(3f, 6f); t(9f, 6f); t(11f, 8f); t(21f, 8f); t(21f, 19f); t(3f, 19f); ic.close() }
            else -> { m(12f, 4f); t(12f, 15f); m(7f, 11f); t(12f, 16f); t(17f, 11f); m(5f, 20f); t(19f, 20f) }
        }
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.8f; p.strokeCap = Paint.Cap.ROUND; p.strokeJoin = Paint.Join.ROUND
        p.color = color; p.alpha = (a * 255).toInt()
        c.save(); c.translate(x - 12 * s, y - 12 * s); c.scale(s, s); c.drawPath(ic, p); c.restore()
    }
}
