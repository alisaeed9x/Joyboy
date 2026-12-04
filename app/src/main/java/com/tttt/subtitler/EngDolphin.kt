package com.tttt.subtitler

import java.io.File

/**
 * (v1684) 🐬 محرك دولفن (Dolphin CTC int8 عبر sherpa-onnx): تفريغ على الجهاز للعربي وكتير من لغات الشرق (ar,ja,ko,zh,yue,fa,ur,hi,id,th,vi,ru).
 * الموديل ملفين منفردين (model.int8.onnx + tokens.txt) من HuggingFace csukuangfj (ترخيص Apache-2.0 على كارت الموديل) — مفيش أرشيف ولا مكتبة جديدة.
 * بيستخدم نفس جسر JNI الجاهز (SvLib) بعلامة موديل «@dolphin». مكتباته نسخة لوحدها (ملف مستقل عن أي محرك تاني). ما اتجرّبش على جهاز.
 * بدون أزمنة داخل المقطع: التقطيع بالـVAD (لو نازل) وإلا مقطع واحد لكل 30ث. مفاتيحه e.dolphin.*.
 */
object DolphinPlug : EnginePlug {
    override val id = "dolphin"
    override val nameAr = "دولفن"
    override val icon = "🐬"
    override val color: Int get() = 0xFF0288D1.toInt()
    override val modeWav = "d_wav"
    override val modeAac = "d_aac"
    override val modeTxOnly = "d_only"
    override val caps = EngineCaps(translates = true, transcribeOnly = true)
    override val speedPresets = emptyList<SpeedPreset>()
    val cfg: EngineCfg = EngineCfg("dolphin")
    override val keys: EngineKeys = object : EngineKeys {
        override fun all(): List<String> = emptyList()
        override fun add(k: String): Boolean = false
        override fun summary(): String = "من غير مفاتيح — على الجهاز"
    }
    override val needsKey: Boolean get() = false
    override fun keysReady(): Boolean = true

    fun deviceAbi(): String? = try { android.os.Build.SUPPORTED_ABIS?.firstOrNull { it == "arm64-v8a" || it == "armeabi-v7a" } } catch (_: Throwable) { null }
    fun available(): Boolean = deviceAbi() != null

    const val LIBS_ID = "dolphin-libs"
    const val BASE_ID = "dolphin-base-int8"
    const val SMALL_ID = "dolphin-small-int8"
    const val MODEL_FILE = "model.int8.onnx"
    const val TOKENS_FILE = "tokens.txt"
    private const val LIBS_URL = "https://github.com/alisaeed9x/Joyboy/releases/download/plugins-v1/"
    private const val HF = "https://huggingface.co/csukuangfj/"
    const val LICENSE = "Apache-2.0 (Dolphin / sherpa-onnx) — حر"
    private const val LANGS = "ar,ja,ko,zh,yue,fa,ur,hi,id,th,vi,ru"

    fun libsDir(): File? = ModelDl.byId(LIBS_ID)?.let { ModelDl.ready(it) }
    /** الأصغر الجاهز: الـsmall لو نازل وإلا الـbase */
    fun modelDir(): File? = listOf(SMALL_ID, BASE_ID).firstNotNullOfOrNull { i -> ModelDl.byId(i)?.let { ModelDl.ready(it) } }

    override fun modelMissing(): Boolean = available() && (libsDir() == null || modelDir() == null)
    override fun modelName(): String = "Dolphin (base ~104MB أو small ~250MB + مكتبات ~27MB)"
    override fun localModelItems(): List<Pair<String, Boolean>> = listOf(
        "🐬 موديل دولفن (base ~104MB / small ~250MB)" to (modelDir() != null),
        "⚙ مكتبات التشغيل (" + (if (deviceAbi() == "arm64-v8a") "~27" else "~19") + "MB)" to (libsDir() != null))
    override fun needModel(act: android.app.Activity): Boolean {
        if (!modelMissing()) return false
        return KitModelAsk.ask(act, "ملفات دولفن (مكتبات + موديل) لسه منزّلاش.")
    }

