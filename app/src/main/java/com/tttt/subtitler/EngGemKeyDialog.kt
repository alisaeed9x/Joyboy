package com.tttt.subtitler

import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.Window
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

// مفاتيح جوجل: القديم AIza… والجديد (AI Studio دلوقتي) AQ.… وفيه نقط وشرطات
private val KEY_RE = Regex("AIza[0-9A-Za-z_\\-]{30,}|AQ\\.[0-9A-Za-z_.\\-]{20,}")

/** أول مفتاح Gemini (AIza… أو AQ.…) جوه نص، أو null */
fun findGeminiKey(t: String): String? = KEY_RE.find(t)?.value?.trimEnd('.')

/** أول مفتاح Gemini (AIza… أو AQ.…) موجود في الكليبورد، أو null */
fun Activity.clipboardKey(): String? = try {
    val cm = getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
    val t = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this)?.toString() ?: ""
    findGeminiKey(t)
} catch (_: Exception) { null }

/** شاشة «إزاي أجيب مفتاح Gemini؟»: خطوات + زرار يفتح Google AI Studio + زرار يلصق المفتاح من الكليبورد */
fun Activity.gemKeyGuide(onKey: (String) -> Unit) {
    val th = Themes.current(); val ui = Ui(this, th)
    val d = GDialog(this); d.requestWindowFeature(Window.FEATURE_NO_TITLE)
    var auto = false
    val box = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir
        setPadding(ui.dp(16), ui.dp(16), ui.dp(16), ui.dp(16)); background = ui.box(th.card, th.border, 18)
    }
    box.addView(ui.text("❓ إزاي أجيب مفتاح Gemini؟", 17f, th.primary, true))
    box.addView(ui.text("المفتاح بيتعمل من موقع جوجل نفسه، ببلاش، وبياخد دقيقة:", 12f, th.muted).apply { setPadding(0, ui.dp(4), 0, ui.dp(8)) })
    val steps = listOf(
        "١) دوس «🌐 افتح صفحة المفتاح هنا» تحت وسجّل دخول بحساب جوجل بتاعك.",
        "٢) لو طلب منك توافق على الشروط، وافق.",
        "٣) دوس على Create API key (لو سألك عن مشروع، اختار «مشروع جديد» أو أي مشروع موجود).",
        "٤) دوس على أيقونة النسخ جنب المفتاح (اللي بيبدأ بـ AQ. أو AIza) — البرنامج هيلقطه ويحفظه لوحده وتقفل الصفحة.",
        "لو جوجل رفضت تسجيل الدخول جوه البرنامج، دوس «Chrome» فوق في الصفحة (أو الزرار اللي تحت) وانسخ المفتاح من هناك وارجع."
    )
    for (s in steps) box.addView(ui.text(s, 13f, th.text).apply { setPadding(0, ui.dp(3), 0, ui.dp(3)) })
    box.addView(ui.noHint().apply { setPadding(0, ui.dp(8), 0, ui.dp(4)) })
    fun pill(t: String, bg: Int, fg: Int, f: () -> Unit) = IconTextView(this).apply {
        text = t; textSize = 14f; setTextColor(fg); gravity = Gravity.CENTER; typeface = android.graphics.Typeface.DEFAULT_BOLD
        background = ui.box(bg, th.border, 12); setOnClickListener { f() }
    }
    fun paste() {
        val k = clipboardKey()
        if (k == null) Notice.show(this, ("مفيش مفتاح (بيبدأ بـ AQ. أو AIza) في الكليبورد — انسخه الأول").toString(), 3600L)
        else { onKey(k); Notice.show(this, ("✓ اتحط المفتاح").toString(), 2300L); d.dismiss() }
    }
    box.addView(pill("🌐 افتح صفحة المفتاح هنا (جوه البرنامج)", th.primary, Color.BLACK) {
        d.dismiss(); showKeyBrowser(onKey)
    }, LinearLayout.LayoutParams(-1, ui.dp(46)).apply { topMargin = ui.dp(8) })
    box.addView(pill("افتح في Chrome", th.surface, th.text) {
        auto = true
        try { startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(KEY_PAGE_URL))) }
        catch (_: Exception) { Notice.show(this, ("مفيش متصفح — افتح aistudio.google.com/apikey يدويًا").toString(), 3600L) }
    }, LinearLayout.LayoutParams(-1, ui.dp(42)).apply { topMargin = ui.dp(6) })
    box.addView(pill("📋 الصق من الكليبورد", th.surface, th.text) { paste() }, LinearLayout.LayoutParams(-1, ui.dp(44)).apply { topMargin = ui.dp(6) })
    box.addView(pill("إغلاق", th.surface, th.muted) { d.dismiss() }, LinearLayout.LayoutParams(-1, ui.dp(40)).apply { topMargin = ui.dp(6) })
    // أول ما ترجع من المتصفح والمفتاح منسوخ: يتحط تلقائي
    d.window?.decorView?.viewTreeObserver?.addOnWindowFocusChangeListener { f -> if (f && auto && clipboardKey() != null) { auto = false; paste() } }
    d.setContentView(ScrollView(this).apply { addView(box) })
    d.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
    d.show()
    d.window?.setLayout((resources.displayMetrics.widthPixels * 0.92f).toInt(), android.view.WindowManager.LayoutParams.WRAP_CONTENT)
}

