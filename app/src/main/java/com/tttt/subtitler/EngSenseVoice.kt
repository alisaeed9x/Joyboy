package com.tttt.subtitler

import java.io.File

/** جسر JNI للجسر الأصلي svbridge (صغير وجوه الـAPK) — بيفتح مكتبات sherpa-onnx المنزّلة من مركز الموديلات. الاسم مرتبط بأسماء دوال C++، ماينفعش يتغيّر */
object SvLib {
    @Volatile var loaded = false; private set
    @Volatile private var tried = false
    /** التحميل كسول ومأجّل: ممنوع يحصل وقت فتح التطبيق */
    @Synchronized fun ensure(): Boolean { if (!tried) { tried = true; try { System.loadLibrary("svbridge"); loaded = true } catch (_: Throwable) {} }; return loaded }
    @JvmStatic external fun nLoad(libDir: String, model: String, tokens: String, vad: String, lang: String, threads: Int): Long
    @JvmStatic external fun nFree(h: Long)
    @JvmStatic external fun nRun(h: Long, pcm: FloatArray): String
    @JvmStatic external fun nProgress(): Int
    @JvmStatic external fun nLastErr(): String
}

/**
 * (v1570) 🗣 محرك سينس فويس (SenseVoice-Small عبر sherpa-onnx): تفريغ على الجهاز متعدد اللغات — إنجليزي/ياباني/كوري/صيني/كانتوني — وكل مقطع بيكتشف لغته لوحده، + ترجمة جوجل المجانية للعربي.
 * قرار علي: حجم البرنامج مايزيدش — المكتبات الأصلية (sherpa-onnx + onnxruntime) والموديل كلهم بيتنزّلوا اختياري من مركز الموديلات، والـAPK فيه جسر صغير بس (كيلوبايتات).
 * المكتبات مستضافة كرليز plugins-v1 على مستودع Joyboy (Apache-2.0)، والموديل من HuggingFace. بيظهر بس على arm64/armv7. مفاتيحه e.sense.*. ما اتجرّبش على جهاز.
 */
object SensePlug : EnginePlug {
    override val id = "sense"
    override val nameAr = "سينس فويس"
    override val icon = "🗣"
    override val color: Int get() = 0xFF00897B.toInt()
    override val modeWav = "s_wav"
    override val modeAac = "s_aac"
    override val modeTxOnly = "s_only"
    override val caps = EngineCaps(translates = true, transcribeOnly = true)
    override val speedPresets = emptyList<SpeedPreset>()
    val cfg: EngineCfg = EngineCfg("sense")
    override val keys: EngineKeys = object : EngineKeys {
        override fun all(): List<String> = emptyList()
        override fun add(k: String): Boolean = false
        override fun summary(): String = "من غير مفاتيح — على الجهاز"
    }
    override val needsKey: Boolean get() = false
    override fun keysReady(): Boolean = true

    /** المعمارية المدعومة للجهاز (مكتباتنا الأصلية متاحة لـ arm64 و armv7 بس) */
    fun deviceAbi(): String? = try { android.os.Build.SUPPORTED_ABIS?.firstOrNull { it == "arm64-v8a" || it == "armeabi-v7a" } } catch (_: Throwable) { null }
    fun available(): Boolean = deviceAbi() != null

    const val LIBS_ID = "sense-libs2"   // (v1579) مجلد جديد: المكتبات القديمة على الجهاز (ORT ناقص OrtGetApiBase) كانت بتفضل «جاهزة» ومابتتنزّلش تاني
    const val MODEL_ID = "sense-model"
    const val VAD_ID = "sense-vad"
    const val MODEL_FILE = "model.int8.onnx"
    const val TOKENS_FILE = "tokens.txt"
    const val VAD_FILE = "silero_vad.onnx"
    private const val LIBS_URL = "https://github.com/alisaeed9x/Joyboy/releases/download/plugins-v1/"
    private const val MODEL_URL = "https://huggingface.co/csukuangfj/sherpa-onnx-sense-voice-zh-en-ja-ko-yue-2024-07-17/resolve/main/"
    private const val VAD_URL = "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/silero_vad.onnx"
    const val LICENSE = "Apache-2.0 (sherpa-onnx / SenseVoice) — حر"

