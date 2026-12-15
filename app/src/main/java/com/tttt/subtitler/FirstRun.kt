package com.tttt.subtitler

import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView

/**
 * (v2009 — طلب علي) شاشة أول تشغيل: بتعرض اللي محتاج يتنزّل (ملفات كبيرة برّه الـAPK) وبتنزّلهم،
 * وكل بند بياخد ✓ لما يخلص و⏳ وهو بيتنزّل، والشاشة بتقفل لوحدها لما كلهم يخلصوا. بتظهر **مرة واحدة بس**
 * (لما يكون فيه حاجة ناقصة)، ولو المستخدم قفلها بتفضل الناقص يتنزّل في الخلفية والقرّاء بيشتغلوا بالنسخة المدمجة/الصغيرة.
 */
object FirstRun {
    private var dlg: Dialog? = null
    private val h = Handler(Looper.getMainLooper())

    fun maybeShow(a: Activity) {
        if (a.isFinishing || a.isDestroyed) return
        val c = a.applicationContext
        val miss = try { BigAssets.missing(c) + NativeLibs.ALL.filter { !NativeLibs.present(c, it) } } catch (_: Throwable) { return }
        if (miss.isEmpty()) return
        try { show(a) } catch (t: Throwable) { LogStore.err("FirstRun:show", t) }
    }

    private fun row(a: Activity, ui: Ui, th: Theme, name: String, mb: Int): Pair<LinearLayout, TextView> {
        val r = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, ui.dp(9), 0, ui.dp(9)) }
        val ic = ui.text("⏳", 16f, th.text).apply { minWidth = ui.dp(28) }
        val t = ui.text(name + "  ·  ~" + mb + " MB", 13f, th.text).apply { maxLines = 2 }
        r.addView(ic); r.addView(t, LinearLayout.LayoutParams(0, -2, 1f))
        return r to ic
    }

    private fun show(a: Activity) {
        val th = Themes.current(); val ui = Ui(a, th)
        val c = a.applicationContext
        val col = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(ui.dp(20), ui.dp(18), ui.dp(20), ui.dp(14))
            background = GradientDrawable().apply { setColor(th.bg); cornerRadius = ui.dp(18).toFloat() }
        }
        col.addView(ui.text("⬇ تجهيز أول تشغيل", 17f, th.text, true))
        col.addView(ui.text("الحاجات دي كانت جوه التطبيق وأخدت مساحة كبيرة — بقت تتنزّل مرة واحدة بس وبعدها بتفضل.", 12.5f, th.muted).apply { setPadding(0, ui.dp(6), 0, ui.dp(8)) })

        val rows = ArrayList<Pair<BigAssets.A, TextView>>()
        for (x in BigAssets.ALL) { val (r, ic) = row(a, ui, th, x.nameAr, x.mb); col.addView(r); rows.add(x to ic) }
        val nrows = ArrayList<Pair<NativeLibs.Lib, TextView>>()
        for (l in NativeLibs.ALL) { val (r, ic) = row(a, ui, th, l.nameAr, l.mb); col.addView(r); nrows.add(l to ic) }

        val pct = ui.text("", 12f, th.muted).apply { setPadding(0, ui.dp(6), 0, 0) }
        col.addView(pct)

        val d = Dialog(a, android.R.style.Theme_Translucent_NoTitleBar).apply {
            setCanceledOnTouchOutside(false)
            setContentView(col, ViewGroup.LayoutParams(-1, -2))
        }
        dlg = d
        try { d.show() } catch (_: Throwable) {}

        var done = false
        fun refresh() {
            if (done) return
            var okN = 0; var all = 0
            for ((x, ic) in rows) { all++; if (BigAssets.present(c, x)) { ic.text = "✓"; ic.setTextColor(0xFF4CD964.toInt()); okN++ } else ic.text = "⏳" }
            for ((l, ic) in nrows) { all++; if (NativeLibs.present(c, l)) { ic.text = "✓"; ic.setTextColor(0xFF4CD964.toInt()); okN++ } else ic.text = "⏳" }
            pct.text = "$okN / $all"
            if (okN >= all) { done = true; try { d.dismiss() } catch (_: Throwable) {}; try { Notice.show(a, "✅ كل حاجة جاهزة", 1800L) } catch (_: Throwable) {} }
        }
        refresh()
        BigAssets.downloadMissing(c, { refresh() }, { refresh() })
        // كلب أمان: تحديث كل 700ms لحد ما يخلص كله
        val tick = object : Runnable { override fun run() { refresh(); if (!done) h.postDelayed(this, 700L) } }
        h.postDelayed(tick, 700L)
    }
}
