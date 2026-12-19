package com.tttt.subtitler

import java.io.File

/** جسر JNI لمحرك التفريغ العربي: نفس الجسر الأصلي svbridge ونفس مكتبات sherpa-onnx المنزّلة، بس بإعداد موديلات transducer/whisper. الاسم مرتبط بأسماء دوال C++ */
object ArLib {
    @Volatile var loaded = false; private set
    @Volatile private var tried = false
    @Synchronized fun ensure(): Boolean { if (!tried) { tried = true; try { System.loadLibrary("svbridge"); loaded = true } catch (_: Throwable) {} }; return loaded }
    /** kind: 1 = NeMo transducer (m1 encoder · m2 decoder · m3 joiner) · 2 = Whisper (m1 encoder · m2 decoder) */
    @JvmStatic external fun nLoad(libDir: String, kind: Int, m1: String, m2: String, m3: String, tokens: String, vad: String, lang: String, threads: Int): Long
    @JvmStatic external fun nFree(h: Long)
    @JvmStatic external fun nRun(h: Long, pcm: FloatArray): String
    @JvmStatic external fun nProgress(): Int
    @JvmStatic external fun nLastErr(): String
}

/**
 * (v2103) 🎙 محرك التفريغ العربي بلهجات على الجهاز (sherpa-onnx): موديلين اختياريين بيتنزّلوا من مركز الموديلات زي باقي الإضافات —
 * ① Drone Transcripter 4 Mini (مصري، سريع) ② Whisper-small dialectal v2 (13 لهجة، أبطأ). الـAPK مابيزيدش: الجسر الأصلي الصغير موجود أصلًا،
 * والمكتبات والموديلات بتتنزّل اختياري. من غير مفاتيح ولا نت. مفاتيحه e.arasr.*. ما اتجرّبش على جهاز.
 */
object ArasrPlug : EnginePlug {
    override val id = "arasr"
    override val nameAr = "تفريغ عربي (لهجات)"
    override val icon = "🎙"
    override val color: Int get() = 0xFFC2185B.toInt()
    override val modeWav = "ar_wav"
    override val modeAac = "ar_aac"
    override val modeTxOnly = "ar_only"
    override val caps = EngineCaps(translates = true, transcribeOnly = true, onDevice = true, usesRouter = true)
    override val speedPresets = emptyList<SpeedPreset>()
    val cfg: EngineCfg = EngineCfg("arasr")
    override val keys: EngineKeys = object : EngineKeys {
        override fun all(): List<String> = emptyList()
        override fun add(k: String): Boolean = false
        override fun summary(): String = "من غير مفاتيح — على الجهاز"
    }
    override val needsKey: Boolean get() = false
    override fun keysReady(): Boolean = true

    fun deviceAbi(): String? = try { android.os.Build.SUPPORTED_ABIS?.firstOrNull { it == "arm64-v8a" || it == "armeabi-v7a" } } catch (_: Throwable) { null }
    fun available(): Boolean = deviceAbi() != null

    const val LIBS_ID = "arasr-libs"
    const val DRONE_ID = "arasr-drone"
    const val WHISPER_ID = "arasr-whisper"
    const val VAD_ID = "arasr-vad"
    const val VAD_FILE = "silero_vad.onnx"
    const val TOKENS_FILE = "tokens.txt"
    private const val LIBS_URL = "https://github.com/alisaeed9x/Joyboy/releases/download/plugins-v1/"
    private const val DRONE_URL = "https://huggingface.co/AbdelrhmanX2/drone-transcripter-4-mini/resolve/main/onnx/"
    private const val WHISPER_URL = "https://huggingface.co/pantinor/sherpa-whisper-small-arabic-dialectal-v2/resolve/main/"
    private const val VAD_URL = "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/silero_vad.onnx"
    const val DRONE_LICENSE = "CC-BY-4.0 — Drone Academy (AbdelrhmanX2/drone-transcripter-4-mini)، متعدّل من NVIDIA FastConformer Arabic (CC-BY-4.0)"
    const val WHISPER_LICENSE = "Apache-2.0 — OpenAI Whisper small، فاين-تيون oddadmix (whisper-small-arabic-dialectal-v2)، تحويل sherpa-onnx بواسطة pantinor"
    const val LIBS_LICENSE = "Apache-2.0 (sherpa-onnx / onnxruntime) — حر"