    val langIds = listOf("", "en", "ja", "ko", "zh", "yue")
    private val langLabels = listOf("تلقائي — كل مقطع بيكتشف لغته", "إنجليزي", "ياباني", "كوري", "صيني مندرين", "كانتوني")

    fun libsDir(): File? = ModelDl.byId(LIBS_ID)?.let { ModelDl.ready(it) }
    fun modelDir(): File? = ModelDl.byId(MODEL_ID)?.let { ModelDl.ready(it) }
    fun vadFile(): File? = ModelDl.byId(VAD_ID)?.let { ModelDl.ready(it) }?.let { File(it, VAD_FILE) }
    fun langHint(): String = langIds.getOrNull(cfg.int("lang", 0)) ?: ""

    /** الملفات الناقصة (مكتبات/موديل) — كاشف الصمت بيتنزّل تلقائي مع أول تشغيل */
    override fun modelMissing(): Boolean = available() && (libsDir() == null || modelDir() == null)
    override fun modelName(): String = "SenseVoice Small (~230MB + مكتبات ~27MB)"
    override fun localModelItems(): List<Pair<String, Boolean>> = listOf(
        "🗣 موديل سينس فويس (~230MB)" to (modelDir() != null),
        "⚙ مكتبات التشغيل (" + (if (deviceAbi() == "arm64-v8a") "~27" else "~19") + "MB)" to (libsDir() != null))
    override fun needModel(act: android.app.Activity): Boolean {
        if (!modelMissing()) return false
        return KitModelAsk.ask(act, "ملفات سينس فويس (مكتبات + موديل) لسه منزّلاش.")
    }

    override val choices = listOf(
        EngineChoice("lang", "🗣 لغة الكلام", "تلقائي بيكتشف لغة كل مقطع لوحده — مناسب للفيديو اللي فيه أكتر من لغة", "اللغات المدعومة: إنجليزي/ياباني/كوري/صيني/كانتوني بس — اللغات التانية هتطلع غلط", 0,
            langLabels, langLabels, langLabels.map { "🗣 لغة الكلام: $it" }))

