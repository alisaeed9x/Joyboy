package com.tttt.subtitler

import android.animation.ValueAnimator
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RectF
import android.os.SystemClock
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.view.animation.LinearInterpolator
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.TextView

/**
 * (v2284 — بطلب علي) لودينج التطبيق: 6 أشكال من الإعدادات (loader_style)، والأساسي 4 «أعمدة الصوت».
 * 1 قوس بيتمدد · 2 حلقتين عكس بعض · 3 زرار تشغيل بيترسم · 4 أعمدة صوت · 5 بكرة فيلم · 6 نبضة.
 */
class WinSpinnerDrawable(private val forced: Int = 0) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private var baseAlpha = 255
    private val box = RectF()
    private val tri = Path().apply { moveTo(15f, 10f); lineTo(39f, 24f); lineTo(15f, 38f); close() }
    private val part = Path()
    private val measure = PathMeasure(tri, false)
    private val anim = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 1000; repeatCount = ValueAnimator.INFINITE; interpolator = LinearInterpolator()
        addUpdateListener { invalidateSelf() }
    }

    /** «تقليل الحركة»: بنعرض الشكل ساكن */
    private fun still(): Boolean = try { Skins.dur(100L) <= 0L } catch (_: Throwable) { false }

    private fun style(): Int = if (forced in 1..6) forced else try { Cfg.int("loader_style", 4).coerceIn(1, 6) } catch (_: Throwable) { 4 }

    fun start() {
        if (still()) { invalidateSelf(); return }
        if (!anim.isStarted) anim.start()
    }

    fun stop() { anim.cancel() }

    private fun phase(periodMs: Long, shift: Float = 0f): Float {
        val x = (if (still()) 0.25f else (SystemClock.uptimeMillis() % periodMs) / periodMs.toFloat()) + shift
        return x - Math.floor(x.toDouble()).toFloat()
    }

    private fun alpha(f: Float) { paint.alpha = (baseAlpha * f).toInt().coerceIn(0, 255) }

    private fun arc(c: Canvas, r: Float, from: Float, sweep: Float) {
        box.set(24f - r, 24f - r, 24f + r, 24f + r); c.drawArc(box, from, sweep, false, paint)
    }

    override fun draw(c: Canvas) {
        if (!still() && !anim.isStarted) anim.start()
        val b = bounds
        val side = minOf(b.width(), b.height()).toFloat()
        if (side <= 0f) return
        c.save()
        c.translate(b.exactCenterX() - side / 2f, b.exactCenterY() - side / 2f)
        c.scale(side / 48f, side / 48f)
        paint.style = Paint.Style.STROKE; paint.strokeWidth = 4f; alpha(1f)
        when (style()) {
            1 -> {
                val grow = (1f - Math.cos(phase(1400L) * 2 * Math.PI).toFloat()) / 2f
                arc(c, 18f, phase(1000L) * 360f - 90f + phase(1400L) * 360f, 30f + 220f * grow)
            }
            2 -> {
                arc(c, 19f, phase(1000L) * 360f, 235f)
                alpha(0.55f); arc(c, 11f, -phase(1600L) * 360f, 145f)
            }
            3 -> {
                alpha(0.18f); c.drawPath(tri, paint); alpha(1f)
                val len = measure.length
                val from = phase(1300L) * len
                val to = from + len * 0.35f
                part.reset()
                measure.getSegment(from, minOf(to, len), part, true)
                if (to > len) measure.getSegment(0f, to - len, part, true)
                c.drawPath(part, paint)
            }
            5 -> {
                c.rotate(phase(2000L) * 360f, 24f, 24f)
                c.drawCircle(24f, 24f, 20f, paint)
                paint.style = Paint.Style.FILL
                c.drawCircle(24f, 13f, 5f, paint); c.drawCircle(33.5f, 29.5f, 5f, paint); c.drawCircle(14.5f, 29.5f, 5f, paint)
            }
            6 -> {
                for (k in 0..1) {
                    val p = phase(1600L, k * 0.5f)
                    alpha(1f - p); c.drawCircle(24f, 24f, 6f + 14f * p, paint)
                }
                alpha(1f); paint.style = Paint.Style.FILL; c.drawCircle(24f, 24f, 4f, paint)
            }
            else -> {
                paint.strokeWidth = 5f
                val shift = floatArrayOf(0f, 0.78f, 0.56f, 0.33f)
                for (k in 0 until 4) {
                    val h = 4f + 10f * (1f - Math.cos(phase(900L, shift[k]) * 2 * Math.PI).toFloat()) / 2f
                    val x = 10f + k * 9.5f
                    c.drawLine(x, 24f - h, x, 24f + h, paint)
                }
            }
        }
        c.restore()
    }

    override fun setAlpha(a: Int) { baseAlpha = a }
    override fun setColorFilter(f: ColorFilter?) { paint.colorFilter = f; invalidateSelf() }
    @Suppress("OVERRIDE_DEPRECATION")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}

