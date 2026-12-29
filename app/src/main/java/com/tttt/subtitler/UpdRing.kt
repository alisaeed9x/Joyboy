package com.tttt.subtitler

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.view.View

/**
 * (v2298 — تصميم اعتمده علي) حلقة التحديث: معدن بحبيبات، نقط أرضية متكررة بتنوّر من الحلقة، انعكاس، وتوهّج.
 * بتتحرك بس وهي [live] (بيلد أو تنزيل شغال) عشان البطارية.
 */
class UpdRing(c: Context, private val th: Theme) : View(c) {
    var pct = 0
    var big = ""
    var small = ""
    var live = false

    private val d = c.resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val box = RectF()
    private var metal: Shader? = null
    private val grain: Shader = run {
        val b = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        val cv = Canvas(b); val q = Paint(); val r = java.util.Random(7)
        repeat(900) {
            q.color = if (r.nextBoolean()) 0x22FFE6D7 else 0x44000000
            val x = r.nextInt(96).toFloat(); val y = r.nextInt(96).toFloat()
            cv.drawRect(x, y, x + 1 + r.nextInt(5), y + 1, q)
        }
        BitmapShader(b, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }

    private fun alpha(color: Int, a: Float): Int = (color and 0x00FFFFFF) or ((a.coerceIn(0f, 1f) * 255).toInt() shl 24)

    private fun ring(cv: Canvas, cx: Float, cy: Float, r: Float, a: Float, pulse: Float) {
        box.set(cx - r, cy - r, cx + r, cy + r)
        p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND
        p.strokeWidth = 12 * d; p.shader = metal; p.alpha = (255 * a).toInt()
        cv.drawOval(box, p)
        p.shader = grain; p.alpha = (255 * a).toInt(); cv.drawOval(box, p)
        p.shader = null
        val sweep = 360f * pct.coerceIn(0, 100) / 100f
        if (sweep <= 0f) return
        // التوهّج: طبقات شفافة أعرض تحت الخط الأساسي
        for ((w, al) in listOf(24f to 0.10f * pulse, 16f to 0.22f * pulse, 10f to 0.45f, 6f to 1f)) {
            p.strokeWidth = w * d; p.color = alpha(th.primary, al * a)
            cv.drawArc(box, -90f, sweep, false, p)
        }
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        metal = LinearGradient(w / 2f - 80 * d, 0f, w / 2f + 80 * d, 160 * d,
            intArrayOf(th.border, th.card, th.muted, th.card), floatArrayOf(0f, 0.35f, 0.6f, 1f), Shader.TileMode.CLAMP)
    }

    override fun onDraw(cv: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val cx = w / 2f; val cy = 84 * d; val r = 64 * d; val floor = 158 * d
        val pulse = if (live) 0.75f + 0.25f * kotlin.math.sin(System.currentTimeMillis() / 420.0).toFloat() else 0.8f
        // أرضية: نفس النقطة متكررة، كل ما تقرب من الحلقة تنوّر
        p.style = Paint.Style.FILL; p.shader = null
        for (row in 0 until 8) {
            val z = row / 7f; val y = floor + z * z * (h - floor - 4 * d); val count = 12 + row
            for (k in 0..count) {
                val x = cx + (k - count / 2f) * (17 * d + z * 16 * d)
                val lit = (1f - kotlin.math.hypot((x - cx) / (150 * d), (y - floor) / (80 * d))).coerceAtLeast(0f)
                p.color = alpha(if (lit > 0.35f) th.primary else th.muted, 0.18f + 0.6f * lit)
                cv.drawOval(x - (2 + z * 4) * d, y - (1 + z * 1.5f) * d, x + (2 + z * 4) * d, y + (1 + z * 1.5f) * d, p)
            }
        }
        // انعكاس الحلقة على الأرضية
        cv.save(); cv.clipRect(0f, floor, w, h); cv.scale(1f, -1f, 0f, floor); ring(cv, cx, cy, r, 0.22f, pulse); cv.restore()
        ring(cv, cx, cy, r, 1f, pulse)
        if (live) {   // (v2307) نقطة نور بتلف حوالين الحلقة طول ما فيه شغل
            box.set(cx - r, cy - r, cx + r, cy + r)
            p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.shader = null
            val from = ((android.os.SystemClock.uptimeMillis() / 5L) % 360L).toFloat()
            for (k in 0..3) { p.strokeWidth = (8 - k) * d; p.color = alpha(0xFFFFFF, 0.9f - k * 0.22f); cv.drawArc(box, from - k * 14f, 14f, false, p) }
        }
        p.style = Paint.Style.FILL; p.textAlign = Paint.Align.CENTER; p.typeface = Typeface.DEFAULT_BOLD
        p.color = th.text; p.textSize = (if (big.length > 5) 24f else 32f) * d
        cv.drawText(big, cx, cy + 6 * d, p)
        p.typeface = Typeface.DEFAULT; p.color = th.muted; p.textSize = 12.5f * d
        val room = 108 * d
        val wide = p.measureText(small)
        if (wide > room) p.textSize = maxOf(9f * d, p.textSize * room / wide)
        cv.drawText(small, cx, cy + 28 * d, p)
        if (live) postInvalidateDelayed(33L)
    }
}
