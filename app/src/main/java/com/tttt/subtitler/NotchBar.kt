package com.tttt.subtitler

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable

/** خلفية الشريط السفلي: كبسولة فيها تجويف بيتحرك وفقاعة طايرة فوقه */
class NotchBar(private val d: Float, var fill: Int, private val rim: Int, private val bubble: Int) : Drawable() {
    var cx = -1f
        set(v) { field = v; invalidateSelf() }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    val lift = (22 * d).toInt()

    override fun draw(c: Canvas) {
        val l = bounds.left + 6 * d; val r = bounds.right - 6 * d
        val t = bounds.top + lift.toFloat(); val b = bounds.bottom - 3 * d
        val rad = 24 * d; val min = 10 * d; val depth = 32 * d
        val x = if (cx < 0) -1000f else cx
        val wl = (x - l - min).coerceIn(0f, 44 * d); val wr = (r - x - min).coerceIn(0f, 44 * d)
        val rl = if (cx < 0) rad else (x - wl - l).coerceIn(min, rad)
        val rr = if (cx < 0) rad else (r - x - wr).coerceIn(min, rad)
        path.reset()
        path.moveTo(l, t + rl)
        path.quadTo(l, t, l + rl, t)
        if (cx >= 0) {
            path.lineTo(x - wl, t)
            path.cubicTo(x - wl * .5f, t, x - wl * .65f, t + depth, x, t + depth)
            path.cubicTo(x + wr * .65f, t + depth, x + wr * .5f, t, x + wr, t)
        }
        path.lineTo(r - rr, t)
        path.quadTo(r, t, r, t + rr)
        path.lineTo(r, b - rad)
        path.quadTo(r, b, r - rad, b)
        path.lineTo(l + rad, b)
        path.quadTo(l, b, l, b - rad)
        path.close()
        p.style = Paint.Style.FILL; p.color = fill; c.drawPath(path, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = d; p.color = rim; c.drawPath(path, p)
        if (cx >= 0) {
            p.style = Paint.Style.FILL; p.color = bubble; c.drawCircle(x, t + 3 * d, 22 * d, p)
            p.style = Paint.Style.STROKE; p.color = rim; c.drawCircle(x, t + 3 * d, 22 * d, p)
        }
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: ColorFilter?) {}
    @Deprecated("Deprecated in Java") override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