/**
 * (v1122) لودينج البرنامج الموحّد: أي «⏳ …» (وإيموجي اللودينج) في الإشعارات/النصوص بقت بتتعرض بنفس لودينج تشغيل الفيديو
 * (WinSpinnerDrawable / لودر MeeTube) بدل الإيموجي.
 *  • `LoadUi.set(tv, "⏳ بجيب…")` ← بيشيل الإيموجي ويحط اللودينج قبل النص؛ أي نص تاني بعد كده (أو `set` بنص من غير ⏳) بيشيل اللودينج لوحده.
 *  • `LoadUi.view(ctx, dp, color)` ← View لودينج لوحده (بدل ProgressBar الدايري).
 */
object LoadUi {
    const val MARK = "⏳"
    private class St(val d: WinSpinnerDrawable) { var own = false; var on = false }
    private val map = java.util.WeakHashMap<TextView, St>()

    fun isLoad(t: CharSequence?): Boolean = t != null && t.toString().trimStart().startsWith(MARK)
    /** فيه ⏳ في أي مكان في النص (للشرايح/الحالات اللي الإيموجي فيها في النص مش في أوله) */
    fun has(t: CharSequence?): Boolean = t != null && t.toString().contains(MARK)
    /** النص من غير ⏳؛ «…» لوحدها = من غير نص (اللودينج كفاية) */
    fun strip(t: CharSequence?): String {
        val x = (t?.toString() ?: "").replace(MARK, "").replace("  ", " ").trim()
        return if (x == "…" || x == "...") "" else x
    }

    private fun state(tv: TextView): St = map.getOrPut(tv) {
        val st = St(WinSpinnerDrawable())
        tv.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) { if (!st.own && st.on) detach(tv) }   // نص جديد من برّه ← اللودينج يتشال
        })
        tv.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) { if (st.on) st.d.start() }
            override fun onViewDetachedFromWindow(v: View) { st.d.stop() }
        })
        st
    }

    fun set(tv: TextView, t: CharSequence?, dp: Int = 0) {
        if (!has(t)) { map[tv]?.let { if (it.on) detach(tv) }; tv.text = t; return }
        val st = state(tv)
        val txt = strip(t)
        if (st.on && tv.text.toString() == txt) return   // نفس الحالة (بتتنده كل تيك) ← من غير requestLayout
        st.own = true
        try { tv.text = txt } finally { st.own = false }
        val den = tv.resources.displayMetrics.density
        val px = ((if (dp > 0) dp else if (txt.isEmpty()) 30 else 18) * den).toInt()
        st.d.setBounds(0, 0, px, px)
        st.d.setColorFilter(PorterDuffColorFilter(tv.currentTextColor, PorterDuff.Mode.SRC_IN))
        tv.compoundDrawablePadding = if (txt.isEmpty()) 0 else (8 * den).toInt()
        tv.setCompoundDrawablesRelative(st.d, null, null, null)
        st.on = true
        st.d.start()
    }

    fun detach(tv: TextView) {
        val st = map[tv] ?: return
        st.on = false; st.d.stop()
        tv.setCompoundDrawablesRelative(null, null, null, null)
    }

    /** View لودينج لوحده بنفس الأنيميشن (بدل ProgressBar الدايري) — بيشتغل لما يظهر وبيقف لما يتشال */
    fun view(ctx: android.content.Context, dp: Int = 44, color: Int = Color.WHITE): View {
        val d = WinSpinnerDrawable().apply { setColorFilter(PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN)) }
        val v = View(ctx)
        val px = (dp * ctx.resources.displayMetrics.density).toInt()
        v.minimumWidth = px; v.minimumHeight = px   // wrap_content = الحجم ده
        v.foreground = d
        v.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(x: View) { d.start() }
            override fun onViewDetachedFromWindow(x: View) { d.stop() }
        })
        return v
    }
}


/**
 * (v1143) انتقال المتصفح: شريط رفيع لامع بيجري فوق (زي كروم/يوتيوب) بدل حبّة اللودينج الكبيرة. من غير نص ومن غير خلفية.
 * بيتحط في decorView وبيتشال بـremoveView؛ الأنيميشن بيقف لوحده لما الـView يتشال.
 */
object NavLoadBar {
    fun make(ctx: android.content.Context): android.view.View {
        val den = ctx.resources.displayMetrics.density
        val bar = android.widget.FrameLayout(ctx)
        bar.setBackgroundColor(0x22FFFFFF)
        val glow = View(ctx)
        glow.background = android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(0x00D4B896, 0xFFD4B896.toInt(), 0x00D4B896))
        bar.addView(glow, android.widget.FrameLayout.LayoutParams((140 * den).toInt(), -1))
        var anim: android.animation.ValueAnimator? = null
        bar.addOnLayoutChangeListener { _, l, _, r, _, _, _, _, _ ->
            val w = (r - l).toFloat()
            if (w > 0f && anim == null) {
                anim = android.animation.ValueAnimator.ofFloat(-140f * den, w).apply {
                    duration = 900L; repeatCount = android.animation.ValueAnimator.INFINITE
                    interpolator = android.view.animation.AccelerateDecelerateInterpolator()
                    addUpdateListener { glow.translationX = it.animatedValue as Float }
                    start()
                }
            }
        }
        bar.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {}
            override fun onViewDetachedFromWindow(v: View) { anim?.cancel(); anim = null }
        })
        bar.layoutParams = android.widget.FrameLayout.LayoutParams(-1, (3 * den).toInt().coerceAtLeast(3), android.view.Gravity.TOP)
        return bar
    }
}
