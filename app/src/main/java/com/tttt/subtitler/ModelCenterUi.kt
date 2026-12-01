package com.tttt.subtitler

import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView

/**
 * (v1532) ⬇ مركز الموديلات (صفحة «المزيد»): كل موديل مسجّل في ModelDl بكارت — الاسم · الحجم · «بيناسب إيه» · الرخصة،
 * وشريط تقدّم + المحمّل/الإجمالي + السرعة + المتبقي. التنزيل بيكمّل من مكانه لو النت فصل، والحالة بتفضل بعد قفل التطبيق (الملف الناقص .part).
 * عام ومحايد: بيعرض اللي المحركات سجّلته، ومابيعرفش اسم أي محرك. ما اتجرّبش على جهاز.
 */
class ModelCenterUi(private val act: Activity, private val ui: Ui, private val th: Theme) {
    private val main = Handler(Looper.getMainLooper())
    private val painters = ArrayList<() -> Unit>()
    private var dlg: Dialog? = null
    private val listener: () -> Unit = { main.post { for (p in painters) try { p() } catch (_: Throwable) {} } }

    private fun lp(w: Int, h: Int, top: Int = 0) = LinearLayout.LayoutParams(w, h).apply { topMargin = ui.dp(top) }

    private fun card(e: ModelDl.Entry): View {
        val st = ModelDl.state(e.id)
        val box = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL; setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(10)); background = ui.box(th.surface, th.border, 14) }
        val title = ui.text(e.label + "  ·  ~" + e.approxMb + " ميجا", 14f, th.text, true)
        val note = ui.text(e.note, 12f, th.muted)
        val lic = ui.text("📜 " + e.license, 11f, th.muted)
        val bar = ProgressBar(act, null, android.R.attr.progressBarStyleHorizontal).apply { max = 1000; progress = 0 }
        val info = ui.text("", 12f, th.text)
        val btns = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
        box.addView(title); box.addView(note, lp(-2, -2, 2)); box.addView(lic, lp(-2, -2, 2)); box.addView(bar, lp(-1, ui.dp(8), 8)); box.addView(info, lp(-2, -2, 4)); box.addView(btns, lp(-1, -2, 6))
        fun paint() {
            btns.removeAllViews()
            val ready = ModelDl.ready(e) != null
            if (st.running) {
                val pct = if (st.total > 0) (st.done * 1000L / st.total).toInt() else 0
                bar.visibility = View.VISIBLE; bar.isIndeterminate = st.total <= 0; bar.progress = pct
                info.text = "⬇ " + ModelDl.fmtMb(st.done) + " من " + (if (st.total > 0) ModelDl.fmtMb(st.total) else "؟") + " (" + (pct / 10) + "٪)  ·  🚀 " + (if (st.bps > 0) ModelDl.fmtMb(st.bps) + "/ث" else "—") + "  ·  ⏳ متبقي " + ModelDl.fmtEta(st)
                btns.addView(ui.button("✖ إلغاء") { ModelDl.cancel(e.id) }, lp(-2, -2))
            } else if (ready) {
                bar.visibility = View.VISIBLE; bar.isIndeterminate = false; bar.progress = 1000
                info.text = "✅ منزّل · على الجهاز " + ModelDl.fmtMb(ModelDl.sizeOnDisk(e))
                btns.addView(ui.button("🗑 احذف") { ModelDl.delete(e) }, lp(-2, -2))
            } else {
                val have = ModelDl.sizeOnDisk(e)
                bar.visibility = if (have > 0) View.VISIBLE else View.GONE; bar.isIndeterminate = false
                bar.progress = if (have > 0) (have * 1000L / (e.approxMb * 1048576L).coerceAtLeast(1)).toInt().coerceIn(0, 990) else 0
                info.text = (if (st.error.isNotEmpty()) "⚠ " + st.error + " — اضغط تنزيل يكمّل من مكانه" else if (have > 0) "⏸ ناقص (" + ModelDl.fmtMb(have) + ") — يكمّل من مكانه" else "لسه منزّلش")
                btns.addView(ui.button(if (have > 0) "▶ كمّل التنزيل" else "⬇ نزّل") { ModelDl.start(e); paint() }, lp(-2, -2))
            }
        }
        painters.add { paint() }
        paint()
        return box
    }

    fun show() {
        val col = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
        col.addView(ui.text("الموديلات بتتحفظ على الجهاز وبتكمّل من مكانها لو النت فصل أو التطبيق اتقفل. بعد ما موديل ينزل، اختاره من إعدادات المحرك المناسب.", 12f, th.muted), lp(-1, -2))
        val all = ModelDl.all()
        if (all.isEmpty()) col.addView(ui.text("مفيش موديلات متاحة على الجهاز ده.", 13f, th.text), lp(-1, -2, 10))
        for ((grp, es) in all.groupBy { it.group }) {
            col.addView(ui.text(grp, 15f, th.primary, true), lp(-1, -2, 12))
            for (e in es) col.addView(card(e), lp(-1, -2, 6))
        }
        val sv = ScrollView(act).apply { isVerticalScrollBarEnabled = false; addView(col) }
        val content = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL; layoutParams = lp(-1, -1) }
        content.addView(sv, LinearLayout.LayoutParams(-1, 0, 1f))
        val d = ui.sheet(act, "⬇ مركز الموديلات", listOf<View>(content), fixedH = true)
        dlg = d
        ModelDl.addListener(listener)
        d.setOnDismissListener { ModelDl.removeListener(listener); painters.clear() }
        d.show()
    }
}
