package com.tttt.subtitler

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView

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
        fun cell(radiusPx: Float, d: Float): GradientDrawable = GradientDrawable().apply {
            setColor(0x1AFFFFFF)
            cornerRadius = radiusPx
            setStroke(maxOf(1, d.toInt()), 0x40FFFFFF)
        }

        /** الزرار الأساسي: كبسولة بلون البرنامج وحرف لامع */
        fun accent(th: Theme, radiusPx: Float, d: Float): GradientDrawable = GradientDrawable(GradientDrawable.Orientation.TL_BR,
            intArrayOf(Glass.blend(th.primary, Color.WHITE, 0.2f), Glass.blend(th.primary, Color.BLACK, 0.12f))).apply {
            cornerRadius = radiusPx
            setStroke(maxOf(1, d.toInt()), 0xB3FFFFFF.toInt())
        }

        /** دايرة الاختيار (واحد) أو مربعه (أكتر من واحد) */
        fun mark(th: Theme, on: Boolean, square: Boolean, d: Float): GradientDrawable {
            val r = (if (square) 7 else 11) * d
            val g = if (on) accent(th, r, d) else GradientDrawable().apply { cornerRadius = r; setStroke(maxOf(1, (1.5f * d).toInt()), 0x99FFFFFF.toInt()) }
            g.setSize((22 * d).toInt(), (22 * d).toInt())
            return g
        }

        /** الكلام الغامق يبقى فاتح، والكروت القديمة تبقى خانات زجاج (ولو اتضافت بعدين) */
        fun inkOnGlass(root: View, th: Theme) {
            // الأولاد بس، ولازم اللوح لسه زجاج: لو الصفحة بدّلت خلفيتها (الإعدادات المدمجة) الكلام مايتفتّحش على خلفية فاتحة
            root.viewTreeObserver.addOnPreDrawListener {
                if (root.background is GlassPanel) {
                    if (root is ViewGroup) for (i in 0 until root.childCount) ink(root.getChildAt(i), th) else ink(root, th)
                }
                true
            }
        }

        private fun lum(c: Int): Float = (0.299f * Color.red(c) + 0.587f * Color.green(c) + 0.114f * Color.blue(c)) / 255f

        private fun lighten(c: Int): Int {
            fun m(x: Int) = x + ((255 - x) * 0.82f).toInt()
            return Color.argb(maxOf(Color.alpha(c), 0xB0), m(Color.red(c)), m(Color.green(c)), m(Color.blue(c)))
        }

        private fun fillOf(b: Drawable?): Int? = when (b) {
            is GradientDrawable -> b.color?.defaultColor ?: b.colors?.firstOrNull()
            is ColorDrawable -> b.color
            is LayerDrawable -> if (b.numberOfLayers > 0) fillOf(b.getDrawable(0)) else null
            else -> null
        }

        private fun ink(v: View, th: Theme) {
            val bg = v.background
            val fill = fillOf(bg)
            // الكروت بس (فيها محتوى) — عيّنات الألوان والنقط الصغيرة تفضل زي ما هي
            val card = (v is ViewGroup && v.childCount > 0) || (v is TextView && v.text.isNotEmpty())
            if (card && fill != null && Color.alpha(fill) >= 0xC0) {
                val d = v.resources.displayMetrics.density
                val r = (bg as? GradientDrawable)?.let { try { it.cornerRadius } catch (_: Throwable) { 0f } } ?: 0f
                val rgb = fill and 0xFFFFFF
                if (rgb == (th.primary and 0xFFFFFF) && lum(fill) < 0.65f) {
                    // الحد الأبيض علامة إننا لوّنّاه، فمايتعملش تاني
                    if ((bg as? GradientDrawable)?.colors?.firstOrNull() != Glass.blend(th.primary, Color.WHITE, 0.2f)) v.background = accent(th, 23 * d, d)
                } else if (rgb == (th.primary and 0xFFFFFF)) {
                    // لون البرنامج الفاتح: كبسولة موكا عشان الاختيار يفضل باين والكلام مقري
                    v.background = GradientDrawable().apply { setColor(0xFF8B6B50.toInt()); cornerRadius = maxOf(r, 18 * d); setStroke(maxOf(1, d.toInt()), 0xB3FFFFFF.toInt()) }
                } else if (rgb == (th.bg and 0xFFFFFF) || lum(fill) > 0.72f || rgb == (th.card and 0xFFFFFF) || rgb == (th.surface and 0xFFFFFF)) {
                    v.background = cell(maxOf(r, 18 * d), d)
                }
            }
            if (v is TextView) {
                if (lum(v.currentTextColor) < 0.6f) v.setTextColor(lighten(v.currentTextColor))
                if (v is EditText && lum(v.currentHintTextColor) < 0.6f) v.setHintTextColor(lighten(v.currentHintTextColor))
            }
            if (v is ViewGroup) for (i in 0 until v.childCount) ink(v.getChildAt(i), th)
        }
    }
}
