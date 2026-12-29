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
}
