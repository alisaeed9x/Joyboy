package com.tttt.subtitler

import java.io.File

/** جسر JNI لـ whisper.cpp (المكتبة subwhisper بتتبني على arm64 بس). الاسم مرتبط بأسماء دوال C++، ماينفعش يتغيّر */
object WhisperLib {
    @Volatile var loaded = false; private set
    @Volatile private var tried = false
    /** (v1536) التحميل كسول ومأجّل: ممنوع يحصل وقت فتح التطبيق (مكتبة أصلية غلط = موتة فورية مابتتصطادش) */
    @Synchronized fun ensure(): Boolean { if (!tried) { tried = true; try { System.loadLibrary("subwhisper"); loaded = true } catch (_: Throwable) {} }; return loaded }
    @JvmStatic external fun nInit(path: String): Long
    @JvmStatic external fun nFree(h: Long)
    @JvmStatic external fun nVad(path: String)
    @JvmStatic external fun nProgress(): Int
    @JvmStatic external fun nRun(h: Long, pcm: FloatArray, threads: Int, lang: String, prompt: String, slot: Int): ByteArray
}

/**
 * (v1532) 📴 محرك ويشبر: تفريغ whisper.cpp على الجهاز (من غير نت ولا مفتاح) + ترجمة جوجل المجانية للعربي (فصحى بس).
 * مفاتيحه e.whisper.* وموديلاته في مركز الموديلات (ModelDl). بيظهر بس لو المكتبة اتحمّلت (arm64) — غير كده مخفي تمامًا. ما اتجرّبش على جهاز.
 */
object WhisperPlug : EnginePlug {
    override val id = "whisper"
    override val nameAr = "ويشبر"
    override val icon = "📴"
    override val color: Int get() = 0xFF1E88E5.toInt()
    override val modeWav = "w_wav"
    override val modeAac = "w_aac"
    override val modeTxOnly = "w_only"
    override val caps = EngineCaps(translates = true, transcribeOnly = true)
    override val speedPresets = emptyList<SpeedPreset>()
    val cfg: EngineCfg = EngineCfg("whisper")
    override val keys: EngineKeys = object : EngineKeys {
        override fun all(): List<String> = emptyList()
        override fun add(k: String): Boolean = false
        override fun summary(): String = "من غير مفاتيح — على الجهاز"
    }
    override val needsKey: Boolean get() = false
    override fun keysReady(): Boolean = true
    /** المحرك متاح بس لو المكتبة الأصلية اتحمّلت */
    fun available(): Boolean = try { android.os.Build.SUPPORTED_64_BIT_ABIS?.isNotEmpty() == true } catch (_: Throwable) { false }

    class M(val id: String, val label: String, val file: String, val mb: Int, val note: String)
    val models = listOf(
        M("tiny", "🚀 tiny", "ggml-tiny-q5_1.bin", 31, "الأسرع بكتير — دقته أقل. للتجربة وللأجهزة الضعيفة"),
        M("base", "⚡ base", "ggml-base-q5_1.bin", 60, "⭐ الأساسي — سريع وخفيف، مناسب لأغلب الفيديوهات الواضحة"),
        M("small", "⚖ small", "ggml-small-q5_1.bin", 185, "أدق ومتوازن — أحسن للهجات والكلام المزدحم"),
        M("medium", "🎯 medium", "ggml-medium-q5_0.bin", 520, "الأدق — بطيء وبياخد رام كتير، مش لأي موبايل"),
        M("turbo", "🏆 large-v3-turbo", "ggml-large-v3-turbo-q5_0.bin", 547, "الأقوى للياباني والإنجليزي — أسرع من medium. تقيل على الرام"))
    private const val BASE_URL = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/"
    const val VAD_FILE = "ggml-silero-v5.1.2.bin"
    const val VAD_URL = "https://huggingface.co/ggml-org/whisper-vad/resolve/main/" + VAD_FILE
    fun entryId(m: M) = "whisper-" + m.id
    const val VAD_ID = "whisper-vad"
    val langIds = listOf("", "en", "ar", "fr", "es", "tr", "ko", "ja", "zh", "ru", "de", "it", "hi", "fa", "ur", "multi")   // (v1568) multi = فيديو بلغتين أو أكتر: اكتشاف لكل مقطع
    private val langLabels = listOf("تلقائي", "إنجليزي", "عربي", "فرنساوي", "إسباني", "تركي", "كوري", "ياباني", "صيني", "روسي", "ألماني", "إيطالي", "هندي", "فارسي", "أوردو", "متعدد (لغتين أو أكتر)")

