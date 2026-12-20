package com.tttt.subtitler

import android.app.Activity
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/**
 * (v2117 — طلب علي) شاشة واحدة بدل اتنين: «📚 مكتبة الترجمات» (الترجمات: استكمال/إعادة/تعديل/مسح) و«🗂 سجل اللوجات» (الجلسات: ▶ شغّل بالترجمة دي).
 * بتبني محتوى الشاشتين مرة واحدة وتبدّل بينهم بتبويبين. startTab: 0 الترجمات · 1 الجلسات.
 */
class TrHubUi(private val act: Activity, private val ui: Ui, private val th: Theme) {
    fun show(startTab: Int = 0) {
        val tr = TrLibUi(act, ui, th)
        val lg = LogArchiveUi(act, ui, th)
        val trV = tr.content()
        val lgV = lg.content()
        val host = FrameLayout(act)
        host.addView(trV, FrameLayout.LayoutParams(-1, -1))
        host.addView(lgV, FrameLayout.LayoutParams(-1, -1))
        val tabs = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
        val tabViews = ArrayList<TextView>()
        fun pick(i: Int) {
            trV.visibility = if (i == 0) View.VISIBLE else View.GONE
            lgV.visibility = if (i == 1) View.VISIBLE else View.GONE
            for ((k, t) in tabViews.withIndex()) {
                val on = k == i
                t.background = ui.box(if (on) th.primary else th.card, if (on) th.primary else th.border, 14)
                t.setTextColor(if (on) 0xFFFFFFFF.toInt() else th.text)
            }
        }
        val labels = listOf("📚 الترجمات", "🗂 الجلسات")
        for ((k, l) in labels.withIndex()) {
            val t = ui.text(l, 14f, th.text, true).apply { gravity = Gravity.CENTER; isClickable = true; setPadding(ui.dp(8), ui.dp(10), ui.dp(8), ui.dp(10)) }
            Glass.pressable(t)
            t.setOnClickListener { pick(k) }
            tabViews.add(t)
            tabs.addView(t, LinearLayout.LayoutParams(0, -2, 1f).apply { if (k == 0) marginEnd = ui.dp(4) else marginStart = ui.dp(4) })
        }
        val root = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; layoutParams = LinearLayout.LayoutParams(-1, -1) }
        root.addView(tabs, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(6) })
        root.addView(host, LinearLayout.LayoutParams(-1, 0, 1f))
        pick(if (startTab == 1) 1 else 0)
        val d = ui.sheet(act, "📚 مكتبة الترجمات", listOf<View>(root), fixedH = true, onClose = { tr.stop() })
        tr.attach(d); lg.attach(d)
        d.show()
    }
}
