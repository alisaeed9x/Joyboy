package com.tttt.subtitler

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout

/**
 * (v1780 — قرار علي) حفظ مفتاح في مسار (صوتي 🎧 / بصري 🖥) من غير تكرار بين المسارين.
 * لو المفتاح محطوط في المسار التاني: نافذة صغيرة في نص الشاشة «المفتاح محطوط في الوضع التاني، يتمسح من هناك؟» نعم/لأ.
 * نعم = بيتنقل · لأ = ما بيتحفظش. المحرك بيتعامل معاه من الواجهة العامة (keyLane/moveKey) من غير ما يتسمّى هنا.
 */
object LaneKeys {
    /** done(true) لو المفتاح اتحفظ في المسار المطلوب */
    fun save(act: Activity, plug: EnginePlug, k: String, toVisual: Boolean, done: (Boolean) -> Unit) {
        val lane = try { plug.keyLane(k) } catch (_: Throwable) { 0 }
        val here = if (toVisual) 2 else 1
        if (lane == here) { done(true); return }
        if (lane == 0) {
            val ok = try { if (toVisual) plug.moveKey(k, true) else plug.keys.add(k) || plug.keys.has(k) } catch (_: Throwable) { false }
            done(ok); return
        }
        ask(act, "المفتاح محطوط في الوضع التاني، يتمسح من هناك؟") { yes ->
            if (!yes) { done(false); return@ask }
            val ok = try { plug.moveKey(k, toVisual) } catch (_: Throwable) { false }
            done(ok)
        }
    }

    /** نافذة صغيرة في نص الشاشة: سؤال + نعم/لأ */
    fun ask(act: Activity, q: String, onAns: (Boolean) -> Unit) {
        try {
            val th = Themes.current(); val ui = Ui(act, th)
            val d = GDialog(act); d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
            var answered = false
            fun fin(v: Boolean) { if (answered) return; answered = true; try { d.dismiss() } catch (_: Throwable) {}; onAns(v) }
            val box = LinearLayout(act).apply {
                orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir
                setPadding(ui.dp(18), ui.dp(16), ui.dp(18), ui.dp(14)); background = ui.box(th.card, th.border, 20)
            }
            box.addView(ui.text(q, 15f, th.text, true).apply { gravity = Gravity.CENTER })
            val row = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
            fun pill(t: String, bg: Int, fg: Int, f: () -> Unit) = IconTextView(act).apply {
                text = t; textSize = 14f; setTextColor(fg); gravity = Gravity.CENTER; typeface = android.graphics.Typeface.DEFAULT_BOLD
                background = ui.box(bg, th.border, 12); setOnClickListener { f() }
            }
            row.addView(pill("نعم", th.primary, Color.BLACK) { fin(true) }, LinearLayout.LayoutParams(0, ui.dp(44), 1f).apply { setMargins(ui.dp(4), 0, ui.dp(4), 0) })
            row.addView(pill("لأ", th.surface, th.text) { fin(false) }, LinearLayout.LayoutParams(0, ui.dp(44), 1f).apply { setMargins(ui.dp(4), 0, ui.dp(4), 0) })
            box.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(14) })
            d.setOnCancelListener { fin(false) }
            d.setContentView(box)
            d.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            d.window?.setGravity(Gravity.CENTER)
            d.show()
            d.window?.setLayout((act.resources.displayMetrics.widthPixels * 0.82f).toInt().coerceAtMost(ui.dp(420)), android.view.WindowManager.LayoutParams.WRAP_CONTENT)
        } catch (e: Throwable) { LogStore.err("LaneKeys:ask", e); onAns(false) }
    }
}