    fun model(): M = models.getOrNull(cfg.int("model", 1)) ?: models[1]
    fun modelFile(m: M = model()): File? { val d = ModelDl.byId(entryId(m))?.let { ModelDl.ready(it) } ?: return null; return File(d, m.file) }
    /** (v1566) الموديل الفعلي الشغّال: المختار لو منزّل، وإلا أول موديل منزّل — بيمنع فحص «بيز مش متنزّل» الغلط لما تكون منزّل tiny/small من غير ما تختارهم */
    fun activeModel(): M {
        val sel = model()
        if (modelFile(sel) != null) return sel
        return models.firstOrNull { modelFile(it) != null } ?: sel
    }
    /** (v1548) بدء ترجمة من غير موديل منزّل: سؤال واضح بيفتح مركز الموديلات */
    override fun modelMissing(): Boolean = available() && modelFile(activeModel()) == null   // (v1566) الفحص على الموديل الفعلي بعد الرجوع لأي موديل منزّل
    override fun modelName(): String = activeModel().label   // (v1566) الموديل الشغّال فعلًا بعد الرجوع
    override fun localModelItems(): List<Pair<String, Boolean>> = models.map { (it.label + " (~" + it.mb + "MB)") to (modelFile(it) != null) }   // (v1566) اختيار الموديل من شيت المشغّل
    override fun needModel(act: android.app.Activity): Boolean {
        if (!modelMissing()) return false
        return KitModelAsk.ask(act, "موديل ويشبر " + model().label + " لسه منزّلش.")
    }

    override val choices = listOf(
        EngineChoice("model", "🧠 موديل ويشبر", "الموديل لازم يكون منزّل من «مركز الموديلات» في صفحة المزيد", "الأكبر أدق لكن أبطأ وياخد رام أكتر", 1,
            models.map { it.label + " (~" + it.mb + "MB)" }, models.map { it.label }, models.map { "🧠 موديل ويشبر: " + it.label }),
        EngineChoice("lang", "🗣 لغة الكلام", "تلقائي بيكتشف من أول مقاطع ويثبّت اللغة · متعدد بيكتشف كل مقطع لوحده", "لو الاكتشاف التلقائي غلط اختار اللغة يدوي — وللفيديو اللي فيه لغتين اختار متعدد", 0,
            langLabels, langLabels, langLabels.map { "🗣 لغة الكلام: $it" }))

    override fun settingsSection(act: android.app.Activity, ui: Ui, th: Theme): EngineSettingsUi =
        KitLocalSettings(act, ui, th, this, "🧠 ويشبر", "تفريغ على الجهاز من غير نت ولا مفاتيح — أدق لكن أثقل، ومحتاج موديل منزّل من مركز الموديلات.")   // (v1549)
    override fun attach() {
        if (!available()) return
        try {
            val secD = "تفريغ على الجهاز — أدق لكن أتقل · عربي ولغات كتير"
            val all = models.map { m -> ModelDl.Entry(entryId(m), "🎙 ويشبر (تفريغ على الجهاز)", m.label, m.mb, m.note, "MIT (OpenAI Whisper) — حر", "whisper-" + m.id, listOf(ModelDl.Part(BASE_URL + m.file, m.file, m.mb * 600_000L)),
                20, color, "جودة الموديل", m.id == "base", "📴 ويشبر", secD) } +
                ModelDl.Entry(VAD_ID, "🎙 ويشبر (تفريغ على الجهاز)", "🔇 كاشف الصمت (VAD)", 1, "ملف صغير بيتخطّى الصمت والموسيقى — أسرع وهلوسة أقل. بيتنزّل لوحده", "MIT (Silero) — حر", "whisper-vad", listOf(ModelDl.Part(VAD_URL, VAD_FILE, 500_000L)),
                    20, color, "", false, "📴 ويشبر", secD)   // (v1572) sub فاضي = بيظهر بعد مجموعة الجودة من غير عنوان (زي الرسمة المعتمدة)
            ModelDl.register(all)
            ModelDl.adopt(models.map { entryId(it) to it.file } + (VAD_ID to VAD_FILE), listOf("whisper"))
        } catch (t: Throwable) { LogStore.err("Whisper:attach", t) }
    }
    override fun createSession(a: EngineSessionArgs): EngineBackend = WhisperEngine(a.conf, a.openSource, a.store, a.host)
}