    override fun settingsSection(act: android.app.Activity, ui: Ui, th: Theme): EngineSettingsUi =
        KitLocalSettings(act, ui, th, this, "🗣 سينس فويس", "تفريغ على الجهاز متعدد اللغات (إنجليزي/ياباني/كوري/صيني/كانتوني) من غير نت ولا مفاتيح — كل مقطع بيكتشف لغته لوحده. المكتبات والموديل بتتنزّل اختياري من مركز الموديلات فحجم البرنامج نفسه مايزيدش.")
    override fun attach() {
        val abi = deviceAbi() ?: return
        try {
            try { ModelDl.dir(ModelDl.Entry("sense-libs-old", "", "", 0, "", "", "sense-libs", emptyList())).deleteRecursively() } catch (_: Throwable) {}   // (v1579) نسخة المكتبات القديمة
            val libsMb = if (abi == "arm64-v8a") 27 else 19
            val secD = "تفريغ على الجهاز: متعدد اللغات — إنجليزي/ياباني/كوري/صيني/كانتوني"
            ModelDl.register(listOf(
                ModelDl.Entry(LIBS_ID, "🗣 سينس فويس (تفريغ على الجهاز — متعدد اللغات)", "⚙ مكتبات التشغيل ($abi)", libsMb,
                    "مكتبات sherpa-onnx + onnxruntime — بتتنزّل مرة واحدة ومش جوه البرنامج نفسه", LICENSE, "sense-libs2",
                    listOf(
                        ModelDl.Part(LIBS_URL + "libonnxruntime." + abi + ".so", "libonnxruntime.so", 14_000_000L),
                        ModelDl.Part(LIBS_URL + "libsherpa-onnx-c-api." + abi + ".so", "libsherpa-onnx-c-api.so", 3_000_000L)),
                    10, color, "", false, "🗣 سينس فويس", secD),
                ModelDl.Entry(MODEL_ID, "🗣 سينس فويس (تفريغ على الجهاز — متعدد اللغات)", "🗣 موديل SenseVoice Small", 229,
                    "موديل واحد بيفرّغ إنجليزي/ياباني/كوري/صيني/كانتوني ويكتشف لغة كل مقطع لوحده", LICENSE, "sense-model",
                    listOf(
                        ModelDl.Part(MODEL_URL + MODEL_FILE, MODEL_FILE, 200_000_000L),
                        ModelDl.Part(MODEL_URL + TOKENS_FILE, TOKENS_FILE, 50_000L)),
                    10, color, "", false, "🗣 سينس فويس", secD),
                ModelDl.Entry(VAD_ID, "🗣 سينس فويس (تفريغ على الجهاز — متعدد اللغات)", "🔇 كاشف الصمت (VAD)", 3,
                    "ملف صغير بيقطّع الكلام عن الصمت والموسيقى — أسرع واكتشاف لغة أدق لكل مقطع. بيتنزّل لوحده", "MIT (Silero) — حر", "sense-vad",
                    listOf(ModelDl.Part(VAD_URL, VAD_FILE, 500_000L)),
                    10, color, "", false, "🗣 سينس فويس", secD)))
        } catch (t: Throwable) { LogStore.err("Sense:attach", t) }
    }
    override fun createSession(a: EngineSessionArgs): EngineBackend = SenseEngine(a.conf, a.openSource, a.store, a.host)
}

