package com.tttt.subtitler

import android.view.View

/**
 * (v1902) حركة القوايم المنسدلة: القوايم اللي بتفتح بـPopupMenu كانت بتظهر فجأة.
 * أندرويد مش بيدي الـView بتاع القايمة بشكل عام، فبنوصله بالانعكاس (best effort):
 * لو الطريقة اتغيّرت في إصدار أندرويد، القايمة بتفتح عادي زي الأول — بس من غير حركة.
 * كل حاجة في try/catch، ومفيش أي مسار بيقدر يفشّل الفتح نفسه.
 */
object MenuFx {

    /** (v2250) القايمة بشكل زجاج الشيتات. التلفزيون فاضل على قايمة النظام عشان الريموت */
    fun show(m: android.widget.PopupMenu, anchor: View) {
        try {
            if (!TvFocus.onCtx(anchor.context) && glass(m.menu, anchor)) return
        } catch (_: Throwable) {}
        show(m)
    }

    private fun glass(menu: android.view.Menu, anchor: View): Boolean {
        if (!anchor.isAttachedToWindow || menu.size() == 0) return false
        val ctx = anchor.context
        val th = Glass.theme(); val ui = Ui(ctx, th); val dm = ctx.resources.displayMetrics
        val col = android.widget.LinearLayout(ctx).apply {
            orientation = android.widget.LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir
            setPadding(ui.dp(6), ui.dp(6), ui.dp(6), ui.dp(6))
        }
        val scroll = android.widget.ScrollView(ctx).apply {
            isVerticalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER; addView(col)
            val r = ui.dp(22).toFloat()
            background = GlassPanel(FloatArray(8) { r }, false, dm.density); clipToOutline = true
        }
        val pw = android.widget.PopupWindow(ctx)
        fun row(t: String, on: Boolean, f: () -> Unit) {
            val tv = ui.text(t, 14.5f, android.graphics.Color.WHITE, on).apply {
                setPadding(ui.dp(14), ui.dp(11), ui.dp(14), ui.dp(11))
                background = if (on) GlassPanel.accent(th, ui.dp(18).toFloat(), dm.density) else GlassPanel.cell(ui.dp(18).toFloat(), dm.density)
                setOnClickListener { f() }
            }
            Glass.pressable(tv)
            col.addView(tv, android.widget.LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, ui.dp(2), 0, ui.dp(2)) })
        }
        fun fill(mn: android.view.Menu, back: (() -> Unit)?) {
            col.removeAllViews()
            if (back != null) row("↩ رجوع", false, back)
            for (i in 0 until mn.size()) {
                val it = mn.getItem(i)
                if (!it.isVisible || !it.isEnabled) continue
                val sub = it.subMenu
                val t = it.title?.toString() ?: ""
                if (sub != null) row("$t ‹", false) { fill(sub, { fill(mn, back) }) }
                else row(t, t.startsWith("✓")) { pw.dismiss(); mn.performIdentifierAction(it.itemId, 0) }
            }
        }
        fill(menu, null)
        val maxW = minOf(dm.widthPixels - ui.dp(24), ui.dp(300))
        col.measure(View.MeasureSpec.makeMeasureSpec(maxW, View.MeasureSpec.AT_MOST), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        val w = col.measuredWidth.coerceIn(minOf(ui.dp(200), maxW), maxW)
        val loc = IntArray(2); anchor.getLocationOnScreen(loc)
        val up = loc[1] > dm.heightPixels / 2
        val avail = (if (up) loc[1] - ui.dp(16) else dm.heightPixels - loc[1] - anchor.height - ui.dp(16)).coerceAtLeast(ui.dp(160))
        // القايمة اللي ليها قوايم فرعية ارتفاعها بيتغيّر، فبتاخد المساحة المتاحة
        var hasSub = false
        for (i in 0 until menu.size()) if (menu.getItem(i).hasSubMenu()) hasSub = true
        val h = if (hasSub) minOf(avail, ui.dp(360)) else minOf(col.measuredHeight, avail)
        var x = 0
        if (loc[0] + w > dm.widthPixels - ui.dp(8)) x = dm.widthPixels - ui.dp(8) - (loc[0] + w)
        if (loc[0] + x < ui.dp(8)) x = ui.dp(8) - loc[0]
        pw.contentView = scroll; pw.width = w; pw.height = h; pw.isFocusable = true; pw.isOutsideTouchable = true
        pw.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(0))
        pw.showAsDropDown(anchor, x, if (up) -(anchor.height + h + ui.dp(4)) else ui.dp(4), android.view.Gravity.TOP or android.view.Gravity.LEFT)
        try { Motion.popIn(scroll, up) } catch (_: Throwable) {}
        return true
    }

    fun show(m: android.widget.PopupMenu) {
        try { m.show() } catch (_: Throwable) { return }
        animate(m)
    }

    fun show(m: androidx.appcompat.widget.PopupMenu) {
        try { m.show() } catch (_: Throwable) { return }
        animate(m)
    }

    private fun animate(menu: Any) {
        try {
            val helper = field(menu, "mPopup") ?: return
            val popup = call(helper, "getPopup") ?: helper
            val lv = (call(popup, "getListView") as? View) ?: (call(popup, "getMenuView") as? View) ?: return
            lv.post { try { Motion.popIn(lv, true) } catch (_: Throwable) {} }
        } catch (_: Throwable) {}
    }

    private fun field(o: Any, name: String): Any? = try {
        val f = o.javaClass.getDeclaredField(name)
        f.isAccessible = true
        f.get(o)
    } catch (_: Throwable) { null }

    private fun call(o: Any, name: String): Any? = try {
        val m = o.javaClass.getMethod(name)
        m.isAccessible = true
        m.invoke(o)
    } catch (_: Throwable) { null }
}
