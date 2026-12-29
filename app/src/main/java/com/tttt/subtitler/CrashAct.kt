package com.tttt.subtitler

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** (v1543) شاشة كراش مستقلة وخفيفة جدًا (من غير أي مكتبات التطبيق): بتتفتح بعد موتة قبل الواجهة — السبب كنص قابل للتحديد + نسخ + مشاركة + زرار يفتح التطبيق. ما اتجرّبش على جهاز. */
class CrashAct : Activity() {
    private val autoH = android.os.Handler(android.os.Looper.getMainLooper())
    private var opened = false
    private val autoOpen = Runnable { openApp() }
    /** (v2152) بيفتح التطبيق؛ نسخة التتبّع بتتحفظ في last_crash_seen.txt عشان الشاشة ما تتكررش */
    private fun openApp() {
        if (opened) return
        opened = true
        try { autoH.removeCallbacks(autoOpen) } catch (_: Throwable) {}
        val f = java.io.File(filesDir, "last_crash.txt")
        try { if (f.exists()) f.copyTo(java.io.File(filesDir, "last_crash_seen.txt"), true) } catch (_: Throwable) {}
        try { f.delete() } catch (_: Throwable) {}
        try { startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)) } catch (_: Throwable) {}
        finish()
    }
    /** (v2152) أي لمسة أو ضغطة زرار ريموت بتوقّف العدّاد: لو ما لمستش حاجة 10 ثواني يفتح التطبيق لوحده */
    override fun dispatchTouchEvent(ev: android.view.MotionEvent): Boolean { try { autoH.removeCallbacks(autoOpen) } catch (_: Throwable) {}; return super.dispatchTouchEvent(ev) }
    override fun dispatchKeyEvent(ev: android.view.KeyEvent): Boolean { try { autoH.removeCallbacks(autoOpen) } catch (_: Throwable) {}; return super.dispatchKeyEvent(ev) }
    override fun onDestroy() { try { autoH.removeCallbacks(autoOpen) } catch (_: Throwable) {}; super.onDestroy() }
    override fun onCreate(b: Bundle?) {
        if (!Design.isNeo()) return onCreateClassic(b)
        super.onCreate(b)
        val f = java.io.File(filesDir, "last_crash.txt")
        val txt = try { if (f.exists()) f.readText() else "" } catch (_: Throwable) { "" }
        val th = try { Themes.current() } catch (_: Throwable) { null }   // لو الثيم نفسه هو اللي وقع: ألوان احتياطية
        val cBg = th?.bg ?: Color.BLACK
        val cCard = th?.card ?: 0xFF1E1E1E.toInt()
        val cText = th?.text ?: Color.WHITE
        val cMain = th?.primary ?: 0xFFD5A498.toInt()
        val d = resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()
        fun fill(c: Int) = android.graphics.drawable.GradientDrawable().apply { setColor(c); cornerRadius = 17 * d }
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(cBg); setPadding(dp(14), dp(36), dp(14), dp(18)); layoutDirection = com.tttt.subtitler.I18n.pageDir }
        val title = TextView(this).apply { text = "⚠ Joyboy قفل المرة اللي فاتت — السبب تحت: انسخه وابعته"; setTextColor(cText); textSize = 18f; gravity = Gravity.CENTER }
        val body = TextView(this).apply {
            text = if (txt.isBlank()) "مفيش تتبّع اتسجّل — الموتة غالبًا أصلية (native) قبل ما صيّاد الكراش يلحق، بص على joyboy-crash.txt في التنزيلات لو موجود" else txt
            setTextColor(cText); textSize = 12f; setPadding(dp(12), dp(12), dp(12), dp(12)); setTextIsSelectable(true); layoutDirection = View.LAYOUT_DIRECTION_LTR
        }
        val row = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        fun btn(t: String, main: Boolean, fn: () -> Unit) = Button(this).apply {
            text = t; isAllCaps = false; stateListAnimator = null; minHeight = dp(50)
            background = android.graphics.drawable.StateListDrawable().apply {   // إطار واضح لريموت التلفزيون
                addState(intArrayOf(android.R.attr.state_focused), fill(if (main) cMain else cCard).apply { setStroke(dp(3), cText) })
                addState(intArrayOf(), fill(if (main) cMain else cCard))
            }
            setTextColor(if (main) cBg else cText)
            setOnClickListener { try { fn() } catch (_: Throwable) {} }
        }
        val gap = { LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) } }
        val bCopy = btn("📋 نسخ", false) { (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("crash", txt)) }
        val bShare = btn("📤 مشاركة", false) { startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, txt) }, "ابعت اللوج")) }
        row.addView(btn("▶ فتح التطبيق", true) { openApp() }, gap()); row.addView(bCopy, gap()); row.addView(bShare, gap())
        root.addView(title, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 24 })
        root.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 16 })
        root.addView(ScrollView(this).apply { addView(body) }, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        try { autoH.postDelayed(autoOpen, 10000L) } catch (_: Throwable) {}
    }

    // ── الشكل القديم (قبل v2299) — ممنوع يتعدّل ──
    private fun onCreateClassic(b: Bundle?) {
        super.onCreate(b)
        val f = java.io.File(filesDir, "last_crash.txt")
        val txt = try { if (f.exists()) f.readText() else "" } catch (_: Throwable) { "" }
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.BLACK); setPadding(32, 64, 32, 32); layoutDirection = com.tttt.subtitler.I18n.pageDir }
        val title = TextView(this).apply { text = "⚠ Joyboy قفل المرة اللي فاتت — السبب تحت: انسخه وابعته"; setTextColor(Color.WHITE); textSize = 17f; gravity = Gravity.CENTER }
        val body = TextView(this).apply {
            text = if (txt.isBlank()) "مفيش تتبّع اتسجّل — الموتة غالبًا أصلية (native) قبل ما صيّاد الكراش يلحق، بص على joyboy-crash.txt في التنزيلات لو موجود" else txt
            setTextColor(0xFFDDDDDD.toInt()); textSize = 12f; setTextIsSelectable(true); layoutDirection = View.LAYOUT_DIRECTION_LTR
        }
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        fun btn(t: String, fn: () -> Unit) = Button(this).apply { text = t; setOnClickListener { try { fn() } catch (_: Throwable) {} } }
        row.addView(btn("📋 نسخ") { (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("crash", txt)) })
        row.addView(btn("📤 مشاركة") { startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, txt) }, "ابعت اللوج")) })
        row.addView(btn("▶ فتح التطبيق") { openApp() })
        root.addView(title, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 24 })
        root.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 16 })
        root.addView(ScrollView(this).apply { addView(body) }, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        try { autoH.postDelayed(autoOpen, 10000L) } catch (_: Throwable) {}
    }
}