    /** اختيار الموديل: 0 = Drone (مصري، سريع) · 1 = Whisper-small dialectal (13 لهجة) */
    fun modelPick(): Int = cfg.int("model", 0).coerceIn(0, 1)
    private fun pickId(): String = if (modelPick() == 1) WHISPER_ID else DRONE_ID

    fun libsDir(): File? = ModelDl.byId(LIBS_ID)?.let { ModelDl.ready(it) }
    fun modelDir(): File? = ModelDl.byId(pickId())?.let { ModelDl.ready(it) }
    fun vadFile(): File? = ModelDl.byId(VAD_ID)?.let { ModelDl.ready(it) }?.let { File(it, VAD_FILE) }

    override fun modelMissing(): Boolean = available() && (libsDir() == null || modelDir() == null)
    override fun modelName(): String = if (modelPick() == 1) "Whisper-small لهجات (~376MB + مكتبات ~27MB)" else "Drone Transcripter 4 Mini مصري (~120MB + مكتبات ~27MB)"
    override fun localModelItems(): List<Pair<String, Boolean>> = listOf(
        "🇪🇬 Drone مصري سريع (~120MB)" to (ModelDl.isReady(DRONE_ID)),
        "🌍 Whisper-small لهجات (~376MB)" to (ModelDl.isReady(WHISPER_ID)),
        "⚙ مكتبات التشغيل (" + (if (deviceAbi() == "arm64-v8a") "~27" else "~19") + "MB)" to (libsDir() != null))
    override fun needModel(act: android.app.Activity): Boolean {
        if (!modelMissing()) return false
        return KitModelAsk.ask(act, "تفريغ عربي (لهجات)", listOf(LIBS_ID, pickId()).filter { !ModelDl.isReady(it) })
    }

    override val choices = listOf(
        EngineChoice("model", "🎙 الموديل", "Drone: مصري وسريع (حوالي 115 مليون بارامتر) — ممتاز على المحاضرات والكلام الواضح",
            "Whisper-small لهجات: 13 لهجة عربية بس أبطأ وأتقل — الموديل اللي مش منزّل بتنزّله من «المزيد ← مركز الموديلات»", 0,
            listOf("Drone — مصري سريع", "Whisper-small — كل اللهجات"), listOf("Drone", "Whisper"),
            listOf("🎙 الموديل: Drone — مصري سريع", "🎙 الموديل: Whisper-small — كل اللهجات")))

    override fun settingsSection(act: android.app.Activity, ui: Ui, th: Theme): EngineSettingsUi =
        KitLocalSettings(act, ui, th, this, "🎙 تفريغ عربي (لهجات)", "تفريغ على الجهاز للعربي بلهجاته من غير نت ولا مفاتيح. الموديلات والمكتبات بتتنزّل اختياري من مركز الموديلات فحجم البرنامج نفسه مايزيدش. Drone بيطلّع النص من غير علامات ترقيم.")

