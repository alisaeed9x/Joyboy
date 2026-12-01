package com.tttt.subtitler

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.View
import android.view.Window
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView

/** (v1529) واجهة محرك جروك: قسم الإعدادات + نافذة المفتاح. */

private val GROQ_KEY_RE = Regex("gsk_[0-9A-Za-z]{20,}")

/** أول مفتاح Groq (gsk_…) جوه نص، أو null */
fun findGroqKey(t: String): String? = GROQ_KEY_RE.find(t)?.value

class GroqSettings(private val act: Activity, private val ui: Ui, private val th: Theme) : EngineSettingsUi {
    private val keysBox: EditText = ui.input("مفاتيح Groq — مفتاح في كل سطر (gsk_…)", GroqKeys.all().joinToString("\n"), 3)
    private val modelBox: EditText = ui.input("موديل التفريغ", GroqCfg.sttModel())
    private val chatBox: EditText = ui.input("موديل الترجمة (فاضي = الافتراضي)", GroqCfg.cfg.str("chat_model", "").trim())
    private val chips: LinearLayout = ui.chips(GroqPlug.modelIds(), { modelBox.text.toString().trim() }) { m -> modelBox.setText(m) }
    private val guideBtn = ui.button("❓ إزاي أجيب مفتاح Groq وأحطه؟", true) {
        act.groqKeyDialog(true) { k -> if (k != null) reload() }
    }

    override val modelSection: View = ui.section("⚡ موديلات جروك", true, chips, modelBox, chatBox)

    override val keyTabViews: List<View> = listOf(ui.section("⚡ مفاتيح جروك", true, guideBtn, keysBox))

    override fun save(e: android.content.SharedPreferences.Editor) {
        e.putString("e.groq.keys", keysBox.text.toString())
        e.putString("e.groq.model", modelBox.text.toString().trim())
        e.putString("e.groq.chat_model", chatBox.text.toString().trim())
    }

    override fun refresh() {}

    override fun reload() {
        keysBox.setText(GroqKeys.all().joinToString("\n"))
        modelBox.setText(GroqCfg.sttModel())
        chatBox.setText(GroqCfg.cfg.str("chat_model", "").trim())
    }
}

/** نافذة طلب مفتاح جروك. onKey بيتنادى بالمفتاح بعد الحفظ، أو null لو «بعدين». */
fun Activity.groqKeyDialog(force: Boolean, onKey: (String?) -> Unit) {
    val th = Themes.current()
    val ui = Ui(this, th)
    val d = GDialog(this)
    d.requestWindowFeature(Window.FEATURE_NO_TITLE)
    var fin = false
    fun end(k: String?) {
        if (!fin) {
            fin = true
            onKey(k)
        }
    }
    val act = this
    val box = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        layoutDirection = View.LAYOUT_DIRECTION_RTL
        setPadding(ui.dp(16), ui.dp(16), ui.dp(16), ui.dp(16))
        background = ui.box(th.surface, th.border, 18)
    }
    box.addView(ui.text("⚡ مفتاح جروك (Groq)", 17f, th.text, true))
    box.addView(ui.text("جروك بيفرّغ الصوت (Whisper) ويترجم بسرعة. المفتاح مجاني: افتح console.groq.com/keys ← Create API Key ← انسخه وارجع هنا.", 13f, th.muted))
    val field = ui.input("gsk_…", "")
    box.addView(field, LinearLayout.LayoutParams(-1, ui.dp(48)).apply { topMargin = ui.dp(10) })

    fun clip(): String? = try {
        val cm = act.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(act)?.toString()
    } catch (_: Throwable) { null }

    fun save() {
        val raw = field.text.toString().trim()
        val k = findGroqKey(raw) ?: raw
        if (!k.startsWith("gsk_") || k.length < 20) {
            Notice.show(act, "المفتاح لازم يبدأ بـ gsk_", 2800L)
            return
        }
        GroqKeys.add(k)
        try { KeyVault.save(act.applicationContext) } catch (_: Throwable) {}
        d.dismiss()
        end(k)
    }

    box.addView(ui.button("افتح console.groq.com/keys") {
        try {
            act.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://console.groq.com/keys")))
        } catch (_: Exception) {
            Notice.show(act, "مفيش متصفح — افتح console.groq.com/keys يدويًا", 3600L)
        }
    }, LinearLayout.LayoutParams(-1, ui.dp(44)).apply { topMargin = ui.dp(8) })
    box.addView(ui.button("📋 الصق من الكليبورد") {
        val k = findGroqKey(clip() ?: "")
        if (k == null) Notice.show(act, "مفيش مفتاح Groq في الكليبورد", 2400L) else field.setText(k)
    }, LinearLayout.LayoutParams(-1, ui.dp(44)).apply { topMargin = ui.dp(6) })
    box.addView(ui.button("💾 حفظ المفتاح", true) { save() }, LinearLayout.LayoutParams(-1, ui.dp(46)).apply { topMargin = ui.dp(6) })
    box.addView(ui.button("بعدين") {
        if (!force) Cfg.put("key_later", "1")
        d.dismiss()
        end(null)
    }, LinearLayout.LayoutParams(-1, ui.dp(42)).apply { topMargin = ui.dp(6) })

    d.setContentView(ScrollView(this).apply { addView(box) })
    d.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
    d.show()
    d.window?.setLayout((resources.displayMetrics.widthPixels * 0.92f).toInt(), android.view.WindowManager.LayoutParams.WRAP_CONTENT)
}

/** أول فتح: بيستعيد المفاتيح المحفوظة (لو فيه) من غير ما يطلع نافذة */
fun Activity.groqEnsureKeysSoft(onDone: () -> Unit) {
    Cfg.init(this)
    if (GroqKeys.count() > 0) { onDone(); return }
    val app = applicationContext
    Thread {
        try { KeyVault.restore(app, "kv_full"); KeyVault.save(app) } catch (_: Throwable) {}
        runOnUiThread { if (!isFinishing && !isDestroyed) onDone() }
    }.apply { isDaemon = true }.start()
}

fun Activity.groqEnsureKeys(onDone: () -> Unit) {
    Cfg.init(this)
    if (GroqKeys.count() > 0) { onDone(); return }
    if (Cfg.str("key_later", "0") == "1") { onDone(); return }
    runOnUiThread {
        if (isFinishing || isDestroyed) return@runOnUiThread
        groqKeyDialog(false) { onDone() }
    }
}

/** ضغط «ترجمة بجروك» من غير مفتاح: بيفتح نافذة المفتاح. بيرجّع true لو مفيش مفتاح (المتصل يوقف) */
fun Activity.groqNeedKey(onSaved: () -> Unit): Boolean {
    Cfg.init(this)
    if (GroqKeys.count() > 0) return false
    if (try { DeviceUi.isTv(this) && TvLink.remoteList().any { it.alive() } } catch (_: Throwable) { false }) {
        runOnUiThread { Notice.show(this, "⚡ جروك محتاج مفتاح — ضيفه من الموبايل وهيتبعت للتلفزيون", 4000L) }
        return true
    }
    runOnUiThread {
        if (isFinishing || isDestroyed) return@runOnUiThread
        groqKeyDialog(true) { if (GroqKeys.count() > 0) onSaved() }
    }
    return true
}
