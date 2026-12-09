package com.tttt.subtitler

import java.io.File

/**
 * (v1768 — بطلب علي) 🧿 قراءة PP-OCR = محرك بصري تالت (بعد جيميناي وقراءة الهاردسب): بيقرا النصوص اللي على الشاشة بنموذج PaddleOCR على الجهاز
 * (كشف + تعرّف عبر ONNX Runtime) من غير نت ولا مفاتيح، وبعدين بيترجمها بالمترجم اللي تختاره (TrRouter). نسختين من مركز الموديلات:
 * ⚡ سريعة = PP-OCRv5 mobile (~21MB) · 🎯 دقيقة = PP-OCRv6 medium (~138MB) — الاتنين ياباني/صيني/إنجليزي، والتبديل بينهم من الإعدادات.
 * القواميس جوه البرنامج (assets) والموديلات بتتنزّل اختياري. نفس شكل رد المحركات البصرية: كل نص بإحداثياته وفريماته، والهاردسب (الشريط السفلي) كترجمة واللافتات في مكانها.
 * Apache-2.0 (PaddleOCR). مفاتيحه e.paddle.*. ما اتجرّبش على جهاز.
 */
object PaddlePlug : EnginePlug {
    override val id = "paddle"
    override val nameAr = "قراءة PP-OCR"
    override val visualLabel: String get() = "PP-OCR"
    override val icon = "🧿"
    override val color: Int get() = 0xFF5E35B1.toInt()
    override val modeWav = "p_wav"
    override val modeAac = "p_aac"
    override val modeTxOnly = "p_only"
    override val caps = EngineCaps(translates = true, visual = true, imageIn = true, usesRouter = true)
    override val tvOk: Boolean get() = false
    override val speedPresets = emptyList<SpeedPreset>()
    override val keys: EngineKeys = object : EngineKeys {
        override fun all(): List<String> = emptyList()
        override fun add(k: String): Boolean = false
        override fun summary(): String = "من غير مفاتيح — على الجهاز"
    }
    override val needsKey: Boolean get() = false
    override fun keysReady(): Boolean = true

    val cfg: EngineCfg = EngineCfg("paddle")
    const val FAST_ID = "paddle-fast"
    const val ACC_ID = "paddle-acc"
    private const val DET_FILE = "det.onnx"
    private const val REC_FILE = "rec.onnx"
    // ⚡ PP-OCRv5 mobile: موديلات ONNX محوّلة من الرسمي (Apache-2.0) على release مفتوح · 🎯 PP-OCRv6 medium: الرسمي من PaddlePaddle على HuggingFace
    private const val FAST_URL = "https://github.com/ben-milanko/dart-pdf/releases/download/ocr-models-v1/"
    private const val ACC_DET_URL = "https://huggingface.co/PaddlePaddle/PP-OCRv6_medium_det_onnx/resolve/main/inference.onnx"
    private const val ACC_REC_URL = "https://huggingface.co/PaddlePaddle/PP-OCRv6_medium_rec_onnx/resolve/main/inference.onnx"
    const val LICENSE = "Apache-2.0 (PaddleOCR / PaddlePaddle) — حر"
    private val labels = listOf("⚡ سريعة — PP-OCRv5 (~21MB)", "🎯 دقيقة — PP-OCRv6 (~138MB)")
    private val shorts = listOf("⚡ سريعة", "🎯 دقيقة")

    /** النسخة المختارة: 0 سريعة · 1 دقيقة (نفس مفتاح الاختيار «model» اللي المشغّل بيبدّل بيه) */
    fun modelIndex(): Int = cfg.int("model", 0).coerceIn(0, 1)
    private fun entryId(i: Int): String = if (i == 1) ACC_ID else FAST_ID
    private fun dirOf(i: Int): File? = ModelDl.byId(entryId(i))?.let { ModelDl.ready(it) }

    /** النسخة المختارة لو منزّلة، وإلا null */
    fun model(): PaddleModel? {
        val i = modelIndex()
        val d = dirOf(i) ?: return null
        return if (i == 1) PaddleModel(ACC_ID, File(d, DET_FILE), File(d, REC_FILE), "paddle_dict_v6m.txt", 960)
        else PaddleModel(FAST_ID, File(d, DET_FILE), File(d, REC_FILE), "paddle_dict_v5.txt", 960)
    }

    override fun modelMissing(): Boolean = model() == null
    override fun modelName(): String = if (modelIndex() == 1) "PP-OCRv6 medium (~138MB)" else "PP-OCRv5 mobile (~21MB)"
    override fun localModelItems(): List<Pair<String, Boolean>> = listOf(labels[0] to (dirOf(0) != null), labels[1] to (dirOf(1) != null))
    override fun needModel(act: android.app.Activity): Boolean {
        if (!modelMissing()) return false
        return KitModelAsk.ask(act, "PP-OCR", listOf(if (modelIndex() == 1) ACC_ID else FAST_ID))
    }

    override val visualScopes: List<String> = listOf("نصوص الشاشة + الهاردسب", "هاردسب بس (شريط الترجمة)")
    override fun visualScope(): Int = cfg.int("scope", 0).coerceIn(0, 1)
    override fun setVisualScope(i: Int) { cfg.put("scope", i.coerceIn(0, 1).toString()) }

