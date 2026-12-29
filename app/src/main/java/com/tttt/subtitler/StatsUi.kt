package com.tttt.subtitler

import android.widget.ScrollView
import android.widget.TextView
import android.app.Activity
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import java.util.Locale

/** صفحة إحصائية الاستهلاك (v2318): فترة بتختارها + رسم آخر 7 أيام + كل مفتاح + الكوتة */
class StatsUi(private val act: Activity, private val ui: Ui, private val th: Theme) {
    private val den = act.resources.displayMetrics.density
    private fun lp(w: Int, h: Int, top: Int = 8) = LinearLayout.LayoutParams(w, h).apply { topMargin = ui.dp(top) }
    private fun head(t: String) = ui.text(t, 13f, th.muted, true).apply { setPadding(0, ui.dp(8), 0, 0) }
    private fun card() = LinearLayout(act).apply {
        orientation = LinearLayout.VERTICAL; layoutDirection = I18n.pageDir
        background = JbUi.surface(th, 18 * den, den); setPadding(ui.dp(12), ui.dp(12), ui.dp(12), ui.dp(12))
    }
    private fun button(t: String, color: Int) = ui.text(t, 14f, color, true).apply {
        gravity = Gravity.CENTER; isClickable = true; isFocusable = true; background = JbUi.surface(th, 16 * den, den)
    }

    fun show() {
        if (!Design.isNeo()) return showClassic()
        val col = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = I18n.pageDir; setPadding(ui.dp(14), 0, ui.dp(14), ui.dp(18)) }
        val periods = listOf(Stats.range(1), Stats.range(7), Stats.range(30))
        val d1 = periods[0]; val d7 = periods[1]
        col.addView(ui.text("إحصائية الاستهلاك", 20f, th.text, true))

