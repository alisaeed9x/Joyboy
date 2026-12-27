package com.tttt.subtitler

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable

/** (v2252) شريط تبويب iOS: سطح مصمت وخط رفيع من فوق. المختار بيتلوّن بلون البرنامج (مفيش فقاعة) */
class GlassNavBar(private val d: Float, private val fill: Int, private val line: Int) : Drawable() {
    var tint: Int? = null
        set(v) { field = v; invalidateSelf() }
    private val p = Paint()

    override fun draw(c: Canvas) {
        val b = bounds
        p.color = tint?.let { it or 0xFF000000.toInt() } ?: (fill or 0xFF000000.toInt())
        c.drawRect(b, p)
        p.color = line
        c.drawRect(b.left.toFloat(), b.top.toFloat(), b.right.toFloat(), b.top + maxOf(1f, 0.5f * d), p)
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: ColorFilter?) {}
    @Deprecated("Deprecated in Java") override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
