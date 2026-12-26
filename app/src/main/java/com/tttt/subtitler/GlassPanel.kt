package com.tttt.subtitler

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable

/** زجاج الشيتات والحوارات (نفس شكل الشريط السفلي) من غير بلور. المرجع docs/refs/glass-sheets */
class GlassPanel(private val radii: FloatArray, private val light: Boolean, private val d: Float) : Drawable() {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val rect = RectF()
    private var body: Shader? = null
    private var rim: Shader? = null

    override fun onBoundsChange(b: Rect) {
        val half = 0.75f * d
        rect.set(b.left + half, b.top + half, b.right - half, b.bottom - half)
        path.reset(); path.addRoundRect(rect, radii, Path.Direction.CW)
        body = LinearGradient(0f, rect.top, 0f, rect.bottom,
            if (light) 0xFAFFFFFF.toInt() else 0xF22A2628.toInt(),
            if (light) 0xF5EFE6D8.toInt() else 0xEB5A493D.toInt(), Shader.TileMode.CLAMP)
        val mid = if (light) 0x558B6B50 else 0x55FFFFFF
        rim = LinearGradient(rect.left, rect.top, rect.right, rect.bottom,
            intArrayOf(0xF2FFFFFF.toInt(), mid, mid, 0xE6FFFFFF.toInt()), floatArrayOf(0f, .35f, .68f, 1f), Shader.TileMode.CLAMP)
    }

    override fun draw(c: Canvas) {
        p.style = Paint.Style.FILL; p.color = -1; p.shader = body
        c.drawPath(path, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.5f * d; p.shader = rim
        c.drawPath(path, p)
    }

    override fun getOutline(o: Outline) { o.setRoundRect(bounds, radii.minOrNull() ?: 0f); o.alpha = 1f }
    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: ColorFilter?) {}
    @Deprecated("Deprecated in Java") override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    companion object {
        /** خانة جوه الشيت (سطر اختيار · زرار · بلاطة) */
        fun cell(th: Theme, radiusPx: Float, d: Float): GradientDrawable = GradientDrawable().apply {
            setColor(if (th.isLight) 0x148B6B50 else 0x14FFFFFF)
            cornerRadius = radiusPx
            setStroke(maxOf(1, d.toInt()), if (th.isLight) 0x338B6B50 else 0x38FFFFFF)
        }
    }
}