    override fun attach() {
        val abi = deviceAbi() ?: return
        try {
            val libsMb = if (abi == "arm64-v8a") 27 else 19
            val secD = "تفريغ على الجهاز للعربي بلهجاته — Drone (مصري سريع) أو Whisper-small (كل اللهجات)"
            val sec = "🇪🇬 تفريغ عربي (لهجات)"
            val g = "🎙 تفريغ عربي (لهجات — على الجهاز)"
            ModelDl.register(listOf(
                ModelDl.Entry(LIBS_ID, g, "⚙ مكتبات التشغيل ($abi)", libsMb,
                    "مكتبات sherpa-onnx + onnxruntime — بتتنزّل مرة واحدة ومش جوه البرنامج نفسه", LIBS_LICENSE, "arasr-libs",
                    listOf(
                        ModelDl.Part(LIBS_URL + "libonnxruntime." + abi + ".so", "libonnxruntime.so", 14_000_000L),
                        ModelDl.Part(LIBS_URL + "libsherpa-onnx-c-api." + abi + ".so", "libsherpa-onnx-c-api.so", 3_000_000L)),
                    41, color, "", false, sec, secD, stage = "runtime"),
                ModelDl.Entry(DRONE_ID, g, "🇪🇬 Drone Transcripter 4 Mini (مصري — سريع)", 120,
                    "115 مليون بارامتر متدرّب على حوالي 967 ساعة كلام مصري — سريع وبيناسب المحاضرات والكلام الواضح. من غير ترقيم", DRONE_LICENSE, "arasr-drone",
                    listOf(
                        ModelDl.Part(DRONE_URL + "encoder.int8.onnx", "encoder.int8.onnx", 40_000_000L),
                        ModelDl.Part(DRONE_URL + "decoder.int8.onnx", "decoder.int8.onnx", 200_000L),
                        ModelDl.Part(DRONE_URL + "joiner.int8.onnx", "joiner.int8.onnx", 100_000L),
                        ModelDl.Part(DRONE_URL + "tokens.txt", TOKENS_FILE, 5_000L)),
                    41, color, "", true, sec, secD, langs = "ar", stage = "asr"),
                ModelDl.Entry(WHISPER_ID, g, "🌍 Whisper-small لهجات عربية (13 لهجة)", 376,
                    "Whisper-small متدرّب على 13 لهجة عربية — أبطأ وأتقل من Drone بس بيغطي اللهجات التانية", WHISPER_LICENSE, "arasr-whisper",
                    listOf(
                        ModelDl.Part(WHISPER_URL + "encoder.int8.onnx", "encoder.int8.onnx", 50_000_000L),
                        ModelDl.Part(WHISPER_URL + "decoder.int8.onnx", "decoder.int8.onnx", 100_000_000L),
                        ModelDl.Part(WHISPER_URL + "tokens.txt", TOKENS_FILE, 100_000L)),
                    41, color, "", false, sec, secD, langs = "ar", stage = "asr"),
                ModelDl.Entry(VAD_ID, g, "🔇 كاشف الصمت (VAD)", 3,
                    "ملف صغير بيقطّع الكلام عن الصمت والموسيقى — أسرع وأدق. بيتنزّل لوحده", "MIT (Silero) — حر", "arasr-vad",
                    listOf(ModelDl.Part(VAD_URL, VAD_FILE, 500_000L)),
                    41, color, "", false, sec, secD, tool = "audio", stage = "vad")))
        } catch (t: Throwable) { LogStore.err("Arasr:attach", t) }
    }
    override fun createSession(a: EngineSessionArgs): EngineBackend = ArasrEngine(a.conf, a.openSource, a.store, a.host)
}

