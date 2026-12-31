package com.jhaiian.clint.browser

import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView

/** (v2366) هيكل خفيف فوق الصفحة وقت فتح المتصفح لحد ما المحتوى ييجي (بحد أقصى 6 ثواني) */
internal class PageSkeleton(ctx: Context, private val web: () -> WebView?, private val isHome: () -> Boolean) : View(ctx) {
    private val night = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val box = RectF()
    private val start = SystemClock.uptimeMillis()
    private val tick = object : Runnable {
        override fun run() {
            val t = SystemClock.uptimeMillis() - start
            val w = web()
            val ready = t > 300L && w != null && w.url != null && w.progress >= 70
            if (isHome() || ready || t > 6000L) { (parent as? ViewGroup)?.removeView(this@PageSkeleton); return }
            invalidate()
            postDelayed(this, 80L)
        }
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); post(tick) }
    override fun onDetachedFromWindow() { removeCallbacks(tick); super.onDetachedFromWindow() }

    override fun onDraw(c: Canvas) {
        c.drawColor(if (night) 0xFF000000.toInt() else 0xFFF5F0E7.toInt())
        val d = resources.displayMetrics.density
        val phase = ((SystemClock.uptimeMillis() - start) % 1100L) / 1100f
        val pulse = 1f - kotlin.math.abs(phase * 2f - 1f)
        paint.color = if (night) 0xFF1C1C1C.toInt() else 0xFFE6D8C5.toInt()
        paint.alpha = (130 + 125 * pulse).toInt()
        val pad = 14f * d
        fun bar(top: Float, height: Float, share: Float) {
            box.set(width - pad - (width - 2 * pad) * share, top * d, width - pad, (top + height) * d)
            c.drawRoundRect(box, 10f * d, 10f * d, paint)
        }
        bar(24f, 180f, 1f)
        var y = 224f
        repeat(4) {
            bar(y, 16f, 0.95f); bar(y + 28f, 16f, 0.7f); bar(y + 62f, 70f, 1f)
            y += 156f
        }
    }
}
