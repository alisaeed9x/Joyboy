package com.tttt.subtitler

import java.io.File

/**
 * (v1532) 🌙 محرك Moonshine (تجريبي): تفريغ على الجهاز بمكتبة Moonshine Voice (ai.moonshine) + ترجمة جوجل المجانية للعربي.
 * كل موديل بلغة واحدة (الإنجليزي MIT؛ الياباني/الصيني/الكوري/العربي رخصة Moonshine Community غير تجارية — استخدام شخصي).
 * الموديلات في مركز الموديلات (ModelDl). مفاتيحه e.moon.*. (v1569) وضع اللغتين: موديل تاني اختياري — كل مقطع بيتفرّغ بالموديلين وكل جملة بتتاخد من موديل لغتها (تمييز بالأبجدية). ما اتجرّبش على جهاز.
 */
object MoonPlug : EnginePlug {
    override val id = "moon"
    override val nameAr = "مونشاين"
    override val icon = "🌙"
    override val color: Int get() = 0xFF8E24AA.toInt()
    override val modeWav = "m_wav"
    override val modeAac = "m_aac"
    override val modeTxOnly = "m_only"
    override val caps = EngineCaps(translates = true, transcribeOnly = true, onDevice = true)
    override val speedPresets = emptyList<SpeedPreset>()
    val cfg: EngineCfg = EngineCfg("moon")
    override val keys: EngineKeys = object : EngineKeys {
        override fun all(): List<String> = emptyList()
        override fun add(k: String): Boolean = false
        override fun summary(): String = "من غير مفاتيح — على الجهاز"
    }
    override val needsKey: Boolean get() = false
    override fun keysReady(): Boolean = true

    private const val ROOT = "https://download.moonshine.ai/model/"
    private val STREAM_FILES = listOf("adapter.ort", "cross_kv.ort", "decoder_kv.ort", "encoder.ort", "frontend.ort", "streaming_config.json", "tokenizer.bin")
    private val PLAIN_FILES = listOf("encoder_model.ort", "decoder_model_merged.ort", "tokenizer.bin")
    private const val MIT = "MIT — حر"
    private const val NC = "رخصة غير تجارية — استخدام شخصي"
    class M(val id: String, val label: String, val lang: String, val arch: Int, val url: String, val stream: Boolean, val mb: Int, val note: String, val license: String)
    val models = listOf(
        M("tiny-en", "🌙 إنجليزي tiny", "en", 0, ROOT + "tiny-en/quantized/tiny-en", false, 41, "إنجليزي — أخف موديل، سريع جدًا", MIT),
        M("base-en", "🌙 إنجليزي base", "en", 1, ROOT + "base-en/quantized/base-en", false, 134, "⭐ إنجليزي — متوازن وخفيف", MIT),
        M("small-en", "🌙 إنجليزي small", "en", 4, ROOT + "small-streaming-en/quantized", true, 157, "إنجليزي — أدق، مناسب للكلام السريع", MIT),
        M("medium-en", "🌙 إنجليزي medium", "en", 5, ROOT + "medium-streaming-en/quantized", true, 289, "إنجليزي — الأدق، أبطأ وأتقل على الرام", MIT),
        M("tiny-ja", "🌙 ياباني tiny", "ja", 0, ROOT + "tiny-ja/quantized/tiny-ja", false, 68, "ياباني — خفيف", NC),
        M("base-ja", "🌙 ياباني base", "ja", 1, ROOT + "base-ja/quantized/base-ja", false, 134, "ياباني — أدق من tiny", NC),
        M("base-zh", "🌙 صيني base", "zh", 1, ROOT + "base-zh/quantized/base-zh", false, 134, "صيني", NC),
        M("tiny-ko", "🌙 كوري tiny", "ko", 0, ROOT + "tiny-ko/quantized/tiny-ko", false, 68, "كوري — خفيف", NC),
        M("base-ar", "🌙 عربي base", "ar", 1, ROOT + "base-ar/quantized/base-ar", false, 134, "عربي — تفريغ بس (مفيش ترجمة لأن الصوت عربي أصلًا)", NC))
    fun entryId(m: M) = "moon-" + m.id
    fun model(): M = models.getOrNull(cfg.int("model", 1)) ?: models[1]
    /** (v1569) وضع اللغتين: الموديل التاني (الاختيار 0 = مقفول) */
    fun model2(): M? = cfg.int("model2", 0).let { if (it in 1..models.size) models[it - 1] else null }
    fun model2Active(): M? = model2()?.takeIf { modelDir(it) != null }
    fun modelDir(m: M = model()): File? = ModelDl.byId(entryId(m))?.let { ModelDl.ready(it) }
    /** (v1566) الموديل الفعلي الشغّال: المختار لو منزّل، وإلا أول موديل منزّل (بنفس اللغة الأول) — بيمنع فحص «بيز مش متنزّل» الغلط لما تكون منزّل tiny/small من غير ما تختارهم */
    fun activeModel(): M {
        val sel = model()
        if (modelDir(sel) != null) return sel
        return models.firstOrNull { it.lang == sel.lang && modelDir(it) != null } ?: models.firstOrNull { modelDir(it) != null } ?: sel
    }
    /** (v1548) بدء ترجمة من غير موديل منزّل: سؤال واضح بيفتح مركز الموديلات */
    override fun modelMissing(): Boolean = modelDir(activeModel()) == null   // (v1566) الفحص على الموديل الفعلي بعد الرجوع لأي موديل منزّل
    override fun modelName(): String = activeModel().label   // (v1566) الموديل الشغّال فعلًا بعد الرجوع
    override fun localModelItems(): List<Pair<String, Boolean>> = models.map { (it.label + " (~" + it.mb + "MB)") to (modelDir(it) != null) }   // (v1566) اختيار الموديل من شيت المشغّل
    override fun needModel(act: android.app.Activity): Boolean {
        if (!modelMissing()) return false
        return KitModelAsk.ask(act, "موديل مونشاين " + model().label + " لسه منزّلش.")
    }