    override val choices = listOf(
        EngineChoice("model", "🧿 نسخة القراءة", "السريعة أخف وأسرع على الموبايل · الدقيقة أدق في الخط الصغير والمزخرف وأتقل في الوقت والذاكرة",
            "الاتنين بيقروا ياباني/صيني/إنجليزي (العربي والكوري مش مدعومين). لازم تنزّل النسخة من مركز الموديلات الأول.", 0,
            labels, shorts, listOf("🧿 اتغيّرت لـ: " + labels[0], "🧿 اتغيّرت لـ: " + labels[1])))

    override fun settingsSection(act: android.app.Activity, ui: Ui, th: Theme): EngineSettingsUi =
        KitLocalSettings(act, ui, th, this, "🧿 قراءة PP-OCR", "بيقرا النصوص اللي على الشاشة (الهاردسب ولافتات الصورة) بنموذج PaddleOCR على الجهاز — من غير نت ولا مفاتيح — وبعدين بيترجمها بالمترجم اللي تختاره. نسخة سريعة وتانية دقيقة بتتنزّلوا اختياري من مركز الموديلات فحجم البرنامج مايزيدش عن مكتبة التشغيل. «هاردسب بس» من خيارات القراءة البصرية.")

    override fun attach() {
        try {
            val secD = "قراءة النص من الصورة (الهاردسب ولافتات الشاشة) على الجهاز — ياباني/صيني/إنجليزي"
            val secN = "🧿 قراءة النص من الصورة (PP-OCR)"
            ModelDl.register(listOf(
                ModelDl.Entry(FAST_ID, "🧿 قراءة PP-OCR (على الجهاز)", "⚡ سريعة — PP-OCRv5 mobile", 21,
                    "كشف + تعرّف · ياباني/صيني/إنجليزي · الأنسب للموبايل العادي والهاردسب", LICENSE, "paddle-v5-mobile",
                    listOf(
                        ModelDl.Part(FAST_URL + "PP-OCRv5_mobile_det.onnx", DET_FILE, 4_000_000L, false, "d5de5df358366210d16419b9636a2fc1efa5d7a20688f38a7869ec7b1a4f4f7d"),
                        ModelDl.Part(FAST_URL + "PP-OCRv5_mobile_rec.onnx", REC_FILE, 15_000_000L, false, "0030c6b05fbe29b07a93701503938d637efe7423325e2efb2bd7c8f220d40a8d")),
                    42, color, "", true, secN, secD, langs = "zh,ja,en", stage = "ocr"),
                ModelDl.Entry(ACC_ID, "🧿 قراءة PP-OCR (على الجهاز)", "🎯 دقيقة — PP-OCRv6 medium", 138,
                    "أدق في الخط الصغير والمزخرف · أتقل وأبطأ من السريعة · ياباني/صيني/إنجليزي", LICENSE, "paddle-v6-medium",
                    listOf(
                        ModelDl.Part(ACC_DET_URL, DET_FILE, 60_000_000L, false, "eb13b44b25bb36f89528b68720af8a61d9cf381176107f465db1757b65d086e1"),
                        ModelDl.Part(ACC_REC_URL, REC_FILE, 74_000_000L, false, "9c09abf0957f7968c7586464b7397b84ad2387a0497a351af40e9acc71b673ba")),
                    42, color, "", false, secN, secD, langs = "zh,ja,en", stage = "ocr")))
        } catch (t: Throwable) { LogStore.err("Paddle:attach", t) }
    }

    private val localKeys = listOf("paddle-local-key-1", "paddle-local-key-2")
    override val llm: EngineLlm? = object : EngineLlm {
        override fun keys(wide: Boolean): List<String> = localKeys
        override fun visionKeys(): List<String> = localKeys
        override fun newVideo() { PaddleRead.resetScript() }
        override fun call(key: String, r: LlmReq): LlmRes {
            val m = model() ?: throw LlmErr(401, "نسخة PP-OCR (" + labels[modelIndex()] + ") مش منزّلة — نزّلها من «المزيد ← مركز الموديلات»")
            return LlmRes(PaddleRead.run(r, m, id))
        }
    }

    /** جلسة خاملة: المشغّل بيبني جلسة للمحرك الحالي عند الفتح حتى في القسم البصري — ممنوع الرمي؛ لو اتشغّلت صوتي بترفض برسالة واضحة */
    override fun createSession(a: EngineSessionArgs): EngineBackend = PaddleIdle(a.conf, a.openSource, a.store, a.host)
}

class PaddleIdle(conf: Conf, openSource: () -> AudioSource, store: Store?, host: Host) : SimpleEngine(conf, openSource, store, host, "paddle") {
    override fun chunkSec(): Int = 30
    override fun audioTools(): Boolean = false
    override fun notReady(): String? = "قراءة PP-OCR شغّالة من قسم 👁 بصري بس — بدّل القسم أو اختار محرك صوتي"
    override fun maxFails(): Int = 1
    override fun transcribe(wav: ByteArray, durSec: Double, lang: String, log: (String) -> Unit): Pair<String, List<Seg>> = "" to emptyList()
    override fun translate(texts: List<String>, srcLang: String, dialect: String, log: (String) -> Unit): List<String?> = texts
}