    override val choices = emptyList<EngineChoice>()

    override fun settingsSection(act: android.app.Activity, ui: Ui, th: Theme): EngineSettingsUi =
        KitLocalSettings(act, ui, th, this, "🐬 دولفن", "تفريغ على الجهاز للعربي ولغات الشرق (ياباني/كوري/صيني/فارسي/أوردو/هندي/روسي…) من غير نت. الترجمة بجوجل المجانية. ما اتجرّبش على جهاز.")

    override fun attach() {
        val abi = deviceAbi() ?: return
        try {
            val libsMb = if (abi == "arm64-v8a") 27 else 19
            val secD = "تفريغ على الجهاز: العربي ولغات الشرق (دولفن)"
            val sec = "🐬 العربي ولغات الشرق (دولفن)"
            ModelDl.register(listOf(
                ModelDl.Entry(LIBS_ID, sec, "⚙ مكتبات التشغيل ($abi)", libsMb,
                    "مكتبات sherpa-onnx + onnxruntime — بتتنزّل مرة واحدة ومش جوه البرنامج نفسه", LICENSE, "dolphin-libs",
                    listOf(
                        ModelDl.Part(LIBS_URL + "libonnxruntime." + abi + ".so", "libonnxruntime.so", 14_000_000L),
                        ModelDl.Part(LIBS_URL + "libsherpa-onnx-c-api." + abi + ".so", "libsherpa-onnx-c-api.so", 3_000_000L)),
                    33, color, "", false, sec, secD, stage = "runtime"),
                ModelDl.Entry(BASE_ID, sec, "🐬 Dolphin base (أخف)", 104,
                    "موديل CTC متعدد اللغات — العربي ولغات الشرق. بدون أزمنة داخل المقطع", LICENSE, "dolphin-base",
                    listOf(
                        ModelDl.Part(HF + "sherpa-onnx-dolphin-base-ctc-multi-lang-int8-2025-04-02/resolve/main/" + MODEL_FILE, MODEL_FILE, 100_000_000L),
                        ModelDl.Part(HF + "sherpa-onnx-dolphin-base-ctc-multi-lang-int8-2025-04-02/resolve/main/" + TOKENS_FILE, TOKENS_FILE, 400_000L)),
                    34, color, "", false, sec, secD, langs = LANGS, stage = "asr"),
                ModelDl.Entry(SMALL_ID, sec, "🐬 Dolphin small ⭐ (أدق للعربي)", 250,
                    "أدق للعربي من الـbase. تقيل شوية. بدون أزمنة داخل المقطع", LICENSE, "dolphin-small",
                    listOf(
                        ModelDl.Part(HF + "sherpa-onnx-dolphin-small-ctc-multi-lang-int8-2025-04-02/resolve/main/" + MODEL_FILE, MODEL_FILE, 240_000_000L),
                        ModelDl.Part(HF + "sherpa-onnx-dolphin-small-ctc-multi-lang-int8-2025-04-02/resolve/main/" + TOKENS_FILE, TOKENS_FILE, 400_000L)),
                    34, color, "", true, sec, secD, langs = LANGS, stage = "asr")))
        } catch (t: Throwable) { LogStore.err("Dolphin:attach", t) }
    }
    override fun createSession(a: EngineSessionArgs): EngineBackend = DolphinEngine(a.conf, a.openSource, a.store, a.host)
}