    override val choices = listOf(
        EngineChoice("model", "🌙 موديل مونشاين (واللغة)", "⚠ كل موديل بيفرّغ لغة واحدة بس — لازم يكون منزّل من «مركز الموديلات» في صفحة المزيد", "الأكبر أدق لكن أبطأ. ياباني/صيني/كوري/عربي رخصتهم غير تجارية. فيديو فيه لغتين؟ فعّل «الموديل التاني» تحت أو استخدم سينس فويس (بيكتشف لغة كل مقطع لوحده)", 1,
            models.map { it.label + " (~" + it.mb + "MB)" }, models.map { it.label }, models.map { "🌙 موديل مونشاين: " + it.label }),
        EngineChoice("model2", "🌙🌙 الموديل التاني (وضع اللغتين)", "للفيديو اللي فيه لغتين: كل مقطع بيتفرّغ بالموديلين وكل جملة بتتاخد من موديل لغتها", "لازم الاتنين يكونوا منزّلين وبأبجديات مختلفة (مثلًا إنجليزي + ياباني) — بياخد ضعف المعالجة تقريبًا", 0,
            listOf("مقفول — موديل واحد") + models.map { it.label + " (~" + it.mb + "MB)" },
            listOf("مقفول") + models.map { it.label },
            listOf("🌙 وضع اللغتين: مقفول") + models.map { "🌙🌙 وضع اللغتين مع: " + it.label }))

    override fun settingsSection(act: android.app.Activity, ui: Ui, th: Theme): EngineSettingsUi =
        KitLocalSettings(act, ui, th, this, "🌙 مونشاين", "تفريغ على الجهاز من غير نت ولا مفاتيح — محتاج موديل منزّل من مركز الموديلات. ⚠ تنبيه: كل موديل بيشتغل بلغة واحدة بس — للفيديو اللي فيه لغتين فعّل «الموديل التاني» من الاختيارات، أو استخدم سينس فويس (بيكتشف اللغة لكل مقطع لوحده).")   // (v1549)
    override fun attach() {
        try {
            ModelDl.register(models.map { m ->
                val files = if (m.stream) STREAM_FILES else PLAIN_FILES
                // (v1594 — التصميم المعتمد) أقسام اللغات بأعلامها في المركز: كل لغة قسم قابل للطي لوحدها
                val sub = when (m.lang) { "en" -> "الإنجليزية 🇬🇧"; "ja" -> "اليابانية 🇯🇵"; "ar" -> "العربية 🇸🇦"; else -> "الصينية · الكورية 🇨🇳" }
                val secO = when (m.lang) { "en" -> 30; "ja" -> 31; "ar" -> 32; else -> 33 }
                ModelDl.Entry(entryId(m), "🌙 مونشاين (تفريغ على الجهاز — تجريبي)", m.label, m.mb, m.note, m.license, "moon-" + m.id,
                    files.map { f -> ModelDl.Part(m.url + "/" + f, f, if (f.endsWith(".json")) 10L else 1000L) },
                    secO, color, sub, m.id == "base-en", "🌙 مونشاين", "الأسرع على الجهاز — كل موديل لغة واحدة", langs = m.lang, stage = "asr")
            })
        } catch (t: Throwable) { LogStore.err("Moon:attach", t) }
    }
    override fun createSession(a: EngineSessionArgs): EngineBackend = MoonEngine(a.conf, a.openSource, a.store, a.host)
}

