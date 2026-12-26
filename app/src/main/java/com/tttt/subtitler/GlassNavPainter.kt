package com.tttt.subtitler

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Shader
import android.graphics.drawable.Drawable

/** الشريط الزجاجي: كبسولة بلمعة، تجويف بيتحرك، وفقاعة بلون البرنامج (المرجع docs/refs/glass-nav) */
class GlassNavBar(private val d: Float, private val accent: Int) : Drawable() {
    var cx = -1f
        set(v) { field = v; invalidateSelf() }
    /** عرض الزرار الواحد */
    var step = 0f
    var tint: Int? = null
        set(v) { field = v; invalidateSelf() }
    val lift = (24 * d).toInt()
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()

    private fun mix(c: Int, w: Float): Int {
        fun ch(s: Int) = (((c shr s) and 255) * (1 - w) + 255 * w).toInt()
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    override fun draw(c: Canvas) {
        val l = bounds.left + d; val r = bounds.right - d
        val top = bounds.top + lift.toFloat(); val b = bounds.bottom - d
        val h = b - top
        if (h <= 0f) return
        val rad = h / 2
        val on = cx >= 0f
        val x = if (on) cx else -10000f
        val st = if (step > 0f) step else h
        val hw = minOf(h * .8f, st * 1.25f); val dep = if (on) h * .46f else 0f
        val rl = if (on) maxOf(9 * d, minOf(rad, x - hw - l)) else rad
        val rr = if (on) maxOf(9 * d, minOf(rad, r - x - hw)) else rad
        val wl = minOf(hw, x - l - rl).coerceAtLeast(0f); val wr = minOf(hw, r - x - rr).coerceAtLeast(0f)
        path.reset()
        path.moveTo(l, top + rl); path.quadTo(l, top, l + rl, top)
        if (on) {
            path.lineTo(x - wl, top)
            path.cubicTo(x - wl * .5f, top, x - wl * .64f, top + dep, x, top + dep)
            path.cubicTo(x + wr * .64f, top + dep, x + wr * .5f, top, x + wr, top)
        }
        path.lineTo(r - rr, top); path.quadTo(r, top, r, top + rr)
        path.lineTo(r, b - rad); path.quadTo(r, b, r - rad, b); path.lineTo(l + rad, b); path.quadTo(l, b, l, b - rad)
        path.close()
        val cy = top + h * .05f; val br = minOf(h * .33f, st * .46f)
        // ظل ناعم تحت الكبسولة
        c.save(); c.translate(0f, 7 * d)
        p.style = Paint.Style.STROKE
        for (k in 16 downTo 1) { p.strokeWidth = k * 1.2f * d; p.color = 0x05000000; c.drawPath(path, p) }
        c.restore()
        // جسم الزجاج
        p.style = Paint.Style.FILL; p.color = -1
        val tc = tint
        p.shader = LinearGradient(0f, top, 0f, b, if (tc != null) (tc and 0xFFFFFF) or (0xD9 shl 24) else 0xC72A2628.toInt(), if (tc != null) (tc and 0xFFFFFF) or (0xB3 shl 24) else 0x9E8A6F5C.toInt(), Shader.TileMode.CLAMP)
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
        if (on) for (k in 14 downTo 1) { p.strokeWidth = k * .8f * d; p.color = 0x05FFFFFF; c.drawCircle(x, cy, br + 7 * d, p) }
        c.restore()
        // الحرف اللامع
        p.strokeWidth = 1.5f * d; p.color = -1
        p.shader = LinearGradient(l, top, r, b, intArrayOf(0xF2FFFFFF.toInt(), 0x55FFFFFF, 0x66FFFFFF, 0xE6FFFFFF.toInt()), floatArrayOf(0f, .35f, .68f, 1f), Shader.TileMode.CLAMP)
        c.drawPath(path, p); p.shader = null
        if (!on) return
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
        p.style = Paint.Style.FILL; p.color = -1
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: ColorFilter?) {}
    @Deprecated("Deprecated in Java") override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