class SenseEngine(conf: Conf, openSource: () -> AudioSource, store: Store?, host: Host) : SimpleEngine(conf, openSource, store, host, "sense") {
    override fun langLock(): Boolean = false   // كل مقطع بيكتشف لغته لوحده — مفيش تثبيت لغة للجلسة
    @Volatile private var h = 0L
    @Volatile private var hKey = ""
    override fun chunkSec(): Int = 30
    override fun notReady(): String? {
        if (!SensePlug.available()) return "سينس فويس مش مدعوم على جهازك (محتاج معالج ARM)"
        if (SensePlug.libsDir() == null) return "مكتبات سينس فويس لسه منزّلاش — نزّلها من «المزيد ← مركز الموديلات»"
        if (SensePlug.modelDir() == null) return "موديل سينس فويس لسه منزّلش — نزّله من «المزيد ← مركز الموديلات»"
        return null
    }
    private fun ctx(libDir: String, model: String, tokens: String, vad: String, lang: String, threads: Int): Long {
        val key = "$libDir|$model|$vad|$lang"
        if (h != 0L && hKey == key) return h
        if (h != 0L) { try { SvLib.nFree(h) } catch (_: Throwable) {}; h = 0L }
        if (!SvLib.ensure()) throw FatalEngineErr("سينس فويس: مكتبة الجسر مش متاحة على جهازك")
        h = SvLib.nLoad(libDir, model, tokens, vad, lang, threads); hKey = key
        if (h == 0L) {
            val err = SvLib.nLastErr()
            if (err.contains("dlopen") || err.contains("فشل فتح") || err.contains("رمز ناقص")) {   // (v1579) مكتبات قديمة/تالفة: الإعادة مالهاش فايدة (كانت 3 مرات بنفس الخطأ) — بنمسحها ونطلب تنزيلها تاني
                try { ModelDl.byId(SensePlug.LIBS_ID)?.let { ModelDl.delete(it) } } catch (_: Throwable) {}
                throw FatalEngineErr("مكتبات سينس فويس تالفة أو من نسخة قديمة — اتمسحت. نزّلها تاني من «المزيد ← مركز الموديلات» وجرّب تاني. السبب: " + err.take(200))
            }
            throw java.io.IOException("فشل تحميل سينس فويس: " + err.take(160))
        }
        return h
    }
    override fun transcribe(wav: ByteArray, durSec: Double, lang: String, log: (String) -> Unit): Pair<String, List<Seg>> {
        val libs = SensePlug.libsDir() ?: throw FatalEngineErr("مكتبات سينس فويس مش منزّلة")
        val mdir = SensePlug.modelDir() ?: throw FatalEngineErr("موديل سينس فويس مش منزّل")
        val pcm = AsrClean.pcm(wav) ?: throw java.io.IOException("صيغة الصوت مش مدعومة")
        var vadPath = SensePlug.vadFile()?.path ?: ""
        if (vadPath.isEmpty()) {   // كاشف الصمت بيتنزّل لوحده في الخلفية — المقطع ده هيتفرّغ كقطعة واحدة
            ModelDl.byId(SensePlug.VAD_ID)?.let { if (!ModelDl.state(it.id).running) ModelDl.start(it) }
            vadPath = SensePlug.vadFile()?.path ?: ""
        }
        val manual = SensePlug.langHint()
        val thr = (Runtime.getRuntime().availableProcessors() - 1).coerceIn(2, 4)
        val t0 = System.currentTimeMillis()
        log("🗣 بدأ التفريغ (سينس فويس): " + "%.0f".format(durSec) + "ث صوت · " + thr + " خيوط" + (if (manual.isNotEmpty()) " · لغة مفروضة: $manual" else ""))
        val c = ctx(libs.path, File(mdir, SensePlug.MODEL_FILE).path, File(mdir, SensePlug.TOKENS_FILE).path, vadPath, manual, thr)
        val hb = java.util.concurrent.atomic.AtomicBoolean(false)
        Thread { try { while (!hb.get()) { Thread.sleep(20_000L); if (hb.get()) break; log("🗣 لسه بيفرّغ · تقدم " + SvLib.nProgress() + "٪") } } catch (_: Throwable) {} }.apply { isDaemon = true; start() }
        val raw = try { SvLib.nRun(c, pcm) } finally { hb.set(true) }
        if (raw.startsWith("ERR")) throw java.io.IOException("سينس فويس فشل: " + raw.take(60))
        val out = ArrayList<Seg>()
        val langCount = HashMap<String, Int>()
        for (ln in raw.split("\n")) {
            val p = ln.split("\t", limit = 4)
            if (p.size < 4) continue
            val t = p[3].trim(); if (t.isEmpty()) continue
            if (AsrClean.isHallucination(t)) continue
            if (p[2].isNotBlank()) langCount[p[2]] = (langCount[p[2]] ?: 0) + 1
            out.add(Seg((p[0].toDoubleOrNull() ?: 0.0) / 1000.0, (p[1].toDoubleOrNull() ?: 0.0) / 1000.0, t))
        }
        val dl = langCount.maxByOrNull { it.value }?.key ?: ""
        val took = System.currentTimeMillis() - t0
        log("🗣 سينس فويس: " + "%.0f".format(durSec) + "ث صوت ← " + took / 1000 + "ث (" + "%.1f".format(durSec * 1000.0 / took.coerceAtLeast(1)) + "× سرعة) · " + out.size + " مقطع" + (if (langCount.isNotEmpty()) " · اللغات: " + langCount.entries.joinToString { it.key + "×" + it.value } else ""))
        return dl to out
    }
    override fun translate(texts: List<String>, srcLang: String, dialect: String, log: (String) -> Unit): List<String?> {
        log("🌍 ترجمة جوجل المجانية (فصحى): " + texts.size + " جملة")
        return GFreeTr.translate(texts, "ar", srcLang.ifBlank { "auto" })
    }
    override fun onClose() { if (h != 0L) { try { SvLib.nFree(h) } catch (_: Throwable) {}; h = 0L; hKey = "" } }
}