        val seg = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = I18n.pageDir }
        col.addView(seg, lp(-1, -2, 10))
        val minBig = ui.text("", 24f, th.text, true).apply { gravity = Gravity.CENTER }
        val reqBig = ui.text("", 24f, th.text, true).apply { gravity = Gravity.CENTER }
        val big = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = I18n.pageDir }
        listOf(minBig to "دقيقة اترجمت", reqBig to "طلب").forEachIndexed { i, (v, label) ->
            val k = card()
            k.addView(v, LinearLayout.LayoutParams(-1, -2))
            k.addView(ui.text(label, 11f, th.muted).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(-1, -2))
            big.addView(k, LinearLayout.LayoutParams(0, -2, 1f).apply { if (i == 1) marginStart = ui.dp(8) })
        }
        col.addView(big, lp(-1, -2))
        val tabs = ArrayList<android.widget.TextView>()
        fun pick(p: Int) {
            tabs.forEachIndexed { i, t ->
                val on = i == p
                t.setTextColor(if (on) JbUi.onFill(th.primary) else th.text)
                t.background = if (on) GradientDrawable().apply { setColor(th.primary); cornerRadius = 14 * den } else JbUi.surface(th, 14 * den, den)
            }
            minBig.text = String.format(Locale.US, "%.1f", periods[p].sec / 60.0)
            reqBig.text = "${periods[p].req}"
        }
        listOf("النهارده", "7 أيام", "30 يوم").forEachIndexed { i, label ->
            val t = ui.text(label, 13f, th.text, true).apply { gravity = Gravity.CENTER; isClickable = true; isFocusable = true; setOnClickListener { pick(i) } }
            tabs.add(t)
            seg.addView(t, LinearLayout.LayoutParams(0, ui.dp(42), 1f).apply { marginStart = ui.dp(2); marginEnd = ui.dp(2) })
        }
        pick(1)

        col.addView(head("دقايق كل يوم، آخر 7 أيام"))
        col.addView(Bars(act, th, Stats.daily(7), JbUi.fx(act)), lp(-1, ui.dp(176)))

        col.addView(head("الطلبات لكل مفتاح"))
        val (rTr, rRf, rRs) = EngineRegistry.current().keys.roles()
        val all = (rTr.map { it to "ترجمة" } + rRf.map { it to "تنقيح" } + rRs.map { it to "احتياطي" })
        if (all.isEmpty()) col.addView(card().apply { addView(ui.text("مفيش مفاتيح متسجلة.", 13f, th.muted)) }, lp(-1, -2))
        all.forEach { (k, role) ->
            val c = card()
            c.addView(ui.text("…${k.takeLast(4)}  ($role)", 14f, th.text, true))
            c.addView(ui.text("النهارده: ${d1.keys[k.takeLast(4)] ?: 0}   |   آخر 7 أيام: ${d7.keys[k.takeLast(4)] ?: 0}", 12f, th.muted))
            col.addView(c, lp(-1, -2))
        }

        col.addView(head("الكوتة اليومية (تقريبي، بتتصفّر 00:00 بتوقيت المحيط الهادي)"))
        val nKeys = maxOf(1, all.size)
        EngineRegistry.current().quotaRows(d1.models.keys).forEach { q ->
            val used = q.used; val total = q.perKey * nKeys
            val c = card()
            c.addView(ui.text(q.model, 13f, th.text, true))
            c.addView(ui.text("اتستخدم $used من $total  ·  فاضل حوالي ${maxOf(0, total - used)}", 12f, th.muted))
            val f = (used.toFloat() / maxOf(1, total)).coerceIn(0f, 1f)
            val bar = LinearLayout(act).apply { layoutDirection = View.LAYOUT_DIRECTION_LTR; background = ui.box(th.border, android.graphics.Color.TRANSPARENT, 3); clipToOutline = true }
            bar.addView(View(act).apply { setBackgroundColor(th.primary) }, LinearLayout.LayoutParams(0, -1, f))
            bar.addView(View(act), LinearLayout.LayoutParams(0, -1, 1f - f))
            c.addView(bar, lp(-1, ui.dp(6)))
            col.addView(c, lp(-1, -2))
        }

        val reset = button("تصفير الإحصائيات", 0xFFE0786A.toInt())
        col.addView(reset, lp(-1, ui.dp(50), 14))
        val close = button("إغلاق", th.text)
        col.addView(close, lp(-1, ui.dp(50)))
        val dlg = JbSheet.show(act, col)
        reset.setOnClickListener { sureAsk(act, "تصفّر كل الإحصائيات؟", "صفّر") { Stats.reset(); dlg.dismiss(); Notice.show(act, "اتصفّرت", 2300L) } }
        close.setOnClickListener { dlg.dismiss() }
    }

    /** أعمدة معدنية بانعكاس، والنهارده بتوهّج */
    private class Bars(a: Activity, private val th: Theme, private val days: List<Pair<String, Double>>, private val fx: Boolean) : View(a) {
        private val d = a.resources.displayMetrics.density
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private val r = RectF()
        private val max = (days.maxOfOrNull { it.second } ?: 0.0).coerceAtLeast(1.0)
        private var metal: Shader? = null

        override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
            metal = LinearGradient(0f, 0f, 0f, h.toFloat(), JbUi.mix(th.primary, th.text, 0.5f), th.primary, Shader.TileMode.CLAMP)
        }

        override fun onDraw(cv: Canvas) {
            if (days.isEmpty()) return
            val slot = width.toFloat() / days.size
            val floor = height - 46 * d
            val top = 18 * d
            p.textAlign = Paint.Align.CENTER
            days.forEachIndexed { i, (name, m) ->
                val x = slot * i + slot / 2f
                val h = ((m / max).toFloat().coerceIn(0f, 1f) * (floor - top)).coerceAtLeast(3 * d)
                r.set(x - slot * 0.34f, floor - h, x + slot * 0.34f, floor)
                if (fx && i == days.size - 1) {
                    p.shader = null; p.color = JbUi.alpha(th.primary, 0.22f)
                    r.inset(-4 * d, -4 * d); cv.drawRoundRect(r, 10 * d, 10 * d, p); r.inset(4 * d, 4 * d)
                }
                p.color = th.primary; p.shader = metal
                cv.drawRoundRect(r, 7 * d, 7 * d, p)
                p.shader = null
                if (fx) {
                    p.color = JbUi.alpha(th.primary, 0.14f)
                    r.set(r.left, floor + 2 * d, r.right, floor + 2 * d + minOf(h * 0.25f, 18 * d))
                    cv.drawRoundRect(r, 4 * d, 4 * d, p)
                }
                p.color = th.text; p.textSize = 10 * d
                cv.drawText(String.format(Locale.US, "%.1f", m), x, floor - h - 5 * d, p)
                p.color = th.muted
                cv.drawText(name, x, height - 8 * d, p)
            }
        }
    }

    // ── الشكل القديم (قبل v2299) — ممنوع يتعدّل ──
    private fun showClassic() {
        val col = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
        val d1 = Stats.range(1); val d7 = Stats.range(7); val d30 = Stats.range(30)
        col.addView(headClassic("⏱ اللي اترجم"))
        col.addView(lineClassic("النهارده: ${minsClassic(d1.sec)}   ·   آخر 7 أيام: ${minsClassic(d7.sec)}   ·   آخر 30 يوم: ${minsClassic(d30.sec)}"))
        col.addView(headClassic("📡 عدد الطلبات"))
        col.addView(lineClassic("النهارده: ${d1.req}   ·   آخر 7 أيام: ${d7.req}   ·   آخر 30 يوم: ${d30.req}"))

        // رسم آخر 7 أيام
        col.addView(headClassic("📈 دقائق كل يوم (آخر 7 أيام)"))
        val days = Stats.daily(7); val mx = (days.maxOfOrNull { it.second } ?: 0.0).coerceAtLeast(1.0)
        for ((name, m) in days) {
            val fill = View(act).apply { setBackgroundColor(th.primary) }; val rest = View(act)
            val bar = LinearLayout(act).apply { layoutDirection = View.LAYOUT_DIRECTION_LTR; background = ui.box(th.border, android.graphics.Color.TRANSPARENT, 3); clipToOutline = true
                addView(fill, LinearLayout.LayoutParams(0, -1, (m / mx).toFloat().coerceIn(0f, 1f) * 100f)); addView(rest, LinearLayout.LayoutParams(0, -1, (1f - (m / mx).toFloat().coerceIn(0f, 1f)) * 100f)) }
            val row = LinearLayout(act).apply { layoutDirection = View.LAYOUT_DIRECTION_LTR; gravity = Gravity.CENTER_VERTICAL
                addView(ui.text(name, 11f, th.muted), LinearLayout.LayoutParams(ui.dp(48), -2))
                addView(bar, LinearLayout.LayoutParams(0, ui.dp(10), 1f))
                addView(ui.text(String.format(Locale.US, "%.1f", m), 11f, th.text).apply { gravity = Gravity.END }, LinearLayout.LayoutParams(ui.dp(46), -2)) }
            col.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(3) })
        }

        // كل مفتاح
        col.addView(headClassic("🔑 الطلبات لكل مفتاح (النهارده · آخر 7 أيام)"))
        val (rTr, rRf, rRs) = EngineRegistry.current().keys.roles()
        val all = (rTr.map { it to "ترجمة" } + rRf.map { it to "تنقيح" } + rRs.map { it to "احتياطي" })
        if (all.isEmpty()) col.addView(lineClassic("مفيش مفاتيح متسجلة."))
        all.forEach { (k, role) -> col.addView(lineClassic("…${k.takeLast(4)}  ($role):  ${d1.keys[k.takeLast(4)] ?: 0}  ·  ${d7.keys[k.takeLast(4)] ?: 0}")) }

        // الكوتة
        col.addView(headClassic("📊 الكوتة اليومية (تقريبي، بتتصفّر 00:00 بتوقيت المحيط الهادي)"))
        val nKeys = maxOf(1, all.size)
        EngineRegistry.current().quotaRows(d1.models.keys).forEach { q ->
            val used = q.used; val total = q.perKey * nKeys
            col.addView(lineClassic("${q.model}:  اتستخدم $used من $total  ·  فاضل حوالي ${maxOf(0, total - used)}"))
        }
        col.addView(ui.noHint().apply { setPadding(0, ui.dp(6), 0, 0) })
        col.addView(ui.button("🗑 تصفير الإحصائيات") { sureAsk(act, "تصفّر كل الإحصائيات؟", "صفّر") { Stats.reset(); Notice.show(act, ("اتصفّرت").toString(), 2300L) } }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(14) })
        ui.sheet(act, "📊 إحصائية الاستهلاك", listOf<View>(col)).show()
    }

    private fun headClassic(t: String) = ui.text(t, 13f, th.primary, true).apply { setPadding(0, ui.dp(14), 0, ui.dp(4)) }

    private fun minsClassic(sec: Double) = String.format(Locale.US, "%.1f د", sec / 60.0)

    private fun lineClassic(t: String) = ui.text(t, 13f, th.text).apply { setPadding(0, ui.dp(2), 0, ui.dp(2)) }
}
