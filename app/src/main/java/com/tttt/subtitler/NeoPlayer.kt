package com.tttt.subtitler

import android.content.Context
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.view.View

/** (v2323) شكل قوايم وأزرار المشغّل في سمة «نيو» بس. القديم والتلفزيون بيرجّعوا الأصلي زي ما هو.
 *  الألوان غامقة ثابتة لأن اللوح فوق الفيديو والنص أبيض، والإضاءة بلون الثيم. */
object NeoPlayer {
    fun on(c: Context): Boolean = Design.isNeo() && !TvFocus.onCtx(c)

    private fun alpha(c: Int, a: Int) = (a shl 24) or (c and 0x00FFFFFF)

    /** لوح: معدني غامق وخط مضيء حواليه بتوهّج خفيف */
    fun panel(c: Context, old: Drawable): Drawable {
        if (!on(c)) return old
        val d = c.resources.displayMetrics.density
        val pri = Themes.current().primary
        val glow = GradientDrawable().apply { cornerRadius = 28 * d; setStroke((4 * d).toInt(), alpha(pri, 0x26)) }
        val body = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(0xF5211C19.toInt(), 0xF70B0A0A.toInt())).apply {
            cornerRadius = 26 * d; setStroke(maxOf(1, d.toInt()), alpha(pri, 0x99))
        }
        return android.graphics.drawable.LayerDrawable(arrayOf<Drawable>(glow, InsetDrawable(body, (2 * d).toInt())))
    }

    /** زرار: نفس لونه بس بتدرّج ولمعة من فوق */
    fun btn(c: Context, fill: Int, old: Drawable): Drawable {
        if (!on(c)) return old
        val d = c.resources.displayMetrics.density
        val a = fill ushr 24
        val top = if (a < 0x80) 0x40FFFFFF else alpha(JbUi.mix(fill, -1, 0.14f), a)
        val low = if (a < 0x80) 0x14FFFFFF else fill
        return GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(top, low)).apply {
            cornerRadius = 16 * d; setStroke(maxOf(1, d.toInt()), 0x3DFFFFFF)
        }
    }

    /** (v2329) صف أو شريحة في قوايم المشغّل: غامق ثابت (النص أبيض فوق الفيديو)، والمختار بإطار بلون الثيم */
    fun item(c: Context, on: Boolean, old: Drawable): Drawable {
        if (!on(c)) return old
        val d = c.resources.displayMetrics.density
        val pri = Themes.current().primary
        val top = if (on) alpha(pri, 0x4D) else 0x24FFFFFF
        val low = if (on) alpha(pri, 0x26) else 0x0DFFFFFF
        return GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(top, low)).apply {
            cornerRadius = 16 * d; setStroke(if (on) (2 * d).toInt() else maxOf(1, d.toInt()), if (on) pri else 0x2EFFFFFF)
        }
    }

    /** (v2325) شبكة كروت: صفوف بتملا العرض، والمختار منوّر */
    fun grid(c: Context, ui: Ui, th: Theme, cols: Int, items: List<Pair<String, Boolean>>, pick: (Int) -> Unit): android.widget.LinearLayout {
        val d = c.resources.displayMetrics.density
        val box = android.widget.LinearLayout(c).apply { orientation = android.widget.LinearLayout.VERTICAL; layoutDirection = I18n.pageDir }
        val cells = ArrayList<android.widget.TextView>()
        fun paint(k: Int, on: Boolean) {
            cells[k].background = JbUi.surface(th, 17 * d, d, on)
            cells[k].setTextColor(if (on) th.primary else th.text)
        }
        var row: android.widget.LinearLayout? = null
        items.forEachIndexed { k, it ->
            if (k % cols == 0) row = android.widget.LinearLayout(c).apply { layoutDirection = I18n.pageDir }.also { r -> box.addView(r, android.widget.LinearLayout.LayoutParams(-1, -2)) }
            val cell = ui.text(it.first, 15f, th.text, true).apply {
                gravity = android.view.Gravity.CENTER; minHeight = ui.dp(58); isFocusable = true
                setOnClickListener { cells.indices.forEach { n -> paint(n, n == k) }; pick(k) }
            }
            cells.add(cell); paint(k, it.second); Glass.pressable(cell)
            row?.addView(cell, android.widget.LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(ui.dp(4), ui.dp(4), ui.dp(4), ui.dp(4)) })
        }
        return box
    }

    /** دخول القايمة: تطلع بنطّة والبنود ورا بعض */
    fun enter(v: View) {
        if (!on(v.context)) return
        v.translationY = 60 * v.resources.displayMetrics.density
        v.post {
            v.animate().translationY(0f).setDuration(Skins.dur(380L)).setInterpolator(Motion.BOUNCE).start()
            JoyFx.cascade(v)
        }
    }

    /** (v2343) قايمة المشغّل من جوه: أقسام بعناوين، وكروت بأيقونة، والمختار منوّر.
     *  [groups] = اسم القسم وكلمات بتحدد بنوده؛ اللي مالوش قسم بيطلع الأول. بترجع false برّه «نيو» فيظهر الحوار القديم. */
    fun menu(a: android.app.Activity, ui: Ui, title: String, labels: List<String>, cols: Int = 2,
             groups: List<Pair<String, List<String>>> = emptyList(), pick: (Int) -> Unit): Boolean {
        if (!on(a)) return false
        val th = Themes.current()
        val d = a.resources.displayMetrics.density
        val col = android.widget.LinearLayout(a).apply { orientation = android.widget.LinearLayout.VERTICAL; layoutDirection = I18n.pageDir }
        var dlg: android.app.Dialog? = null
        fun groupOf(l: String) = groups.indexOfFirst { g -> g.second.any { k -> l.contains(k) } }
        val byGroup = labels.indices.groupBy { groupOf(labels[it]) }
        for (g in -1 until groups.size) {
            val list = byGroup[g] ?: continue
            if (g >= 0) col.addView(ui.text(groups[g].first, 13f, th.muted, true).apply { setPadding(ui.dp(8), ui.dp(12), ui.dp(8), ui.dp(2)) })
            for (chunk in list.chunked(cols)) {
                val row = android.widget.LinearLayout(a).apply { layoutDirection = I18n.pageDir }
                for (k in chunk) {
                    val on = labels[k].startsWith("✓ ")
                    val raw = labels[k].removePrefix("✓ ")
                    val cut = raw.indexOf(' ')
                    val icon = if (cut in 1..4 && !raw[0].isLetterOrDigit()) raw.substring(0, cut) else ""
                    val text = if (icon.isEmpty()) raw else raw.substring(cut + 1)
                    val tile = cols > 1 && icon.isNotEmpty()
                    val shown = android.text.SpannableString(if (tile) icon + "\n" + text else raw)
                    if (tile) shown.setSpan(android.text.style.RelativeSizeSpan(1.7f), 0, icon.length, 0)
                    val cell = ui.text("", 13.5f, if (on) th.primary else th.text, true).apply {
                        this.text = shown
                        gravity = if (cols > 1) android.view.Gravity.CENTER else android.view.Gravity.CENTER_VERTICAL
                        minHeight = ui.dp(if (tile) 84 else 56); isFocusable = true
                        setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(10))
                        background = JbUi.surface(th, 17 * d, d, on)
                        setOnClickListener { dlg?.dismiss(); pick(k) }
                    }
                    Glass.pressable(cell)
                    row.addView(cell, android.widget.LinearLayout.LayoutParams(0, -1, 1f).apply { setMargins(ui.dp(4), ui.dp(4), ui.dp(4), ui.dp(4)) })
                }
                col.addView(row, android.widget.LinearLayout.LayoutParams(-1, -2))
            }
        }
        dlg = ui.sheet(a, title, listOf<View>(col), true)
        dlg?.show()
        enter(col)
        return true
    }
}