/** لو مفيش أي مفتاح Gemini متسجّل: نافذة منبثقة تطلب المفتاح (+ لإضافة شريط مفتاح جديد). بعد الحفظ أو "بعدين" بينفّذ onDone */
private fun hasAnyKeyNow() = GemKeys.all().isNotEmpty()   // (v1517) R4: من مساحة جيميناي
/** (v356) أول فتح: بيستعيد المفاتيح المحفوظة (لو فيه) من غير ما يطلع أي نافذة — المفتاح اختياري */
fun Activity.gemEnsureKeysSoft(onDone: () -> Unit) {
    Cfg.init(this)
    if (hasAnyKeyNow()) { onDone(); return }
    val app = applicationContext
    Thread {
        try { KeyVault.restore(app, "kv_full"); KeyVault.save(app) } catch (_: Throwable) {}
        runOnUiThread { if (!isFinishing && !isDestroyed) onDone() }
    }.apply { isDaemon = true }.start()
}
fun Activity.gemEnsureKeys(onDone: () -> Unit) {
    Cfg.init(this)
    if (hasAnyKeyNow()) { onDone(); return }
    if (Cfg.str("key_later", "0") == "1") { onDone(); return }   // (v356) قلت «من غير مفتاح/بعدين»: ما نزعجكش تاني
    // مفيش مفاتيح: دوّر على النسخة المخفية بعد ما الصلاحيات تتمنح (تثبيت جديد) — على خيط خلفي عشان قراءة التخزين ما توقفش الواجهة
    val app = applicationContext
    Thread {
        try { KeyVault.restore(app, "kv_full"); KeyVault.save(app) } catch (_: Throwable) {}
        runOnUiThread { if (!isFinishing && !isDestroyed) Onboarding.ask(this, false) { onDone() } }   // (v1545) واجهة واحدة
    }.apply { isDaemon = true }.start()
}
/**
 * (v1101) ضغط «ترجمة بجيميناي» من غير أي مفتاح: بيفتح شاشة المفاتيح غصب (حتى لو قلت «بعدين» قبل كده) بدل ما الزرار يسكت.
 * بيرجّع true لو مفيش مفتاح (الشاشة اتفتحت ولازم المتصل يوقف)، وبعد ما تحفظ مفتاح بينفّذ onSaved (يكمّل الترجمة لوحده).
 */