class ArasrEngine(conf: Conf, openSource: () -> AudioSource, store: Store?, host: Host) : SimpleEngine(conf, openSource, store, host, "arasr") {
    @Volatile private var h = 0L
    @Volatile private var hKey = ""
    override fun chunkSec(): Int = 30
    override fun notReady(): String? {
        if (!ArasrPlug.available()) return "التفريغ العربي مش مدعوم على جهازك (محتاج معالج ARM)"
        if (ArasrPlug.libsDir() == null) return "مكتبات التفريغ العربي لسه منزّلاش — نزّلها من «المزيد ← مركز الموديلات»"
        if (ArasrPlug.modelDir() == null) return "موديل التفريغ العربي لسه منزّلش — نزّله من «المزيد ← مركز الموديلات»"
        return null
    }
    private fun ctx(libDir: String, kind: Int, m1: String, m2: String, m3: String, tokens: String, vad: String, threads: Int): Long {
        val key = "$libDir|$kind|$m1|$vad"
        if (h != 0L && hKey == key) return h
        if (h != 0L) { try { ArLib.nFree(h) } catch (_: Throwable) {}; h = 0L }
        if (!ArLib.ensure()) throw FatalEngineErr("التفريغ العربي: مكتبة الجسر مش متاحة على جهازك")
        h = ArLib.nLoad(libDir, kind, m1, m2, m3, tokens, vad, "ar", threads); hKey = key
        if (h == 0L) {
            val err = ArLib.nLastErr()
            if (err.contains("dlopen") || err.contains("فشل فتح") || err.contains("رمز ناقص")) {   // مكتبات قديمة/تالفة: الإعادة مالهاش فايدة — بنمسحها ونطلب تنزيلها تاني
                try { ModelDl.byId(ArasrPlug.LIBS_ID)?.let { ModelDl.delete(it) } } catch (_: Throwable) {}
                throw FatalEngineErr("مكتبات التفريغ العربي تالفة أو من نسخة قديمة — اتمسحت. نزّلها تاني من «المزيد ← مركز الموديلات» وجرّب تاني. السبب: " + err.take(200))
            }
            throw java.io.IOException("فشل تحميل موديل التفريغ العربي: " + err.take(160))
        }
        return h
    }
    override fun transcribe(wav: ByteArray, durSec: Double, lang: String, log: (String) -> Unit): Pair<String, List<Seg>> {
        val libs = ArasrPlug.libsDir() ?: throw FatalEngineErr("مكتبات التفريغ العربي مش منزّلة")
        val mdir = ArasrPlug.modelDir() ?: throw FatalEngineErr("موديل التفريغ العربي مش منزّل")
        val pcm = AsrClean.pcm(wav) ?: throw java.io.IOException("صيغة الصوت مش مدعومة")
        var vadPath = ArasrPlug.vadFile()?.path ?: ""
        if (vadPath.isEmpty()) {   // كاشف الصمت بيتنزّل لوحده في الخلفية — المقطع ده هيتفرّغ كقطعة واحدة
            ModelDl.byId(ArasrPlug.VAD_ID)?.let { if (!ModelDl.state(it.id).running) ModelDl.start(it) }
            vadPath = ArasrPlug.vadFile()?.path ?: ""
        }
        val whisper = ArasrPlug.modelPick() == 1
        val thr = (Runtime.getRuntime().availableProcessors() - 1).coerceIn(2, 4)
        val nm = if (whisper) "Whisper-small" else "Drone"
        val t0 = System.currentTimeMillis()
        log("🎙 بدأ التفريغ ($nm): " + "%.0f".format(durSec) + "ث صوت · " + thr + " خيوط")
        val tok = File(mdir, ArasrPlug.TOKENS_FILE).path
        val c = if (whisper) ctx(libs.path, 2, File(mdir, "encoder.int8.onnx").path, File(mdir, "decoder.int8.onnx").path, "", tok, vadPath, thr)
                else ctx(libs.path, 1, File(mdir, "encoder.int8.onnx").path, File(mdir, "decoder.int8.onnx").path, File(mdir, "joiner.int8.onnx").path, tok, vadPath, thr)
        val hb = java.util.concurrent.atomic.AtomicBoolean(false)
        Thread { try { while (!hb.get()) { Thread.sleep(20_000L); if (hb.get()) break; log("🎙 لسه بيفرّغ · تقدم " + ArLib.nProgress() + "٪") } } catch (_: Throwable) {} }.apply { isDaemon = true; start() }
        val raw = try { ArLib.nRun(c, pcm) } finally { hb.set(true) }
        if (raw.startsWith("ERR")) throw java.io.IOException("التفريغ العربي فشل: " + raw.take(60))
        val out = ArrayList<Seg>()
        for (ln in raw.split("\n")) {
            val p = ln.split("\t", limit = 4)
            if (p.size < 4) continue
            val t = p[3].trim(); if (t.isEmpty()) continue
            if (AsrClean.isHallucination(t)) continue
            out.add(Seg((p[0].toDoubleOrNull() ?: 0.0) / 1000.0, (p[1].toDoubleOrNull() ?: 0.0) / 1000.0, t))
        }
        val took = System.currentTimeMillis() - t0
        log("🎙 " + nm + ": " + "%.0f".format(durSec) + "ث صوت ← " + took / 1000 + "ث (" + "%.1f".format(durSec * 1000.0 / took.coerceAtLeast(1)) + "× سرعة) · " + out.size + " مقطع")
        return "ar" to out
    }
    override fun translate(texts: List<String>, srcLang: String, dialect: String, log: (String) -> Unit): List<String?> {
        return TrRouter.translate(texts, srcLang.ifBlank { "ar" }, log, "arasr")   // الترجمة عبر الموزّع المركزي: المترجم اختيار معلن
    }
    override fun onClose() { if (h != 0L) { try { ArLib.nFree(h) } catch (_: Throwable) {}; h = 0L; hKey = "" } }
}
