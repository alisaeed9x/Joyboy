package com.tttt.subtitler

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout

/** (v2393 — طلب علي) مركز الأنيميشن: كل نوع حركة ليه مدة واحدة، والشاشات تاخد من هنا. الدوسة من غير حركة. */
object Anim {
    const val PAGE = 200L      // فتح صفحة
    const val SHEET = 200L     // نافذة أو قايمة
    const val EXPAND = 350L    // فتح فيديو (لسه مش متوصلة)
    const val REORDER = 200L   // ترتيب بالسحب (لسه)
    const val SUCCESS = 470L   // علامة النجاح
    const val PULL = 0.35f     // مقاومة السحب للتحديث (لسه)

    /** دايرة تترسم وبعدها ✓ في نص الشاشة، وبتختفي لوحدها. مابتاخدش اللمس. على الموبايل بس */
    fun success(act: Activity?) {
        if (act == null || act.isFinishing || act.isDestroyed || JT.reduce() || DeviceUi.isTv(act)) return
        act.runOnUiThread {
            try {
                val root = act.window.decorView as? ViewGroup ?: return@runOnUiThread
                val s = (88 * act.resources.displayMetrics.density).toInt()
                val v = Tick(act)
                root.addView(v, FrameLayout.LayoutParams(s, s, Gravity.CENTER))
                ValueAnimator.ofFloat(0f, 1f).apply {
                    duration = SUCCESS
                    addUpdateListener { v.p = it.animatedValue as Float; v.invalidate() }
                    addListener(object : AnimatorListenerAdapter() {
                        override fun onAnimationEnd(animation: Animator) {
                            v.postDelayed({ try { root.removeView(v) } catch (_: Throwable) {} }, 500L)
                        }
                    })
                    start()
                }
            } catch (e: Throwable) { LogStore.err("Anim:success", e) }
        }
    }

    private class Tick(c: Context) : View(c) {
        var p = 0f
        private val d = c.resources.displayMetrics.density
        private val back = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xE6121212.toInt() }
        private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 5f * d; color = 0xFF2ECC71.toInt()
            strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        }
        private val path = Path()
        private val part = Path()
        override fun onDraw(c: Canvas) {
            val w = width.toFloat(); val m = w / 2f
            c.drawCircle(m, m, m, back)
            val pad = 10f * d
            c.drawArc(pad, pad, w - pad, w - pad, -90f, 360f * (p / 0.6f).coerceAtMost(1f), false, line)
            if (p <= 0.6f) return
            path.rewind(); path.moveTo(w * 0.31f, w * 0.52f); path.lineTo(w * 0.45f, w * 0.65f); path.lineTo(w * 0.70f, w * 0.38f)
            val pm = PathMeasure(path, false)
            part.rewind(); pm.getSegment(0f, pm.length * ((p - 0.6f) / 0.4f).coerceAtMost(1f), part, true)
            c.drawPath(part, line)
        }
    }
}