fun Activity.gemNeedKey(onSaved: () -> Unit): Boolean {
    Cfg.init(this)
    if (TrWizard.hasKeys()) return false
    // (v1102) تلفزيون متوصّل بيه ريموت موبايل: الكتابة بالريموت صعبة — مفيش شاشة على التلفزيون؛ المفتاح بيتحط من الموبايل وبيتبعت
    if (DeviceUi.isTv(this)) {
        val linked = try { TvLink.remoteList().any { it.alive() } } catch (_: Throwable) { false }   // (v2153) التلفزيون ما بيفتحش شاشة مفتاح أبدًا
        runOnUiThread { Notice.show(this, if (linked) "☁ جيميناي محتاج مفتاح — ضيفه من الموبايل وهيتبعت للتلفزيون" else "🔑 مفيش مفتاح — وصّل التلفزيون بالموبايل وادخل المفتاح فيه", 4500L) }
        return true
    }
    runOnUiThread {
        if (isFinishing || isDestroyed) return@runOnUiThread
        Onboarding.ask(this, true) { if (TrWizard.hasKeys()) onSaved() }   // (v1545) نفس الشيت بدل الديالوج القديم
    }
    return true
}

/**
 * (v1780 — قرار علي) مفتاح المسار البصري: نافذة صغيرة في نص الشاشة (لصق/كتابة) — بتحفظ في مفاتيح البصري المنفصلة.
 * بيرجّع true لو مفيش مفتاح بصري (النافذة اتفتحت والمتصل يوقف)، وبعد الحفظ بينفّذ onSaved.
 */
fun Activity.gemNeedVKey(onSaved: () -> Unit, force: Boolean = false): Boolean {
    Cfg.init(this)
    if (!force && GemKeys.visualAll().isNotEmpty()) return false
    if (DeviceUi.isTv(this)) { runOnUiThread { Notice.show(this, "🔑 مفيش مفتاح — وصّل التلفزيون بالموبايل وادخل المفتاح فيه", 4500L) }; return true }   // (v2153)
    runOnUiThread {
        if (isFinishing || isDestroyed) return@runOnUiThread
        val th = Themes.current(); val ui = Ui(this, th)
        val d = GDialog(this); d.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir
            setPadding(ui.dp(18), ui.dp(16), ui.dp(18), ui.dp(14)); background = ui.box(th.card, th.border, 20)
        }
        box.addView(ui.text("🖥 مفتاح الشاشة", 16f, th.primary, true))
        val et = ui.input("AIza… / AQ.…", "")
        box.addView(et, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(8) })
        fun save(k0: String) {
            val k = findGeminiKey(k0.trim()) ?: k0.trim()
            if (k.length <= 10) { Notice.show(this, "ضيف مفتاح صح", 2400L); return }
            LaneKeys.save(this, GemPlug, k, true) { ok -> if (ok) { try { d.dismiss() } catch (_: Throwable) {}; onSaved() } }
        }
        fun pill(t: String, bg: Int, fg: Int, f: () -> Unit) = IconTextView(this).apply {
            text = t; textSize = 14f; setTextColor(fg); gravity = Gravity.CENTER; typeface = android.graphics.Typeface.DEFAULT_BOLD
            background = ui.box(bg, th.border, 12); setOnClickListener { f() }
        }
        box.addView(pill("📋 الصق وحفظ", th.surface, th.text) { val k = clipboardKey(); if (k == null) Notice.show(this, "مفيش مفتاح في الكليبورد", 2400L) else save(k) }, LinearLayout.LayoutParams(-1, ui.dp(44)).apply { topMargin = ui.dp(8) })
        box.addView(pill("💾 حفظ", th.primary, Color.BLACK) { save(et.text.toString()) }, LinearLayout.LayoutParams(-1, ui.dp(44)).apply { topMargin = ui.dp(6) })
        d.setContentView(box)
        d.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        d.window?.setGravity(Gravity.CENTER)
        d.show()
        d.window?.setLayout((resources.displayMetrics.widthPixels * 0.88f).toInt().coerceAtMost(ui.dp(440)), android.view.WindowManager.LayoutParams.WRAP_CONTENT)
    }
    return true
}