class DolphinEngine(conf: Conf, openSource: () -> AudioSource, store: Store?, host: Host) : SimpleEngine(conf, openSource, store, host, "dolphin") {
    override fun langLock(): Boolean = false
    @Volatile private var h = 0L
    @Volatile private var hKey = ""
    override fun chunkSec(): Int = 30
    override fun notReady(): String? {
        if (!DolphinPlug.available()) return "دولفن مش مدعوم على جهازك (محتاج معالج ARM)"
        if (DolphinPlug.libsDir() == null) return "مكتبات دولفن لسه منزّلاش — نزّلها من «المزيد ← مركز الموديلات»"
        if (DolphinPlug.modelDir() == null) return "موديل دولفن لسه منزّلش — نزّله من «المزيد ← مركز الموديلات»"
        return null
    }
    private fun ctx(libDir: String, model: String, tokens: String, vad: String, threads: Int): Long {
        val key = "$libDir|$model|$vad"
        if (h != 0L && hKey == key) return h
        if (h != 0L) { try { SvLib.nFree(h) } catch (_: Throwable) {}; h = 0L }
        if (!SvLib.ensure()) throw FatalEngineErr("دولفن: مكتبة الجسر مش متاحة على جهازك")
        h = SvLib.nLoad(libDir, model, tokens, vad, "@dolphin", threads); hKey = key
        if (h == 0L) {
            val err = SvLib.nLastErr()
            if (err.contains("dlopen") || err.contains("فشل فتح") || err.contains("رمز ناقص")) {
                try { ModelDl.byId(DolphinPlug.LIBS_ID)?.let { ModelDl.delete(it) } } catch (_: Throwable) {}
                throw FatalEngineErr("مكتبات دولفن تالفة أو قديمة — اتمسحت. نزّلها تاني من «المزيد ← مركز الموديلات»")
            }
            throw java.io.IOException("فشل تحميل دولفن: " + err.take(160))
        }
        return h
    }
    override fun transcribe(wav: ByteArray, durSec: Double, lang: String, log: (String) -> Unit): Pair<String, List<Seg>> {
        val libs = DolphinPlug.libsDir() ?: throw FatalEngineErr("مكتبات دولفن مش منزّلة")
        val mdir = DolphinPlug.modelDir() ?: throw FatalEngineErr("موديل دولفن مش منزّل")
        val pcm = AsrClean.pcm(wav) ?: throw java.io.IOException("صيغة الصوت مش مدعومة")
        val vadPath = ToolBox.vadPathOrEmpty()
        val thr = (Runtime.getRuntime().availableProcessors() - 1).coerceIn(2, 4)
        val t0 = System.currentTimeMillis()
        log("🐬 بدأ التفريغ (دولفن): " + "%.0f".format(durSec) + "ث صوت · " + thr + " خيوط")
        val c = ctx(libs.path, File(mdir, DolphinPlug.MODEL_FILE).path, File(mdir, DolphinPlug.TOKENS_FILE).path, vadPath, thr)
        val raw = SvLib.nRun(c, pcm)
        if (raw.startsWith("ERR")) throw java.io.IOException("دولفن فشل: " + raw.take(60))
        val out = ArrayList<Seg>()
        for (ln in raw.split("\n")) {
            val p = ln.split("\t", limit = 4)
            if (p.size < 4) continue
            val t = p[3].trim(); if (t.isEmpty()) continue
            if (AsrClean.isHallucination(t)) continue
            out.add(Seg((p[0].toDoubleOrNull() ?: 0.0) / 1000.0, (p[1].toDoubleOrNull() ?: 0.0) / 1000.0, t))
        }
        val took = System.currentTimeMillis() - t0
        log("🐬 دولفن: " + "%.0f".format(durSec) + "ث صوت ← " + took / 1000 + "ث · " + out.size + " مقطع")
        return lang to out
    }
    override fun translate(texts: List<String>, srcLang: String, dialect: String, log: (String) -> Unit): List<String?> {
        log("🌍 ترجمة جوجل المجانية (فصحى): " + texts.size + " جملة")
        return GFreeTr.translate(texts, "ar", srcLang.ifBlank { "auto" })
    }
    override fun onClose() { if (h != 0L) { try { SvLib.nFree(h) } catch (_: Throwable) {}; h = 0L; hKey = "" } }
}
