package com.tttt.subtitler

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import java.security.MessageDigest

/**
 * (v2113 — طلب علي) 🔢 شاشة منبثقة فيها نمباد بتظهر لما تدوس 5 دوسات على «المتصفح» في أقل من 3 ثواني.
 * أول مرة: بتكتب الرقم اللي عايزه وبيتحفظ (هاش بس، في ملف إعدادات خاص، بيفضل بعد تحديث التطبيق). بعد كده الرقم الصح = استرجاع آخر جلسة قبل الأحمر
 * (نفس مسار الدوسة المطوّلة، من غير بصمة). تغيير الرقم: زرار «غيّر الرقم» جوه الشاشة (بيطلب الرقم القديم الأول).
 * مش بيتمسح بالأحمر (مش أثر فيديو). الشاشة FLAG_SECURE عشان ما تتصوّرش.
 */
object VaultPin {
    private const val PREF = "pv_pin"
    private const val MIN = 4
    private const val MAX = 8

    private fun sp(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE)
    private fun hash(pin: String): String = try {
        MessageDigest.getInstance("SHA-256").digest(("joyboy-pv|" + pin).toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    } catch (_: Throwable) { pin }

    fun isSet(ctx: Context): Boolean = try { !sp(ctx).getString("h", "").isNullOrEmpty() } catch (_: Throwable) { false }
    private fun check(ctx: Context, pin: String): Boolean = try { sp(ctx).getString("h", "") == hash(pin) } catch (_: Throwable) { false }
    private fun save(ctx: Context, pin: String) { try { sp(ctx).edit().putString("h", hash(pin)).putInt("len", pin.length).apply() } catch (e: Throwable) { LogStore.err("vaultpin:save", e) } }
    private fun savedLen(ctx: Context): Int = try { sp(ctx).getInt("len", 0) } catch (_: Throwable) { 0 }

    private const val ENTER = 0
    private const val SET_FIRST = 1
    private const val CHANGE_OLD = 2
    private const val CHANGE_NEW = 3

    /** يفتح النمباد. onOk بيتنادى لما الرقم يتأكد (أو يتحفظ أول مرة). */
    fun open(act: Activity, onOk: () -> Unit) = open(act, null, onOk)

    /** (v2133 — طلب علي) ignore = مستطيل (زرار المتصفح): الدوس عليه والنمباد مفتوح مايقفلش الشاشة. أي دوسة تانية برّه الشاشة بتقفلها. */
    fun open(act: Activity, ignore: android.graphics.Rect?, onOk: () -> Unit) {
        try {
            val th = Themes.current()
            val ui = Ui(act, th)
            val d = object : Dialog(act) {
                override fun onTouchEvent(event: android.view.MotionEvent): Boolean {
                    try {
                        val r = ignore
                        val a = event.actionMasked
                        if (r != null && (a == android.view.MotionEvent.ACTION_DOWN || a == android.view.MotionEvent.ACTION_OUTSIDE)) {
                            val loc = IntArray(2); window?.decorView?.getLocationOnScreen(loc)
                            if (r.contains((event.x + loc[0]).toInt(), (event.y + loc[1]).toInt()) || r.contains(event.rawX.toInt(), event.rawY.toInt())) return true
                        }
                    } catch (_: Throwable) {}
                    return super.onTouchEvent(event)
                }
            }
            Glass.unify(d)
            d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
            var mode = if (isSet(act)) ENTER else SET_FIRST
            var fails = 0
            val buf = StringBuilder()
            val tv = TvFocus.onCtx(act) || !Design.isNeo()   // القديم: نفس مسار التلفزيون البسيط
            val dm = act.resources.displayMetrics
            val land = dm.widthPixels > dm.heightPixels
            val openedAt = android.os.SystemClock.uptimeMillis()

            val box = LinearLayout(act).apply {
                orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; gravity = Gravity.CENTER_HORIZONTAL
                setPadding(ui.dp(16), ui.dp(14), ui.dp(16), ui.dp(16))
                background = GradientDrawable().apply { setColor(th.surface); cornerRadius = ui.dp(24).toFloat(); setStroke(ui.dp(1), th.border) }
                if (!tv) { setPadding(ui.dp(14), 0, ui.dp(14), ui.dp(18)); background = JbUi.sheetBg(th, dm.density) }
            }
            var hero: JbHero? = null
            if (!tv) {
                box.addView(JbUi.handle(act, th, box, true) { d.dismiss() }, LinearLayout.LayoutParams(-1, ui.dp(28)))
                if (!land) JbHero(act, th, JbUi.fx(act), "🔒", th.primary).also { hero = it; box.addView(it, LinearLayout.LayoutParams(-1, ui.dp(94))) }
            }
            val head = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
            val title = ui.text("", if (tv) 16f else 20f, th.text, true).apply { if (!tv) gravity = Gravity.CENTER }
            head.addView(title, LinearLayout.LayoutParams(0, -2, 1f))
            val x = ui.text("✕", 18f, th.muted, true).apply { setPadding(ui.dp(12), ui.dp(4), ui.dp(4), ui.dp(4)); isClickable = true }
            Glass.pressable(x); x.setOnClickListener { d.dismiss() }
            if (tv) head.addView(x, LinearLayout.LayoutParams(-2, -2))
            box.addView(head, LinearLayout.LayoutParams(-1, -2))

            val dots = ui.text("", 26f, th.text, true).apply { gravity = Gravity.CENTER; letterSpacing = 0.2f }
            box.addView(dots, LinearLayout.LayoutParams(-1, ui.dp(48)).apply { topMargin = ui.dp(6) })
            val msg = ui.text("", 12f, th.muted, false).apply { gravity = Gravity.CENTER; minHeight = ui.dp(18) }
            box.addView(msg, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(8) })

            val change = ui.text("🔁 غيّر الرقم", 12.5f, th.primary, true).apply { setPadding(ui.dp(10), ui.dp(8), ui.dp(10), ui.dp(4)); isClickable = true; gravity = Gravity.CENTER }
            Glass.pressable(change)

            fun refresh() {
                title.text = when (mode) {
                    SET_FIRST -> "🔢 اكتب رقمك السري"
                    CHANGE_OLD -> "🔁 الرقم الحالي"
                    CHANGE_NEW -> "🔁 الرقم الجديد"
                    else -> "🔢 الرقم السري"
                }
                val saved = if (mode == ENTER || mode == CHANGE_OLD) savedLen(act) else 0
                val slots = maxOf(if (saved in MIN..MAX) saved else MIN, buf.length)
                dots.text = "●".repeat(buf.length) + "○".repeat(slots - buf.length)
                change.visibility = if (mode == ENTER) View.VISIBLE else View.GONE
            }
            fun say(t: String) { msg.text = t; msg.setTextColor(th.muted); hero?.tint(th.primary) }
            fun bad() { try { Haptic.tap(dots, true) } catch (_: Throwable) {}; buf.setLength(0); say("الرقم غلط"); msg.setTextColor(th.danger); hero?.tint(th.danger); fails++; if (fails >= 5) d.dismiss() }

            fun submit() {
                if (buf.length < MIN) { say("$MIN أرقام على الأقل"); return }
                val pin = buf.toString()
                when (mode) {
                    SET_FIRST -> { save(act, pin); d.dismiss(); Notice.show(act, "✓ الرقم اتحفظ", 2000L); onOk() }
                    ENTER -> if (check(act, pin)) { d.dismiss(); onOk() } else bad()
                    CHANGE_OLD -> if (check(act, pin)) { mode = CHANGE_NEW; buf.setLength(0); say("اكتب الرقم الجديد") } else bad()
                    CHANGE_NEW -> { save(act, pin); d.dismiss(); Notice.show(act, "✓ الرقم اتغيّر", 2000L) }
                }
                refresh()
            }
            fun push(c: String) {
                if (buf.length >= MAX) return
                buf.append(c); say("")
                val n = savedLen(act)
                if ((mode == ENTER || mode == CHANGE_OLD) && n in MIN..MAX && buf.length == n) submit() else refresh()
            }

            fun key(label: String, f: () -> Unit): TextView = ui.text(label, 20f, th.text, true).apply {
                gravity = Gravity.CENTER; isClickable = true
                background = if (tv) ui.box(th.card, th.border, 14) else JbUi.surface(th, ui.dp(17).toFloat(), dm.density)
                if (!tv && label == "✓") { background = GradientDrawable().apply { setColor(th.primary); cornerRadius = ui.dp(17).toFloat() }; setTextColor(JbUi.onFill(th.primary)) }
                Glass.pressable(this)
                setOnClickListener {
                    // الدوسات الزيادة على «المتصفح» (اللي فتحت الشاشة) ماتكتبش أرقام
                    if (!tv && ignore != null && android.os.SystemClock.uptimeMillis() - openedAt < 700L) return@setOnClickListener
                    try { Haptic.tap(this, false) } catch (_: Throwable) {}; f()
                }
            }
            val pad = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_LTR }
            val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("⌫", "0", "✓"))
            for (r in rows) {
                val row = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = View.LAYOUT_DIRECTION_LTR }
                for (k in r) {
                    val v = when (k) {
                        "⌫" -> key(k) { if (buf.isNotEmpty()) { buf.setLength(buf.length - 1); say("") }; refresh() }
                        "✓" -> key(k) { submit() }
                        else -> key(k) { push(k) }
                    }
                    row.addView(v, LinearLayout.LayoutParams(0, ui.dp(if (land && !tv) 42 else 54), 1f).apply { setMargins(ui.dp(4), ui.dp(4), ui.dp(4), ui.dp(4)) })
                }
                pad.addView(row, LinearLayout.LayoutParams(-1, -2))
            }
            box.addView(pad, LinearLayout.LayoutParams(-1, -2))
            change.setOnClickListener { mode = CHANGE_OLD; buf.setLength(0); say("اكتب الرقم الحالي الأول"); refresh() }
            if (!tv) { change.background = JbUi.surface(th, ui.dp(17).toFloat(), dm.density); change.minHeight = ui.dp(50) }
            box.addView(change, LinearLayout.LayoutParams(if (tv) -2 else -1, -2).apply { if (!tv) topMargin = ui.dp(8) })

            if (tv) { Glass.restyle(box); d.setContentView(box) }
            else d.setContentView(android.widget.ScrollView(act).apply { isVerticalScrollBarEnabled = false; addView(box) })
            d.window?.apply {
                setBackgroundDrawable(ColorDrawable(0))
                setLayout(minOf(act.resources.displayMetrics.widthPixels - ui.dp(32), ui.dp(320)), -2)
                setGravity(Gravity.CENTER)
                if (!tv) {
                    setLayout(if (land) minOf(dm.widthPixels, ui.dp(520)) else -1, -2); setGravity(Gravity.BOTTOM)
                    setWindowAnimations(0); setDimAmount(0.6f)
                }
                try { setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE) } catch (_: Throwable) {}
            }
            d.setOnDismissListener { buf.setLength(0) }
            if (mode == SET_FIRST) say("أول مرة: الرقم اللي هتكتبه هيتحفظ ($MIN–$MAX أرقام) ثم ✓")
            refresh()
            d.show()
            JoyFx.hook(d.window)
            if (!tv) Glass.slideIn(d)
        } catch (e: Throwable) { LogStore.err("vaultpin:open", e) }
    }
}
