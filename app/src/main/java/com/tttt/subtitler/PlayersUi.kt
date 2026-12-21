package com.tttt.subtitler

import android.app.Activity
import android.view.View
import android.widget.LinearLayout

/**
 * (v2128 — مرحلة 10) شاشة «🎬 المشغّلات»: اختيار المشغّل الافتراضي + تخصيص مكان كل زرار من أزرار Joyboy لكل مشغّل.
 * (v2136) بقت أول قسم في الإعدادات (panel) وكمان بتتفتح من «المزيد» (show). مابتذكرش اسم أي مشغّل — بتقرا PlayerRegistry.all.
 */
class PlayersUi(private val act: Activity, private val ui: Ui, private val th: Theme) {
    private var editing: String = ""

    /** openTab: بيفتح قسم تاني من الإعدادات (null لما الشاشة مش جوه الإعدادات) */
    fun panel(openTab: ((String) -> Unit)? = null): View {
        val col = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
        fun render() {
            col.removeAllViews()
            val all = PlayerRegistry.all
            val cur = PlayerRegistry.chosen()
            editing = cur.id   // (v2141) اختيار واحد بس: المشغّل اللي بتختاره هو اللي بيشتغل وهو اللي بتتعدّل إعداداته تحته
            col.addView(ui.text("اختار المشغّل (يوتيوب · المتصفح · الملفات · التحميلات) — وإعداداته بتظهر تحته", 15f, th.text, true))
            for (p in all) {
                val on = p.id == cur.id
                col.addView(ui.button((if (on) "✅ " else "") + p.icon + " " + p.nameAr, on) {
                    try { Cfg.put("player_id", p.id) } catch (_: Throwable) {}
                    editing = p.id; render()
                }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(4) })
            }
            col.addView(ui.text("إعدادات: " + (all.firstOrNull { it.id == editing }?.nameAr ?: ""), 15f, th.text, true), LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(14) })
            val plug = all.firstOrNull { it.id == editing } ?: cur
            if (openTab != null) {
                col.addView(ui.button("🔤 شكل الترجمة وأنيميشنها — مشترك لكل المشغّلات ›") { openTab("look") }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(8) })
                plug.settingsTab?.let { t -> col.addView(ui.button(plug.icon + " إعدادات " + plug.nameAr + " ›") { openTab(t) }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(4) }) }
            }
            if (plug.settingsNote.isNotEmpty()) col.addView(ui.text(plug.settingsNote, 12f, th.muted), LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(4) })
            if (plug.gridLayout) {
                col.addView(ui.text("🧩 أماكن أزرار Joyboy في " + plug.nameAr, 15f, th.text, true), LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(12) })
                col.addView(JoyLayoutEditor(act, ui, th, plug.id).panel(), LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(6) })
                return
            }
            col.addView(ui.text("أماكن أزرار Joyboy في " + plug.nameAr + " (المشغّل الأساسي شكله ثابت حاليًا — التخصيص بيسري على المشغّلات اللي بتركّب الأزرار).", 12f, th.muted), LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(8); bottomMargin = ui.dp(6) })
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
        return col
    }

    fun show() {
        val d = ui.sheet(act, "🎬 المشغّلات", listOf<View>(panel()))
        d.show()
    }
}
