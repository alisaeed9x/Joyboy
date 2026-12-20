package com.tttt.subtitler

import android.app.Activity
import android.view.View
import android.widget.LinearLayout

/**
 * (v2128 — مرحلة 10) شاشة «🎬 المشغّلات» تحت «المزيد»: اختيار المشغّل الافتراضي + تخصيص مكان كل زرار من أزرار Joyboy لكل مشغّل.
 * مابتذكرش اسم أي مشغّل — بتقرا PlayerRegistry.all.
 */
class PlayersUi(private val act: Activity, private val ui: Ui, private val th: Theme) {
    private var editing: String = ""

    fun show() {
        val col = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
        fun render() {
            col.removeAllViews()
            val all = PlayerRegistry.all
            val cur = PlayerRegistry.chosen()
            if (editing.isEmpty() || all.none { it.id == editing }) editing = cur.id
            col.addView(ui.text("المشغّل الافتراضي", 15f, th.text, true))
            for (p in all) {
                val on = p.id == cur.id
                col.addView(ui.button((if (on) "✅ " else "") + p.icon + " " + p.nameAr, on) {
                    try { Cfg.put("player_id", p.id) } catch (_: Throwable) {}
                    editing = p.id; render()
                }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(4) })
            }
            col.addView(ui.text("أزرار Joyboy في: " + (all.firstOrNull { it.id == editing }?.nameAr ?: ""), 15f, th.text, true), LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(14) })
            if (all.size > 1) {
                val row = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL }
                for (p in all) row.addView(ui.button(p.icon + " " + p.nameAr, p.id == editing) { editing = p.id; render() }, LinearLayout.LayoutParams(0, -2, 1f))
                col.addView(row)
            }
            val plug = all.firstOrNull { it.id == editing } ?: cur
            col.addView(ui.text("المشغّل الأساسي شكله ثابت حاليًا — التخصيص بيسري على المشغّلات الجديدة اللي بتركّب الأزرار.", 12f, th.muted), LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(4); bottomMargin = ui.dp(6) })
            for (b in JoyKit.BUTTONS) {
                val s = JoyKit.slotOf(plug.id, b)
                col.addView(ui.button(b.icon + " " + b.label + " — " + PlayerSlots.label(s)) {
                    // بيلف على أماكن المشغّل ده ثم «مخفي»
                    val opts = plug.slots + PlayerSlots.HIDDEN
                    val next = opts[(opts.indexOf(s).let { if (it < 0) -1 else it } + 1) % opts.size]
                    JoyKit.setSlot(plug.id, b, next); render()
                }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(3) })
            }
            col.addView(ui.button("↩ رجّع الأماكن الافتراضية") { JoyKit.reset(plug.id); render() }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(10) })
        }
        render()
        val d = ui.sheet(act, "🎬 المشغّلات", listOf<View>(col))
        d.show()
    }
}
