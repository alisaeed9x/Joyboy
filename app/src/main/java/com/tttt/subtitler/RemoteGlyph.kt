package com.tttt.subtitler

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable

/** (v1481) أيقونة ريموت تلفزيون مرسومة (خطوط رفيعة زي أيقونات يوتيوب في الأب): جسم + زرار باور + دايرة اتجاهات + أزرار صغيرة */
object RemoteGlyph {
    /** بيرسم في مربع 24×24 */
    fun draw24(c: Canvas, p: Paint, color: Int) {
        val st = p.style; val sw = p.strokeWidth; val col = p.color
        p.color = color; p.style = Paint.Style.STROKE; p.strokeWidth = 1.8f
        c.drawRoundRect(RectF(7f, 2f, 17f, 22f), 3f, 3f, p)
        c.drawCircle(12f, 11.4f, 2.6f, p)
        p.style = Paint.Style.FILL
        c.drawCircle(12f, 5.4f, 1.1f, p)
        c.drawCircle(9.8f, 17f, 0.9f, p)
        c.drawCircle(14.2f, 17f, 0.9f, p)
        p.style = st; p.strokeWidth = sw; p.color = col
    }
}

/** (v1481) نفس الأيقونة كـDrawable (للزرار العايم فوق خلفية زجاجية) */
class RemoteDrawable(private val color: Int) : Drawable() {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    override fun draw(c: Canvas) {
        val b = bounds
        val sz = minOf(b.width(), b.height()) * 0.56f
        if (sz <= 0f) return
        c.save()
        c.translate(b.exactCenterX() - sz / 2f, b.exactCenterY() - sz / 2f)
        val k = sz / 24f; c.scale(k, k)
        RemoteGlyph.draw24(c, p, color)
        c.restore()
    }
    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(cf: ColorFilter?) {}
    @Suppress("OVERRIDE_DEPRECATION")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
