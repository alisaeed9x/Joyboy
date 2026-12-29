package com.tttt.subtitler

import android.app.Dialog
import android.widget.ScrollView
import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout

/** (v1270) شاشة اختيار لغة مرتبة: قايمة صفوف بأسماء اللغات بلغتها الأصلية، المختار عليه ✓، وخيار تلقائي فوق. */
object LangPicker {
    /** current: كود اللغة أو "auto". onPick بيستلم الكود أو "auto". */
    fun show(a: Activity, title: String, current: String, cancelable: Boolean, appOnly: Boolean = false, onPick: (String) -> Unit) {
        if (!Design.isNeo()) return showClassic(a, title, current, cancelable, appOnly, onPick)
        val th = Themes.current(); val ui = Ui(a, th)
        val tv = TvFocus.onCtx(a)
        val dm = a.resources.displayMetrics
        val land = dm.widthPixels > dm.heightPixels
        val dlg = GDialog(a)
        dlg.sheet = !tv
        val root = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_LTR
            if (tv) { background = ui.box(th.surface, th.border, 18); setPadding(ui.dp(14), ui.dp(14), ui.dp(14), ui.dp(10)) }
            else { setPadding(ui.dp(14), 0, ui.dp(14), ui.dp(18)); background = JbUi.sheetBg(th, dm.density) }
        }
        if (!tv) {
            root.addView(JbUi.handle(a, th, root, cancelable) { dlg.cancel() }, LinearLayout.LayoutParams(-1, ui.dp(28)))
            if (!land) root.addView(JbHero(a, th, JbUi.fx(a), "🌐", th.primary), LinearLayout.LayoutParams(-1, ui.dp(94)))
        }
        root.addView(ui.text(title, 20f, th.text, true).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(6) })
        val list = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL }
        fun row(code: String, label: String, sub: String) {
            val on = code == current
            val r = LinearLayout(a).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(ui.dp(16), ui.dp(12), ui.dp(16), ui.dp(12)); minimumHeight = ui.dp(50); isClickable = true
                background = if (tv) ui.box(th.bg, if (on) th.primary else th.border, 12) else JbUi.surface(th, ui.dp(17).toFloat(), dm.density, on)
            }
            r.addView(ui.text(label, 16f, th.text, on).apply { gravity = Gravity.START }, LinearLayout.LayoutParams(0, -2, 1f))
            if (sub.isNotEmpty()) r.addView(ui.text(sub, 12f, th.muted), LinearLayout.LayoutParams(-2, -2).apply { marginEnd = ui.dp(10) })
            r.addView(ui.text(if (on) "✓" else "", 17f, th.primary, true), LinearLayout.LayoutParams(ui.dp(22), -2))
            r.setOnClickListener { try { dlg.dismiss() } catch (_: Throwable) {}; onPick(code) }
            list.addView(r, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(8) })
        }
        row("auto", "🌐 Auto", I18n.nameOf(I18n.systemCode()))
        for ((c, n) in I18n.LANGS.filter { !appOnly || it.first == "ar" || it.first == "en" }) row(c, n, c)
        val sv = MaxHeightScroll(a, (dm.heightPixels * (if (land) 0.45f else 0.5f)).toInt()).apply { addView(list, ViewGroup.LayoutParams(-1, -2)) }
        root.addView(sv, LinearLayout.LayoutParams(-1, -2))
        if (cancelable) root.addView(ui.button("✕") { try { dlg.dismiss() } catch (_: Throwable) {} }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(8) })
        dlg.setContentView(root)
        dlg.setCancelable(cancelable); dlg.setCanceledOnTouchOutside(cancelable)
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            if (tv) setLayout((dm.widthPixels * 0.9f).toInt().coerceAtMost(ui.dp(420)), -2)
            else { setLayout(if (land) minOf(dm.widthPixels, ui.dp(520)) else -1, -2); setGravity(Gravity.BOTTOM); setWindowAnimations(0) }
        }
        dlg.show()
    }

    /** صف واحد للإعدادات: بيوري اللغة الحالية ويفتح الشاشة عند الضغط. */
    fun settingRow(a: Activity, ui: Ui, title: String, current: () -> String, appOnly: Boolean = false, onPick: (String) -> Unit): View {
        fun label(): String { val c = current(); return if (c == "auto") "🌐 Auto · " + I18n.nameOf(I18n.systemCode()) else I18n.nameOf(c) }
        val b = ui.button(label() + "  ▾") { }
        b.setOnClickListener { show(a, title, current(), true, appOnly) { c -> onPick(c); try { b.text = label() + "  ▾" } catch (_: Throwable) {} } }
        return b
    }

    // ── الشكل القديم (قبل v2299) — ممنوع يتعدّل ──
    private fun showClassic(a: Activity, title: String, current: String, cancelable: Boolean, appOnly: Boolean = false, onPick: (String) -> Unit) {
        val th = Themes.current(); val ui = Ui(a, th)
        val dlg = Dialog(a)
        Glass.unify(dlg)   // (v2002)
        dlg.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        val root = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_LTR
            background = ui.box(th.surface, th.border, 18)
            setPadding(ui.dp(14), ui.dp(14), ui.dp(14), ui.dp(10))
        }
        root.addView(ui.text("🌐 " + title, 18f, th.text, true).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(10) })
        val list = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL }
        fun row(code: String, label: String, sub: String) {
            val on = code == current
            val r = LinearLayout(a).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(ui.dp(14), ui.dp(12), ui.dp(14), ui.dp(12))
                background = ui.box(if (on) th.primary else th.bg, if (on) th.primary else th.border, 12)
            }
            val fg = if (on) (if (th.isLight) Color.WHITE else Color.BLACK) else th.text
            val nm = ui.text(label, 16f, fg, on).apply { gravity = Gravity.START }
            r.addView(nm, LinearLayout.LayoutParams(0, -2, 1f))
            if (sub.isNotEmpty()) r.addView(ui.text(sub, 12f, if (on) fg else th.muted), LinearLayout.LayoutParams(-2, -2).apply { marginEnd = ui.dp(10) })
            r.addView(ui.text(if (on) "✓" else "", 17f, fg, true), LinearLayout.LayoutParams(ui.dp(22), -2))
            r.setOnClickListener { try { dlg.dismiss() } catch (_: Throwable) {}; onPick(code) }
            list.addView(r, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(6) })
        }
        row("auto", "🌐 Auto", I18n.nameOf(I18n.systemCode()))
        for ((c, n) in I18n.LANGS.filter { !appOnly || it.first == "ar" || it.first == "en" }) row(c, n, c)
        val sv = ScrollView(a).apply { addView(list, ViewGroup.LayoutParams(-1, -2)) }
        root.addView(sv, LinearLayout.LayoutParams(-1, 0, 1f))
        if (cancelable) root.addView(ui.button("✕") { try { dlg.dismiss() } catch (_: Throwable) {} }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(4) })
        Glass.restyle(root)   // (v2250)
        dlg.setContentView(root)
        dlg.setCancelable(cancelable)
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            val dm = a.resources.displayMetrics
            setLayout((dm.widthPixels * 0.9f).toInt().coerceAtMost(ui.dp(420)), (dm.heightPixels * 0.82f).toInt())
        }
        dlg.show()
    }
}
