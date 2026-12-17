package com.tttt.subtitler

import android.app.Activity
import android.os.Build

/**
 * (v2067) 🎙 محرك «تعرّف النظام»: تفريغ بخدمة التعرّف على الكلام المدمجة في أندرويد 13+ (نفس خدمة الكيبورد). مجاني، من غير مفتاح ولا زيادة في حجم البرنامج.
 * الخدمة مابتكتشفش اللغة ومابترجّعش توقيت: اللغة بتتسأل قبل البدء (أو بتتثبّت من الإعدادات)، والتوقيت من فترات الكلام (SysAsr).
 * لو موديل اللغة مش منزّل على الجهاز بيسأل هتنزّله ولا لأ. الترجمة عبر TrRouter. مفاتيحه e.sysasr.*. ما اتجرّبش على جهاز.
 */
object SysAsrPlug : EnginePlug {
    override val id = "sysasr"
    override val nameAr = "تعرّف النظام"
    override val icon = "🎙"
    override val color: Int get() = 0xFF5E35B1.toInt()
    override val modeWav = "y_wav"
    override val modeAac = "y_aac"
    override val modeTxOnly = "y_only"
    override val caps = EngineCaps(translates = true, transcribeOnly = true, onDevice = true, usesRouter = true)
    override val speedPresets = emptyList<SpeedPreset>()
    val cfg: EngineCfg = EngineCfg("sysasr")
    override val keys: EngineKeys = object : EngineKeys {
        override fun all(): List<String> = emptyList()
        override fun add(k: String): Boolean = false
        override fun summary(): String = "من غير مفاتيح — خدمة النظام"
    }
    override val needsKey: Boolean get() = false
    override fun keysReady(): Boolean = true

    /** محتاج أندرويد 13+ (إدخال ملف صوت لخدمة التعرّف) */
    fun available(): Boolean = Build.VERSION.SDK_INT >= 33

    private val langLabels = listOf("اسألني قبل كل تشغيل", "عربي", "إنجليزي", "ياباني", "كوري", "صيني", "فرنسي", "إسباني", "ألماني", "تركي", "روسي", "هندي")
    private val langTags get() = SysAsr.langTags

    /** اللغة اللي المستخدم جاوب بيها في السؤال (للتشغيلة الجاية بس — بتتصفّر لما الجلسة تخلص) */
    @Volatile var asked = ""
    private val verified = java.util.Collections.synchronizedSet(HashSet<String>())
    private val onDev get() = SysAsr.onDev

    fun fixedTag(): String = langTags.getOrNull(cfg.int("lang", 0)) ?: ""
    fun effTag(): String = fixedTag().ifEmpty { asked }

    /** الاختيار ناقص (لغة مش محددة أو موديلها لسه ماتأكدش) ← بوابة البدء الموحدة بتنده needModel */
    override fun modelMissing(): Boolean {
        if (!available()) return false
        val t = effTag()
        return t.isEmpty() || !verified.contains(t)
    }
    override fun modelName(): String = "خدمة التعرّف على الكلام في النظام"

    override val choices = listOf(
        EngineChoice("lang", "🎙 لغة الكلام", "«اسألني» بيسأل عن لغة الفيديو قبل كل تشغيل — أو ثبّت لغة هنا", "الخدمة مابتكتشفش اللغة لوحدها: لو اللغة غلط هتطلع جمل فاضية أو غلط",
            0, langLabels, langLabels, langLabels.map { "🎙 لغة الكلام: $it" }))

    override fun settingsSection(act: Activity, ui: Ui, th: Theme): EngineSettingsUi =
        KitLocalSettings(act, ui, th, this, "🎙 تعرّف النظام", "تفريغ بخدمة التعرّف على الكلام المدمجة في أندرويد 13+ — مجاني من غير مفتاح ولا زيادة في حجم البرنامج. بيتسأل عن لغة الفيديو، ولو موديل اللغة مش منزّل بيسألك تنزّله. مناسب للجمل القصيرة؛ التوقيت تقريبي (من فترات الكلام).")

    /** البوابة قبل البدء: اسأل اللغة لو مش محددة ← اتأكد من موديلها ← (نزّله لو مش موجود وانت وافقت) ← كمّل */
    override fun needModel(act: Activity): Boolean {
        if (!modelMissing()) return false
        val cont = KitModelAsk.after; KitModelAsk.after = null
        val go: () -> Unit = { try { cont?.invoke() } catch (e: Throwable) { LogStore.err("SysAsr:after", e) } }
        if (effTag().isEmpty()) askLang(act) { verify(act, go) } else verify(act, go)
        return true
    }

    private fun askLang(act: Activity, next: () -> Unit) {
        try {
            val items = langLabels.drop(1).toTypedArray()
            android.app.AlertDialog.Builder(act).setTitle("🎙 الكلام في الفيديو بأي لغة؟")
                .setItems(items) { _, w -> asked = langTags[w + 1]; next() }
                .setNegativeButton("إلغاء", null).show()
        } catch (e: Throwable) { LogStore.err("SysAsr:askLang", e) }
    }

