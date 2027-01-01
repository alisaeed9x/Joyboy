package com.tttt.subtitler

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout

/**
 * (v1780 — قرار علي) أي حاجة مش منزّلة (حزمة ML Kit، موديل محرك على الجهاز…): نافذة صغيرة في نص الشاشة
 * «مش متنزّلة» + زرار تنزيل بينزّل عبر مركز التحميلات (v2007 م5) والتقدم بيظهر هنا برضه (من غير ما يروح مركز الموديلات) + دايرة % جنبه بتختفي لما يخلص. لو فشل بيظهر إنه فشل.
 * عامة: ما بتسمّيش أي محرك — كل محرك بيدّيها عناصره (جاهزة؟ · ابدأ).
 */
object InPlaceDl {
    private val h = Handler(Looper.getMainLooper())
    class Item(val id: String, val ready: () -> Boolean, val start: () -> Unit) { @Volatile var err = ""; @Volatile var started = false }

    fun ask(act: Activity, name: String, items: List<Item>, onReady: () -> Unit) {
        if (items.all { it.ready() }) { onReady(); return }
        try {
            val th = Themes.current(); val ui = Ui(act, th)
            val d = GDialog(act); d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
            val box = LinearLayout(act).apply {
                orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir
                setPadding(ui.dp(18), ui.dp(16), ui.dp(18), ui.dp(14)); background = ui.box(th.card, th.border, 20)
            }
            val title = ui.text("$name مش متنزّلة", 15f, th.text, true).apply { gravity = Gravity.CENTER }
            box.addView(title)
            val row = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; gravity = Gravity.CENTER_VERTICAL }
            val btn = IconTextView(act).apply {
                text = "⬇ نزّل"; textSize = 14f; setTextColor(Color.BLACK); gravity = Gravity.CENTER; typeface = android.graphics.Typeface.DEFAULT_BOLD
                background = ui.box(th.primary, th.border, 12)
            }
            val ring = TrRing(act, th.primary, th.border).apply { visibility = View.GONE }
            row.addView(btn, LinearLayout.LayoutParams(0, ui.dp(46), 1f))
            row.addView(ring, LinearLayout.LayoutParams(ui.dp(46), ui.dp(46)).apply { marginStart = ui.dp(10) })
            box.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(14) })
            var running = false; var closed = false
            lateinit var tick: Runnable
            fun finishOk() { closed = true; try { d.dismiss() } catch (_: Throwable) {}; onReady() }
            tick = Runnable {
                if (closed) return@Runnable
                try {
                    val missing = items.filter { !it.ready() }
                    if (missing.isEmpty()) { finishOk(); return@Runnable }
                    val cur = missing.first()
                    val st = ModelDl.state(cur.id)
                    if (!cur.started) { cur.started = true; try { cur.start() } catch (e: Throwable) { cur.err = e.message ?: "فشل" } }
                    val er = cur.err.ifBlank { if (!st.running && st.error.isNotBlank() && cur.started) st.error else "" }
                    if (er.isNotBlank()) {
                        running = false; ring.visibility = View.GONE
                        title.text = "$name — فشل التنزيل"; btn.text = "⬇ جرّب تاني"
                        missing.forEach { it.started = false; it.err = "" }
                        LogStore.add("⚠ تنزيل في المكان فشل ($name): " + er.take(80))
                        return@Runnable
                    }
                    val tot = missing.sumOf { ModelDl.state(it.id).total.coerceAtLeast(1L) }
                    val dn = missing.sumOf { ModelDl.state(it.id).done }
                    ring.pct = if (tot > 1L) (dn * 100L / tot).toInt() else 0
                    ring.invalidate()
                } catch (e: Throwable) { LogStore.err("InPlaceDl:tick", e) }
                h.postDelayed(tick, 400L)
            }
            btn.setOnClickListener {
                if (running) return@setOnClickListener
                running = true; title.text = "$name بتتنزّل… (تلاقيها في مركز التحميلات)"; ring.pct = 0; ring.visibility = View.VISIBLE
                items.forEach { it.started = false; it.err = "" }
                h.removeCallbacks(tick); h.post(tick)
            }
            d.setOnDismissListener { closed = true; h.removeCallbacks(tick) }
            d.setContentView(box)
            d.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            d.window?.setGravity(Gravity.CENTER)
            d.show()
            d.window?.setLayout((act.resources.displayMetrics.widthPixels * 0.82f).toInt().coerceAtMost(ui.dp(420)), android.view.WindowManager.LayoutParams.WRAP_CONTENT)
        } catch (e: Throwable) { LogStore.err("InPlaceDl:ask", e) }
    }

    /** عنصر لموديل من ModelDl بالمعرّف */
    fun modelItem(id: String): Item = Item(id, { ModelDl.isReady(id) }, { ModelDl.byId(id)?.let { e -> if (!ModelDl.state(id).running) ModelDl.start(e) } })
}
