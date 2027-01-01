package com.tttt.subtitler

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View

/** (v1619) 📈 رسم بياني شريطي لآخر ١٤ يوم مشاهدة — View مخصص مرسوم بـ Canvas بس (بلا مكتبات)، شريط النهاردة بلون مميز. */
object StatsChart {
    /** ارتفاعات الأعمدة بالبكسل: الأعلى = maxPx، الصفر = 0، أي قيمة صغيرة غير صفرية ≥ 3px عشان تبان. */
    fun barHeights(vals: List<Long>, maxPx: Int): IntArray {
        val mx = vals.maxOrNull() ?: 0L
        return IntArray(vals.size) { i -> if (mx <= 0L || vals[i] <= 0L) 0 else maxOf(3, (vals[i] * maxPx / mx).toInt()) }
    }

    fun view(ctx: Context, data: List<Pair<String, Long>>, primary: Int, accent: Int, muted: Int): View =
        ChartView(ctx, data, primary, accent, muted)

    private class ChartView(ctx: Context, private val data: List<Pair<String, Long>>, private val primary: Int, private val accent: Int, private val muted: Int) : View(ctx) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(c: Canvas) {
            val n = data.size; if (n == 0) return
            val w = width.toFloat(); val hgt = height.toFloat()
            val pad = hgt * 0.20f
            val barArea = hgt - pad
            val hs = barHeights(data.map { it.second }, barArea.toInt())
            val slot = w / n
            val bw = slot * 0.55f
            p.strokeWidth = 2f
            p.color = muted
            c.drawLine(0f, barArea, w, barArea, p)
            for (i in 0 until n) {
                val x = slot * i + (slot - bw) / 2f
                val bh = hs[i].toFloat()
                if (bh > 0f) {
                    p.style = Paint.Style.FILL
                    p.color = if (i == n - 1) primary else accent
                    c.drawRoundRect(x, barArea - bh, x + bw, barArea, bw * 0.25f, bw * 0.25f, p)
                }
                if (i % 2 == (n - 1) % 2) {
                    p.color = muted; p.textSize = slot * 0.30f; p.textAlign = Paint.Align.CENTER
                    c.drawText(data[i].first.substringAfterLast('-'), slot * i + slot / 2f, hgt - 2f, p)
                }
            }
        }
    }
}