class MoonEngine(conf: Conf, openSource: () -> AudioSource, store: Store?, host: Host) : SimpleEngine(conf, openSource, store, host, "moon") {
    @Volatile private var tr: ai.moonshine.voice.Transcriber? = null
    @Volatile private var trPath = ""
    @Volatile private var tr2: ai.moonshine.voice.Transcriber? = null   // (v1569) الموديل التاني في وضع اللغتين
    @Volatile private var tr2Path = ""
    override fun chunkSec(): Int = 30
    override fun notReady(): String? {
        val m = MoonPlug.activeModel()
        if (MoonPlug.modelDir(m) == null) return "موديل مونشاين " + m.label + " لسه منزّلش — نزّله من «المزيد ← مركز الموديلات»"
        return null
    }
    private fun load(dir: File, arch: Int): ai.moonshine.voice.Transcriber {
        val cur = tr
        if (cur != null && trPath == dir.path) return cur
        val t = ai.moonshine.voice.Transcriber()
        try { t.loadFromFiles(dir.path, arch) } catch (e: Throwable) { throw java.io.IOException("فشل تحميل موديل مونشاين: " + (e.message ?: e.javaClass.simpleName).take(80)) }
        tr = t; trPath = dir.path
        return t
    }
    private fun load2(dir: File, arch: Int): ai.moonshine.voice.Transcriber {
        val cur = tr2
        if (cur != null && tr2Path == dir.path) return cur
        val t = ai.moonshine.voice.Transcriber()
        try { t.loadFromFiles(dir.path, arch) } catch (e: Throwable) { throw java.io.IOException("فشل تحميل الموديل التاني: " + (e.message ?: e.javaClass.simpleName).take(80)) }
        tr2 = t; tr2Path = dir.path
        return t
    }
    /** (v1569) نسبة حروف النص اللي بتطابق أبجدية اللغة — لغات مونشاين كلها أبجديات مختلفة (لاتيني/ياباني/هان/هانجول/عربي) فالتمييز شبه مضمون */
    private fun scriptScore(text: String, lang: String): Double {
        val letters = text.filter { it.isLetter() }
        if (letters.isEmpty()) return 0.0
        val hit = letters.count { c ->
            when (lang) {
                "ja" -> c in '\u3040'..'\u30FF' || c in '\u4E00'..'\u9FFF'
                "zh" -> c in '\u4E00'..'\u9FFF'
                "ko" -> c in '\uAC00'..'\uD7AF' || c in '\u1100'..'\u11FF'
                "ar" -> c in '\u0600'..'\u06FF'
                else -> c in 'A'..'Z' || c in 'a'..'z'
            }
        }
        return hit.toDouble() / letters.length
    }
    override fun transcribe(wav: ByteArray, durSec: Double, lang: String, log: (String) -> Unit): Pair<String, List<Seg>> {
        val m = MoonPlug.activeModel()
        val dir = MoonPlug.modelDir(m) ?: throw FatalEngineErr("موديل مونشاين مش منزّل")
        val pcm = AsrClean.pcm(wav) ?: throw java.io.IOException("صيغة الصوت مش مدعومة")
        val t0 = System.currentTimeMillis()
        if (m != MoonPlug.model()) log("🔀 الموديل المختار مش منزّل — شغّال بـ" + m.id + " المنزّل")
        log("🌙 بدأ التفريغ (" + m.id + "): " + "%.0f".format(durSec) + "ث صوت")
        val m2 = MoonPlug.model2Active()
        val t = load(dir, m.arch)
        if (m2 != null && m2.id != m.id) {   // (v1569) وضع اللغتين: المقطع بيتفرّغ بالموديلين وكل جملة بتتاخد من موديل أبجديتها الأعلى تطابقًا
            val dir2 = MoonPlug.modelDir(m2)!!
            log("🌙🌙 وضع اللغتين: " + m.id + " + " + m2.id)
            val rA = t.transcribeWithoutStreaming(pcm, 16000)
            val tB = load2(dir2, m2.arch)
            val rB = tB.transcribeWithoutStreaming(pcm, 16000)
            val scA = ArrayList<Pair<Seg, Double>>()
            for (ln in (rA?.lines ?: emptyList())) {
                val x = (ln.text ?: "").trim(); if (x.isEmpty() || AsrClean.isHallucination(x)) continue
                val sg = Seg(ln.startTime.toDouble(), (ln.startTime + ln.duration).toDouble(), x)
                scA.add(sg to scriptScore(x, m.lang))
            }
            val scB = ArrayList<Pair<Seg, Double>>()
            for (ln in (rB?.lines ?: emptyList())) {
                val x = (ln.text ?: "").trim(); if (x.isEmpty() || AsrClean.isHallucination(x)) continue
                val sg = Seg(ln.startTime.toDouble(), (ln.startTime + ln.duration).toDouble(), x)
                scB.add(sg to scriptScore(x, m2.lang))
            }
            val all = (scA + scB).sortedBy { it.first.start }
            val kept = ArrayList<Pair<Seg, Double>>()
            for (cnd in all) {
                val last = kept.lastOrNull()
                if (last != null && cnd.first.start < last.first.end - 0.2) {   // متداخل زمنيًا: الأعلى تطابقًا مع أبجديته يكسب
                    if (cnd.second > last.second) kept[kept.size - 1] = cnd
                } else kept.add(cnd)
            }
            val out = ArrayList<Seg>(); for (k in kept) out.add(k.first)
            val took = System.currentTimeMillis() - t0
            log("🌙🌙 مونشاين ×2: " + "%.0f".format(durSec) + "ث صوت ← " + took / 1000 + "ث · " + out.size + " مقطع (" + m.lang + "+" + m2.lang + ")")
            return (m.lang + "+" + m2.lang) to out
        }
        if (MoonPlug.model2() != null && m2 == null) log("⚠ الموديل التاني مش منزّل — شغال بموديل واحد (نزّله من مركز الموديلات)")
        val r = t.transcribeWithoutStreaming(pcm, 16000)
        val out = ArrayList<Seg>()
        for (ln in (r?.lines ?: emptyList())) {
            val x = (ln.text ?: "").trim(); if (x.isEmpty() || AsrClean.isHallucination(x)) continue
            out.add(Seg(ln.startTime.toDouble(), (ln.startTime + ln.duration).toDouble(), x))
        }
        val took = System.currentTimeMillis() - t0
        log("🌙 مونشاين: " + "%.0f".format(durSec) + "ث صوت ← " + took / 1000 + "ث (" + "%.1f".format(durSec * 1000.0 / took.coerceAtLeast(1)) + "× سرعة) · " + out.size + " مقطع")
        return m.lang to out
    }
    override fun translate(texts: List<String>, srcLang: String, dialect: String, log: (String) -> Unit): List<String?> {
        val dual = MoonPlug.model2Active() != null   // (v1569) وضع اللغتين: المصدر تلقائي لأن النصوص مختلطة
        if (!dual && MoonPlug.activeModel().lang == "ar") { log("ℹ موديل عربي: التفريغ بس من غير ترجمة"); return texts }
        // (v1695 — بطلب علي ١٠:٢٨م) الترجمة عبر الموزّع المركزي: المترجم اختيار معلن (جوجل/ML Kit أوفلاين/محرك مفاتيح) — مفيش مسار جوجل صامت جوه المحرك
        return TrRouter.translate(texts, if (dual) "auto" else MoonPlug.activeModel().lang, log, MoonPlug.id)
    }
    override fun onClose() { tr = null; trPath = ""; tr2 = null; tr2Path = "" }
}
