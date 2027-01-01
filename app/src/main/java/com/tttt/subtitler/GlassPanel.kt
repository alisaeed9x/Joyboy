package com.tttt.subtitler

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable

/** (v2252) أسطح iOS: لوح مصمت بيتبع الثيم (من غير زجاج ولا لمعة). dark = فوق الفيديو. المرجع docs/refs/ui-styles */
class GlassPanel(private val radii: FloatArray, private val fill: Int) : Drawable() {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val rect = RectF()

    override fun onBoundsChange(b: Rect) {
        rect.set(b)
        path.reset(); path.addRoundRect(rect, radii, Path.Direction.CW)
    }

    override fun draw(c: Canvas) {
        p.color = fill
        c.drawPath(path, p)
    }

    override fun getOutline(o: Outline) { o.setRoundRect(bounds, radii.minOrNull() ?: 0f); o.alpha = 1f }
    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: ColorFilter?) {}
    @Deprecated("Deprecated in Java") override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    companion object {
        private fun isDark(dark: Boolean): Boolean = dark || !Glass.theme().isLight

        /** لوح الشيت/الحوار */
        fun surface(radii: FloatArray, dark: Boolean = false): GlassPanel =
            GlassPanel(radii, if (isDark(dark)) 0xFF1C1C1E.toInt() else Glass.theme().bg or 0xFF000000.toInt())

        /** خانة جوه اللوح (سطر اختيار · زرار · بلاطة) */
        fun cell(radiusPx: Float, d: Float, dark: Boolean = false): GradientDrawable = GradientDrawable().apply {
            setColor(if (isDark(dark)) 0xFF2C2C2E.toInt() else Glass.theme().card or 0xFF000000.toInt())
            cornerRadius = minOf(radiusPx, 10 * d)
        }

        /** الزرار الأساسي: لون البرنامج مصمت */
        fun accent(th: Theme, radiusPx: Float, d: Float): GradientDrawable = GradientDrawable().apply {
            setColor(th.primary or 0xFF000000.toInt())
            cornerRadius = minOf(radiusPx, 10 * d)
        }

        /** الكلام اللي فوق لون البرنامج */
        fun onAccent(th: Theme): Int =
            if ((0.299f * Color.red(th.primary) + 0.587f * Color.green(th.primary) + 0.114f * Color.blue(th.primary)) / 255f < 0.65f) Color.WHITE else Color.BLACK

        /** دايرة الاختيار (واحد) أو مربعه (أكتر من واحد) */
        fun mark(th: Theme, on: Boolean, square: Boolean, d: Float): GradientDrawable {
            val r = (if (square) 7 else 11) * d
            val g = GradientDrawable().apply {
                cornerRadius = r
                if (on) { setColor(th.primary or 0xFF000000.toInt()) } else setStroke(maxOf(1, (1.5f * d).toInt()), th.muted)
            }
            g.setSize((22 * d).toInt(), (22 * d).toInt())
            return g
        }
    }
}
