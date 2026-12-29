package com.tttt.subtitler

import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.Window
import android.widget.LinearLayout
import android.widget.TextView

/**
 * (v1055) لما الفيديو يخلص: تلات أزرار في نص الشاشة — ⏮ السابق · 🔄 إعادة من الأول · ⏭ التالي.
 * التالي بيبدأ لوحده بعد [autoNextSec] ثواني (لو > 0)؛ أي اختيار تاني بيلغي العدّاد.
 * (v1617) صف تقييم اختياري فوق الأزرار (onRate): ★1-5 بتتحفظ في مخزن المكتبة — التقييم بيلغي العدّاد التلقائي من غير ما يقفل.
 */
object EndOverlay {
    private val h = Handler(Looper.getMainLooper())
    private var dlg: Dialog? = null
    private var tick: Runnable? = null

    fun hide() {
        try { tick?.let { h.removeCallbacks(it) } } catch (_: Throwable) {}
        tick = null
        try { dlg?.setOnDismissListener(null); dlg?.dismiss() } catch (_: Throwable) {}
        dlg = null
    }

    fun show(a: Activity, hasPrev: Boolean, hasNext: Boolean, autoNextSec: Int, onPrev: () -> Unit, onReplay: () -> Unit, onNext: () -> Unit, rate: Int = 0, onRate: ((Int) -> Unit)? = null) {
        hide()
        try {
            if (a.isFinishing || a.isDestroyed) return
            val dd = a.resources.displayMetrics.density
            val big = DeviceUi.isTv(a)
            val th = Themes.byId(Cfg.str("theme", "mx"))
            fun px(v: Int) = (v * dd).toInt()
            var left = if (hasNext) autoNextSec else 0
            fun act(go: () -> Unit) { hide(); try { go() } catch (e: Throwable) { LogStore.err("EndOverlay:act", e) } }
            fun btn(label: String, onClick: () -> Unit): TextView = TextView(a).apply {
                text = label; textSize = if (big) 20f else 16f; gravity = Gravity.CENTER
                isFocusable = true; isClickable = true; layoutDirection = com.tttt.subtitler.I18n.pageDir
                setPadding(px(if (big) 26 else 16), px(if (big) 18 else 13), px(if (big) 26 else 16), px(if (big) 18 else 13))
                fun paint(f: Boolean) {
                    background = GradientDrawable().apply { cornerRadius = px(16).toFloat(); setColor(if (f) th.primary else th.card); setStroke(px(2), th.primary) }
                    setTextColor(if (f) Color.WHITE else th.text)
                }
                paint(false)
                setOnFocusChangeListener { _, f -> paint(f) }
                setOnClickListener { onClick() }
            }
            val bPrev = btn("⏮ السابق") { act(onPrev) }
            val bReplay = btn("🔄 إعادة") { act(onReplay) }
            val bNext = btn(nextLabel(left)) { act(onNext) }
            val row = LinearLayout(a).apply {
                orientation = LinearLayout.HORIZONTAL; layoutDirection = View.LAYOUT_DIRECTION_LTR; gravity = Gravity.CENTER
                setPadding(px(14), px(12), px(14), px(12))
                background = GradientDrawable().apply { cornerRadius = px(22).toFloat(); setColor((th.card and 0x00FFFFFF) or 0xE6000000.toInt()) }
                val m = px(6)
                if (hasPrev) addView(bPrev, LinearLayout.LayoutParams(-2, -2).apply { setMargins(m, 0, m, 0) })
                addView(bReplay, LinearLayout.LayoutParams(-2, -2).apply { setMargins(m, 0, m, 0) })
                if (hasNext) addView(bNext, LinearLayout.LayoutParams(-2, -2).apply { setMargins(m, 0, m, 0) })
            }
            // (v1617) صف النجوم فوق الأزرار: ضغطة = تقييم + إلغاء العدّاد التلقائي (النافذة بتفضل مفتوحة)
            var content: View = row
            if (onRate != null) {
                val starViews = ArrayList<TextView>()
                fun paintStars(n: Int) { starViews.forEachIndexed { i, tv -> tv.text = if (i < n) "★" else "☆"; tv.setTextColor(if (i < n) th.primary else th.muted) } }
                val starRow = LinearLayout(a).apply {
                    orientation = LinearLayout.HORIZONTAL; layoutDirection = View.LAYOUT_DIRECTION_LTR; gravity = Gravity.CENTER
                    setPadding(px(14), px(10), px(14), 0)
                    background = GradientDrawable().apply { cornerRadius = px(22).toFloat(); setColor((th.card and 0x00FFFFFF) or 0xE6000000.toInt()) }
                }
                for (i in 1..5) {
                    val tv = TextView(a).apply {
                        textSize = if (big) 30f else 26f; isFocusable = true; isClickable = true
                        setPadding(px(8), px(2), px(8), px(2))
                        setOnClickListener {
                            onRate(i); paintStars(i)
                            left = 0; try { tick?.let { h.removeCallbacks(it) } } catch (_: Throwable) {}; tick = null
                            try { bNext.text = nextLabel(0) } catch (_: Throwable) {}
                        }
                    }
                    starViews.add(tv)
                    starRow.addView(tv, LinearLayout.LayoutParams(-2, -2).apply { setMargins(px(3), 0, px(3), 0) })
                }
                paintStars(rate)
                content = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; addView(starRow); addView(row, LinearLayout.LayoutParams(-2, -2).apply { topMargin = px(8); gravity = Gravity.CENTER_HORIZONTAL }) }
            }
            val d = Dialog(a)
            JoyFx.hook(d.window)
            Glass.unify(d)   // (v2002)
            d.requestWindowFeature(Window.FEATURE_NO_TITLE)
            d.setContentView(content)
            d.window?.apply {
                setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                setLayout(-2, -2)
                setGravity(Gravity.CENTER)
                setDimAmount(0.35f)
            }
            d.setCancelable(true)
            d.setOnCancelListener { hide() }
            dlg = d
            d.show()
            bReplay.requestFocus()
            if (hasNext && left > 0) {
                val r = object : Runnable {
                    override fun run() {
                        left--
                        if (left <= 0) { act(onNext); return }
                        bNext.text = nextLabel(left)
                        h.postDelayed(this, 1000L)
                    }
                }
                tick = r
                h.postDelayed(r, 1000L)
            }
        } catch (e: Throwable) { LogStore.err("EndOverlay:show", e) }
    }

    private fun nextLabel(left: Int): String = if (left > 0) "⏭ التالي  ($left)" else "⏭ التالي"
}
