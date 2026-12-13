package com.tttt.subtitler

import android.animation.ValueAnimator
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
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
 * (v1901 — بطلب علي) اللودينج الرسمي للتطبيق: حلقة نقط على طريقة ويندوز 8.1.
 * 6 نقط ثابتة على دايرة، بتلف بسرعة منتظمة، والنقطة اللي لسه طالعة أكبر وأوضح والباقي بيتلاشى وراها.
 * مفيش أي شكل تاني: اتشال لودر MeeTube (الـAVD) وإعداد اختيار اللودر خلاص.
 */
class WinSpinnerDrawable : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private var t = 0f
    private val anim = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 1150; repeatCount = ValueAnimator.INFINITE; interpolator = LinearInterpolator()
        addUpdateListener { t = it.animatedValue as Float; invalidateSelf() }
    }

    /** «تقليل الحركة»: بنعرض الحلقة ساكنة بدل ما تلف */
    private fun still(): Boolean = try { Skins.dur(100L) <= 0L } catch (_: Throwable) { false }

    fun start() {
        if (still()) { invalidateSelf(); return }
        if (!anim.isStarted) anim.start()
    }

    fun stop() { anim.cancel() }

    override fun draw(c: Canvas) {
        if (!still() && !anim.isStarted) anim.start()
        val b = bounds
        val cx = b.exactCenterX(); val cy = b.exactCenterY()
        val side = minOf(b.width(), b.height()).toFloat()
        val r = side * 0.32f
        val base = side * 0.075f
        for (k in 0 until 6) {
            var x = t - k / 6f
            x -= Math.floor(x.toDouble()).toFloat()
            val ang = Math.toRadians(x * 360.0 - 90.0)
            val lead = 1f - x                                  // النقطة الطالعة أكبر
            paint.alpha = (60 + (195 * lead)).toInt().coerceIn(0, 255)
            c.drawCircle(cx + (r * Math.cos(ang)).toFloat(), cy + (r * Math.sin(ang)).toFloat(), base * (0.55f + 0.45f * lead), paint)
        }
    }

    override fun setAlpha(a: Int) { paint.alpha = a }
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