    private fun verify(act: Activity, go: () -> Unit) {
        val tag = effTag()
        if (!SysAsr.ensureMic(act)) return
        Notice.show(act, "⏳ بتأكد من موديل اللغة…", 1800L)
        SysAsr.check(act.applicationContext, tag) { s ->
            act.runOnUiThread {
                try {
                    when {
                        s.installed -> { onDev[tag] = true; verified.add(tag); go() }
                        s.err -> { onDev[tag] = false; verified.add(tag); Notice.show(act, "⚠ ما قدرتش أتأكد من الموديل — هجرّب على طول", 2600L); go() }
                        s.downloadable -> askDownload(act, tag, s.online, go)
                        s.online -> { onDev[tag] = false; verified.add(tag); Notice.show(act, "🌐 اللغة دي هتشتغل أونلاين (محتاجة نت)", 2600L); go() }
                        else -> android.app.AlertDialog.Builder(act).setTitle("اللغة مش مدعومة")
                            .setMessage("خدمة التعرّف على جهازك مابتدعمش اللغة دي. اختار لغة تانية من إعدادات المحرك.").setPositiveButton("تمام", null).show()
                    }
                } catch (e: Throwable) { LogStore.err("SysAsr:verify", e) }
            }
        }
    }

    private fun askDownload(act: Activity, tag: String, online: Boolean, go: () -> Unit) {
        val b = android.app.AlertDialog.Builder(act).setTitle("موديل اللغة مش منزّل")
            .setMessage("موديل التعرّف على الكلام للغة دي مش موجود على جهازك. تنزّله دلوقتي؟ (بينزل من خدمة النظام، والحجم حسب الجهاز)")
            .setPositiveButton("نزّله") { _, _ ->
                SysAsr.download(act.applicationContext, tag,
                    { p -> act.runOnUiThread { Notice.show(act, "⬇ تنزيل موديل اللغة… $p%", 1500L) } },
                    { act.runOnUiThread { onDev[tag] = true; verified.add(tag); Notice.show(act, "✅ الموديل نزل", 1800L); go() } },
                    { m -> act.runOnUiThread { Notice.show(act, "⚠ تنزيل الموديل فشل: $m", 3200L) } },
                    { act.runOnUiThread { Notice.show(act, "⬇ التنزيل بدأ في الخلفية — استنى شوية وابدأ الترجمة تاني", 4200L) } })
            }
            .setNegativeButton("إلغاء", null)
        if (online) b.setNeutralButton("كمّل أونلاين") { _, _ -> onDev[tag] = false; verified.add(tag); go() }
        try { b.show() } catch (e: Throwable) { LogStore.err("SysAsr:askDl", e) }
    }

    override fun createSession(a: EngineSessionArgs): EngineBackend = SysAsrEngine(a.conf, a.openSource, a.store, a.host)
}

class SysAsrEngine(conf: Conf, openSource: () -> AudioSource, store: Store?, host: Host) : SimpleEngine(conf, openSource, store, host, "sysasr") {
    override fun chunkSec(): Int = 30
    override fun notReady(): String? {
        if (!SysAsrPlug.available()) return "تعرّف النظام محتاج أندرويد 13 أو أحدث"
        if (JoyApp.inst == null) return "تعرّف النظام: التطبيق لسه ما اتهيّأش"
        return null
    }
    override fun transcribe(wav: ByteArray, durSec: Double, lang: String, log: (String) -> Unit): Pair<String, List<Seg>> {
        val ctx = JoyApp.inst ?: throw FatalEngineErr("تعرّف النظام: مفيش Context")
        val tag = SysAsrPlug.effTag()
        if (tag.isEmpty()) throw FatalEngineErr("لغة الكلام مش محددة — اختارها من إعدادات تعرّف النظام")
        val t0 = System.currentTimeMillis()
        log("🎙 بدأ التفريغ (تعرّف النظام): " + "%.0f".format(durSec) + "ث صوت · لغة: $tag")
        val pieces = SysAsr.recognizeBlocking(ctx, wav, tag, SysAsr.onDeviceFor(tag), log)
        val out = ArrayList<Seg>()
        for (p in pieces) {
            val t = p.text.trim()
            if (t.isEmpty()) continue
            if (AsrClean.isHallucination(t)) { log("🧹 هلوسة اتشالت: " + t.take(40)); continue }
            out.add(Seg(p.s, p.e, t))
        }
        val errs = pieces.filter { it.text.isBlank() && it.err > 0 }.map { it.err }.distinct()
        if (out.isEmpty() && errs.any { it == 12 || it == 13 || it == 5 }) throw FatalEngineErr("خدمة التعرّف رفضت اللغة ($tag) — موديلها مش موجود أو اللغة مش مدعومة (كود $errs)")
        log(SysAsr.diag(pieces))
        log("🎙 تعرّف النظام: " + pieces.size + " فترة كلام ← " + out.size + " جملة · " + (System.currentTimeMillis() - t0) / 1000 + "ث" + (if (errs.isNotEmpty()) " · أكواد خطأ: $errs" else ""))
        return tag.substringBefore('-') to out
    }
    override fun translate(texts: List<String>, srcLang: String, dialect: String, log: (String) -> Unit): List<String?> =
        TrRouter.translate(texts, srcLang.ifBlank { "auto" }, log, "sysasr")
    override fun onClose() { SysAsrPlug.asked = "" }
}