class WhisperEngine(conf: Conf, openSource: () -> AudioSource, store: Store?, host: Host) : SimpleEngine(conf, openSource, store, host, "whisper") {
    private val cfg = WhisperPlug.cfg
    override fun langLock(): Boolean = WhisperPlug.langIds.getOrNull(cfg.int("lang", 0)) != "multi"   // (v1568) «متعدد» = مفيش تثبيت لغة — كل مقطع بيكتشف لوحده
    @Volatile private var h = 0L
    @Volatile private var hPath = ""
    override fun chunkSec(): Int = 30
    override fun notReady(): String? {
        if (!WhisperPlug.available()) return "ويشبر مش مدعوم على جهازك (محتاج معالج 64-bit)"
        val m = WhisperPlug.activeModel()
        if (WhisperPlug.modelFile(m) == null) return "موديل ويشبر " + m.label + " لسه منزّلش — نزّله من «المزيد ← مركز الموديلات»"
        return null
    }
    private fun toFloats(b: ByteArray): FloatArray? {
        if (b.size < 46 || b[0] != 'R'.code.toByte()) return null
        val rate = (b[24].toInt() and 255) or ((b[25].toInt() and 255) shl 8) or ((b[26].toInt() and 255) shl 16)
        val ch = (b[22].toInt() and 255)
        if (rate != 16000 || ch != 1) return null
        val n = (b.size - 44) / 2
        if (n < 1600) return null
        val out = FloatArray(n)
        var o = 44
        for (i in 0 until n) { out[i] = ((b[o].toInt() and 255) or (b[o + 1].toInt() shl 8)).toShort() / 32768f; o += 2 }
        return out
    }
    private fun ctx(path: String): Long {
        if (h != 0L && hPath == path) return h
        if (h != 0L) { try { WhisperLib.nFree(h) } catch (_: Throwable) {}; h = 0L }
        if (!WhisperLib.ensure()) throw FatalEngineErr("ويشبر: المكتبة الأصلية مش متاحة على جهازك")
        h = WhisperLib.nInit(path); hPath = path
        if (h == 0L) throw java.io.IOException("فشل تحميل موديل ويشبر (رام ناقصة أو ملف تالف) — جرّب موديل أصغر أو نزّله تاني")
        return h
    }
    override fun transcribe(wav: ByteArray, durSec: Double, lang: String, log: (String) -> Unit): Pair<String, List<Seg>> {
        val am = WhisperPlug.activeModel()
        if (am != WhisperPlug.model()) log("🔀 الموديل المختار مش منزّل — شغّال بـ" + am.id + " المنزّل")
        val file = WhisperPlug.modelFile(am) ?: throw FatalEngineErr("موديل ويشبر مش منزّل")
        val pcm = toFloats(wav) ?: throw java.io.IOException("صيغة الصوت مش مدعومة")
        val vad = ModelDl.byId(WhisperPlug.VAD_ID)?.let { ModelDl.ready(it) }?.let { File(it, WhisperPlug.VAD_FILE).path } ?: ""
        if (vad.isEmpty()) ModelDl.byId(WhisperPlug.VAD_ID)?.let { if (!ModelDl.state(it.id).running) ModelDl.start(it) }
        try { WhisperLib.nVad(vad) } catch (_: Throwable) {}
        val manual = WhisperPlug.langIds.getOrNull(cfg.int("lang", 0)) ?: ""
        val useLang = if (manual == "multi") "" else manual.ifEmpty { lang }   // (v1568) متعدد: كل مقطع بيكتشف لغته لوحده
        val thr = (Runtime.getRuntime().availableProcessors() - 1).coerceIn(2, 4)
        val t0 = System.currentTimeMillis()
        log("📴 بدأ التفريغ (" + am.id + "): " + "%.0f".format(durSec) + "ث صوت · " + thr + " خيوط")
        val c = ctx(file.path)
        val hb = java.util.concurrent.atomic.AtomicBoolean(false)
        Thread { try { while (!hb.get()) { Thread.sleep(20_000L); if (hb.get()) break; log("📴 لسه بيفرّغ · تقدم " + WhisperLib.nProgress() + "٪") } } catch (_: Throwable) {} }.apply { isDaemon = true; start() }
        val raw = try { String(WhisperLib.nRun(c, pcm, thr, useLang, "", 0), Charsets.UTF_8) } finally { hb.set(true) }
        if (raw.startsWith("ERR")) throw java.io.IOException("ويشبر فشل: " + raw.take(60))
        var dl = ""
        val out = ArrayList<Seg>()
        for (ln in raw.split("\n")) {
            if (ln.startsWith("L\t")) { dl = ln.substring(2).trim(); continue }
            val p = ln.split("\t", limit = 5)
            if (p.size < 5) continue
            val t = p[4].trim(); if (t.isEmpty()) continue
            val ns = p[2].toDoubleOrNull() ?: 0.0; val lp = p[3].toDoubleOrNull() ?: 0.0
            if (ns >= 0.6 && lp < -1.0) continue
            if (AsrClean.isHallucination(t)) continue
            out.add(Seg((p[0].toDoubleOrNull() ?: 0.0) / 1000.0, (p[1].toDoubleOrNull() ?: 0.0) / 1000.0, t))
        }
        val took = System.currentTimeMillis() - t0
        log("📴 ويشبر: " + "%.0f".format(durSec) + "ث صوت ← " + took / 1000 + "ث (" + "%.1f".format(durSec * 1000.0 / took.coerceAtLeast(1)) + "× سرعة) · " + out.size + " مقطع" + (if (dl.isNotEmpty()) " · اللغة: $dl" else ""))
        return dl to out
    }
    override fun translate(texts: List<String>, srcLang: String, dialect: String, log: (String) -> Unit): List<String?> {
        log("🌍 ترجمة جوجل المجانية (فصحى): " + texts.size + " جملة")
        return GFreeTr.translate(texts, "ar", srcLang.ifBlank { "auto" })
    }
    override fun onClose() { if (h != 0L) { try { WhisperLib.nFree(h) } catch (_: Throwable) {}; h = 0L; hPath = "" } }
}
