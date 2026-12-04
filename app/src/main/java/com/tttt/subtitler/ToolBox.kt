package com.tttt.subtitler

import android.app.Activity
import android.graphics.Bitmap
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import java.io.File

/** (v1586) جسور JNI لأدوات مركز الموديلات — كلها على نفس مكتبة svbridge (بتفتح مكتبات sherpa المنزّلة). الأسماء مرتبطة بدوال C++ */
object DnzLib { fun ensure(): Boolean = SvLib.ensure(); @JvmStatic external fun nLoad(libDir: String, model: String, threads: Int): Long; @JvmStatic external fun nFree(h: Long); @JvmStatic external fun nRun(h: Long, pcm: FloatArray): FloatArray? }
object PncLib { fun ensure(): Boolean = SvLib.ensure(); @JvmStatic external fun nLoad(libDir: String, model: String, threads: Int): Long; @JvmStatic external fun nFree(h: Long); @JvmStatic external fun nAdd(h: Long, text: String): String }
object TtsLib { fun ensure(): Boolean = SvLib.ensure(); @JvmStatic external fun nLoad(libDir: String, model: String, tokens: String, dataDir: String, threads: Int): Long; @JvmStatic external fun nFree(h: Long); @JvmStatic external fun nRate(h: Long): Int; @JvmStatic external fun nGen(h: Long, text: String, speed: Float): FloatArray? }
object DiaLib { fun ensure(): Boolean = SvLib.ensure(); @JvmStatic external fun nLoad(libDir: String, seg: String, emb: String, threads: Int): Long; @JvmStatic external fun nFree(h: Long); @JvmStatic external fun nRun(h: Long, pcm: FloatArray): String }
object VadLib { fun ensure(): Boolean = SvLib.ensure(); @JvmStatic external fun nLoad(libDir: String, model: String): Long; @JvmStatic external fun nFree(h: Long); @JvmStatic external fun nSegs(h: Long, pcm: FloatArray): FloatArray? }
object OcrLib { fun ensure(): Boolean = SvLib.ensure(); @JvmStatic external fun nLoad(libDir: String, det: String, rec: String, dictTxt: String): Long; @JvmStatic external fun nFree(h: Long); @JvmStatic external fun nRun(h: Long, pixels: IntArray, w: Int, ht: Int): String }

/** (v1586) سجل محايد لزرار «جرّب» ومفتاح التشغيل في مركز التحميلات: أي أداة بتسجّل نفسها بالمعرّف والواجهة تعرض من غير ما تعرف اسمها */
object ModelTry {
    val testers = java.util.concurrent.ConcurrentHashMap<String, (Activity, (String) -> Unit) -> Unit>()
    /** مفتاح تشغيل/إيقاف لأداة: label + get + set */
    class Toggle(val label: String, val get: () -> Boolean, val set: (Boolean) -> Unit)
    val toggles = java.util.concurrent.ConcurrentHashMap<String, Toggle>()
    fun has(id: String): Boolean = testers.containsKey(id)
    fun toggle(id: String): Toggle? = toggles[id]
}

/**
 * (v1586 — موافقة علي ٢:٢٢م) 🧰 أدوات ذكية في مركز الموديلات: تنقية GTCRN · قص الصمت VAD · ترقيم · تقسيم متكلمين · OCR · قراءة صوتية Piper.
 * كلها اختيارية: تنزيل يدوي من المركز + مفتاح تشغيل/إيقاف لكل واحدة + زرار «جرّب» بيشغّلها على عينة ويعرض النتيجة.
 * الافتراضيات (قراري): الترقيم شغّال (لما الموديل يتنزّل)، التنقية والمتكلمين مقفولين، القراءة وOCR زراير يدوية من المشغّل. (v1694) VAD مالوش مفتاح: فلتر الهلوسة شغّال دايمًا مع التفريغ على الجهاز، وزرار تخطّي الصمت يدوي.
 * كلها محتاجة «⚙ مكتبات التشغيل» (sense-libs2) منزّلة. مفيش تنزيل صامت. ما اتجرّبش على جهاز.
 */
object ToolBox {
    const val DNZ_ID = "tool-gtcrn"
    const val PNC_ID = "tool-punct"
    const val DIA_ID = "tool-diar"
    const val OCR_ID = "tool-ocr"
    const val TTS_ID = "tool-piper"
    private const val GRP = "🧰 أدوات ذكية (تحسين الترجمة والصوت)"
    private const val SEC = "🧰 أدوات ذكية"
    private const val SEC_D = "تحسينات اختيارية للترجمة والصوت — كل واحدة بتتنزّل لوحدها وبتشتغل من غير نت"
    private val cfg = EngineCfg("tools")
    private val main = Handler(Looper.getMainLooper())

    fun punctOn(): Boolean = cfg.bool("punct", true)
    fun dnzOn(): Boolean = cfg.bool("dnz", false)
    fun diarOn(): Boolean = cfg.bool("diar", false)
    fun ocrJa(): Boolean = cfg.bool("ocr_ja", false)

    private fun libsReady(): Boolean = try { SensePlug.libsDir() != null } catch (_: Throwable) { false }
    private fun libsPath(): String? = try { SensePlug.libsDir()?.absolutePath } catch (_: Throwable) { null }
    private fun ready(id: String): File? = ModelDl.byId(id)?.let { ModelDl.ready(it) }
    private fun lastErr(): String = try { SvLib.nLastErr() } catch (_: Throwable) { "" }

    // ── مقابض الموديلات (بتتفتح مرة وتفضل للجلسة) ──
    @Volatile private var hDnz = 0L
    @Volatile private var hPnc = 0L
    @Volatile private var hTts = 0L
    @Volatile private var hDia = 0L
    @Volatile private var hVad = 0L
    @Volatile private var hOcr = 0L

    @Synchronized private fun dnzHandle(): Long {
        if (hDnz != 0L) return hDnz
        val ld = libsPath() ?: return 0L
        val md = ready(DNZ_ID) ?: return 0L
        if (!DnzLib.ensure()) return 0L
        hDnz = try { DnzLib.nLoad(ld, File(md, "gtcrn_simple.onnx").absolutePath, 1) } catch (_: Throwable) { 0L }
        return hDnz
    }
    @Synchronized private fun pncHandle(): Long {
        if (hPnc != 0L) return hPnc
        val ld = libsPath() ?: return 0L
        val md = ready(PNC_ID) ?: return 0L
        if (!PncLib.ensure()) return 0L
        hPnc = try { PncLib.nLoad(ld, File(md, "punct-ct-transformer-zh-en-int8.onnx").absolutePath, 1) } catch (_: Throwable) { 0L }
        return hPnc
    }
    @Synchronized private fun diaHandle(): Long {
        if (hDia != 0L) return hDia
        val ld = libsPath() ?: return 0L
        val md = ready(DIA_ID) ?: return 0L
        if (!DiaLib.ensure()) return 0L
        hDia = try { DiaLib.nLoad(ld, File(md, "seg.int8.onnx").absolutePath, File(md, "wespeaker_resnet34_LM.onnx").absolutePath, 1) } catch (_: Throwable) { 0L }
        return hDia
    }
    @Synchronized private fun vadHandle(): Long {
        if (hVad != 0L) return hVad
        val ld = libsPath() ?: return 0L
        val vf = try { SensePlug.vadFile() } catch (_: Throwable) { null } ?: return 0L
        if (!VadLib.ensure()) return 0L
        hVad = try { VadLib.nLoad(ld, vf.absolutePath) } catch (_: Throwable) { 0L }
        return hVad
    }
    @Synchronized private fun ocrHandle(): Long {
        if (hOcr != 0L) return hOcr
        val ld = libsPath() ?: return 0L
        val md = ready(OCR_ID) ?: return 0L
        if (!OcrLib.ensure()) return 0L
        val ja = ocrJa()
        val recF = if (ja) "japan_rec.onnx" else "ch_rec_v4.onnx"
        val dictF = if (ja) "japan_dict.txt" else "ppocr_keys_v1.txt"
        val dictTxt = try { File(md, dictF).readText() } catch (_: Throwable) { "" }
        if (dictTxt.length < 100) return 0L
        hOcr = try { OcrLib.nLoad(ld, File(md, "det_v4.onnx").absolutePath, File(md, recF).absolutePath, dictTxt) } catch (_: Throwable) { 0L }
        return hOcr
    }
    private fun espeakDir(md: File): String? {
        val queue = ArrayDeque<Pair<File, Int>>(); queue.add(md to 0)
        while (queue.isNotEmpty()) {
            val (f, d) = queue.removeFirst()
            if (d > 3) continue
            if (f.isDirectory) {
                if (File(f, "phontab").isFile) return f.absolutePath
                f.listFiles()?.forEach { queue.add(it to d + 1) }
            }
        }
        return null
    }
    @Synchronized private fun ttsHandle(): Long {
        if (hTts != 0L) return hTts
        val ld = libsPath() ?: return 0L
        val md = ready(TTS_ID) ?: return 0L
        val espeak = espeakDir(md) ?: return 0L
        if (!TtsLib.ensure()) return 0L
        hTts = try { TtsLib.nLoad(ld, File(md, "ar_JO-kareem-medium.onnx").absolutePath, File(md, "tokens.txt").absolutePath, espeak, 2) } catch (_: Throwable) { 0L }
        return hTts
    }

    /** (v1610) شرائح الكلام بالـVAD (ثواني أزواج بداية/نهاية) — لتخطّي الصمت في التشغيل. null لو الموديل مش جاهز أو فشل */
    fun vadSegs(pcm: FloatArray): FloatArray? {
        if (pcm.size < 16000) return null
        val h = vadHandle(); if (h == 0L) return null
        return try { VadLib.nSegs(h, pcm)?.also { mark("vad") } } catch (_: Throwable) { null }
    }

    /** (v1610) موديل الـVAD نازل على الجهاز؟ (من غير تحميل الموديل في الذاكرة) */
    fun vadModelPresent(): Boolean = try { SensePlug.vadFile() != null } catch (_: Throwable) { false }   // (v1694) دالة مسار الـVAD الميتة اتشالت حذف حقيقي (صفر callers + كانت بتبدأ تنزيل في الخلفية) — الشاهد في dev-tests

    /** إعادة ضبط المقابض لو الموديلات اتمسحت/اتحدّثت */
    fun resetHandles() {
        for (h in listOf(::hDnz to 1, ::hPnc to 2, ::hTts to 4, ::hDia to 8, ::hVad to 16, ::hOcr to 32)) {
            val v = h.first.get()
            if (v != 0L) {
                h.first.set(0L)
                try { when (h.second) { 1 -> DnzLib.nFree(v); 2 -> PncLib.nFree(v); 4 -> TtsLib.nFree(v); 8 -> DiaLib.nFree(v); 16 -> VadLib.nFree(v); 32 -> OcrLib.nFree(v) } } catch (_: Throwable) {}
            }
        }
        try { KaraokeTool.resetHandle() } catch (_: Throwable) {}
    }

    // ── التسجيل في مركز التحميلات ──
    fun attach() {
        try {
            val tint = 0xFF7E57C2.toInt()
            ModelDl.register(listOf(
                ModelDl.Entry(DNZ_ID, GRP, "🧹 تنقية الصوت (GTCRN)", 1,
                    "بينضّف الضوضاء والموسيقى الخلفية قبل الفك المحلي (مونشاين/سينس) — بيحسّن الدقة في الأنمي. محتاج مكتبات التشغيل", "MIT (GTCRN) — حر", "tool-gtcrn",
                    listOf(ModelDl.Part("https://github.com/k2-fsa/sherpa-onnx/releases/download/speech-enhancement-models/gtcrn_simple.onnx", "gtcrn_simple.onnx", 500_000L)),
                    45, tint, "", false, SEC, SEC_D, tool = "audio", stage = "denoise"),
                ModelDl.Entry(PNC_ID, GRP, "✒ ترقيم النص (en/zh)", 72,
                    "بيضيف النقط والفواصل لنص مونشاين/سينس قبل الترجمة — إنجليزي وصيني بس. محتاج مكتبات التشغيل", "Apache-2.0 (sherpa-onnx) — حر", "tool-punct",
                    listOf(ModelDl.Part("https://github.com/alisaeed9x/Joyboy/releases/download/plugins-v2/punct-ct-transformer-zh-en-int8.onnx", "punct-ct-transformer-zh-en-int8.onnx", 70_000_000L)),
                    45, tint, "", false, SEC, SEC_D, tool = "text", stage = "punct"),
                ModelDl.Entry(DIA_ID, GRP, "👥 تقسيم المتكلمين", 27,
                    "بيحدد مين بيتكلم في كل جملة ويعلّمها برقم المتكلم (مونشاين/سينس). محتاج مكتبات التشغيل", "MIT (pyannote/wespeaker) — حر", "tool-diar",
                    listOf(
                        ModelDl.Part("https://huggingface.co/csukuangfj/sherpa-onnx-pyannote-segmentation-3-0/resolve/main/model.int8.onnx", "seg.int8.onnx", 1_400_000L),
                        ModelDl.Part("https://huggingface.co/csukuangfj/speaker-embedding-models/resolve/main/wespeaker_en_voxceleb_resnet34_LM.onnx", "wespeaker_resnet34_LM.onnx", 26_000_000L)),
                    45, tint, "", false, SEC, SEC_D, tool = "audio", stage = "diar"),
                ModelDl.Entry(OCR_ID, GRP, "📷 قراءة الترجمة المحروقة (OCR)", 27,
                    "بيقرأ النص المحروق على صورة الفيديو — إنجليزي/صيني أو ياباني (مفتاح اختيار اللغة). محتاج مكتبات التشغيل", "Apache-2.0 (PaddleOCR/RapidOCR) — حر", "tool-ocr",
                    listOf(
                        ModelDl.Part("https://huggingface.co/SWHL/RapidOCR/resolve/main/PP-OCRv4/ch_PP-OCRv4_det_infer.onnx", "det_v4.onnx", 4_000_000L),
                        ModelDl.Part("https://huggingface.co/SWHL/RapidOCR/resolve/main/PP-OCRv4/ch_PP-OCRv4_rec_infer.onnx", "ch_rec_v4.onnx", 10_000_000L),
                        ModelDl.Part("https://raw.githubusercontent.com/PaddlePaddle/PaddleOCR/main/ppocr/utils/ppocr_keys_v1.txt", "ppocr_keys_v1.txt", 10_000L),   // (v1591) minBytes كان ١٠٠ ألف والملف الحقيقي ٢٦٢٥٠ — التحقق النهائي كان بيفشل دايمًا («الملف ناقص»)
                        ModelDl.Part("https://huggingface.co/tobiichioriguchi/japan_PP-OCRv3_mobile_rec_onnx/resolve/main/inference.onnx", "japan_rec.onnx", 9_000_000L),
                        ModelDl.Part("https://raw.githubusercontent.com/PaddlePaddle/PaddleOCR/main/ppocr/utils/dict/japan_dict.txt", "japan_dict.txt", 10_000L)),   // (v1591) الحقيقي ١٧٣٣٢
                    45, tint, "", false, SEC, SEC_D, tool = "burned", stage = "ocr"),
                ModelDl.Entry(TTS_ID, GRP, "🔊 قراءة الترجمة بصوت (Piper)", 76,
                    "بيقرأ السطر بصوت عربي — من قايمة المشغّل بعد ما الترجمة تشتغل. محتاج مكتبات التشغيل", "MIT (Piper) — حر", "tool-piper",
                    listOf(
                        ModelDl.Part("https://huggingface.co/csukuangfj/vits-piper-ar_JO-kareem-medium/resolve/main/ar_JO-kareem-medium.onnx", "ar_JO-kareem-medium.onnx", 60_000_000L),
                        ModelDl.Part("https://huggingface.co/csukuangfj/vits-piper-ar_JO-kareem-medium/resolve/main/tokens.txt", "tokens.txt", 500L),
                        ModelDl.Part("https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/espeak-ng-data.zip", "espeak-ng-data.zip", 5_000_000L, true)),
                    45, tint, "", false, SEC, SEC_D, tool = "audio", stage = "tts"),
                ModelDl.Entry(KaraokeTool.KARA_ID, GRP, "🎤 كاريوكي — فصل الصوت عن الموسيقى", 29,
                    "بيشيل صوت المطرب ويسيب الموسيقى (أو يطلّع الصوت بس) لأي أغنية على جهازك — من قايمة 🎙 في المشغّل. محتاج مكتبات التشغيل", "MIT (UVR — بنسب لـ UVR وفريقه) — حر", KaraokeTool.KARA_ID,
                    listOf(ModelDl.Part(KaraokeTool.MODEL_URL, KaraokeTool.MODEL_FILE, 29_000_000L)),
                    45, tint, "", false, SEC, SEC_D, tool = "audio", stage = "sep")))
        } catch (t: Throwable) { LogStore.err("Tools:attach", t) }
        // مفاتيح التشغيل + أزرار الجرّب (واجهة المركز محايدة — بتقرا من ModelTry)
        ModelTry.toggles[DNZ_ID] = ModelTry.Toggle("تنقية قبل الفك المحلي", { dnzOn() }, { cfg.put("dnz", if (it) "1" else "0") })
        ModelTry.toggles[PNC_ID] = ModelTry.Toggle("ترقيم نص مونشاين/سينس", { punctOn() }, { cfg.put("punct", if (it) "1" else "0") })
        ModelTry.toggles[DIA_ID] = ModelTry.Toggle("تقسيم المتكلمين", { diarOn() }, { cfg.put("diar", if (it) "1" else "0") })
        ModelTry.toggles[OCR_ID] = ModelTry.Toggle("OCR ياباني (بدل إنجليزي/صيني)", { ocrJa() }, { cfg.put("ocr_ja", if (it) "1" else "0"); try { OcrLib.nFree(hOcr) } catch (_: Throwable) {}; hOcr = 0L })
        ModelTry.testers[DNZ_ID] = { act, log -> tryTest(act, log, "dnz") }
        ModelTry.testers[PNC_ID] = { act, log -> tryTest(act, log, "pnc") }
        ModelTry.testers[DIA_ID] = { act, log -> tryTest(act, log, "dia") }
        ModelTry.testers[OCR_ID] = { act, log -> tryTest(act, log, "ocr") }
        ModelTry.testers[TTS_ID] = { act, log -> tryTest(act, log, "tts") }
        ModelTry.testers[SensePlug.VAD_ID] = { act, log -> tryTest(act, log, "vad") }
        ModelTry.testers[KaraokeTool.KARA_ID] = { act, log -> tryTest(act, log, "kara") }
    }

    // (v1690 — بطلب علي) حالة كل أداة: منزّلة؟ مفعّلة؟ بتتنادى مع المحرك الحالي؟ استُخدمت فعلًا في الجلسة؟
    private val usedN = java.util.concurrent.ConcurrentHashMap<String, Int>()
    private fun capsOf(engId: String): EngineCaps? = try { EngineRegistry.byId(engId)?.caps } catch (_: Throwable) { null }   // (v1694) الانطباق بالـ caps مش بالاسم (عيب نوع 20)
    private fun audioToolsOf(engId: String): Boolean = capsOf(engId)?.audioTools == true
    fun mark(k: String) { usedN[k] = (usedN[k] ?: 0) + 1 }

    // (v1694 — بطلب علي) عدادات التأثير الفعلي لكل أداة مفعّلة: بتتجمّع طول الرن، وفي الآخر سطر CheckLog بقياس حقيقي — ولو صفر: «شغّالة بس بدون تأثير»
    private val imp = java.util.concurrent.ConcurrentHashMap<String, java.util.concurrent.atomic.AtomicLong>()
    private fun impAdd(k: String, n: Long) { imp.getOrPut(k) { java.util.concurrent.atomic.AtomicLong(0) }.addAndGet(n) }
    private fun impGet(k: String): Long = imp[k]?.get() ?: 0L
    fun impactReset() { imp.clear() }
    /** سطر لكل أداة مفعّلة ومنطبقة على المحرك ده بالتأثير الفعلي في الرن اللي خلص. الانطباق بالـ caps مش بالاسم */
    fun impactLog(engId: String, log: (String) -> Unit) {
        try {
            val caps = capsOf(engId)
            if (dnzOn() && caps?.let { it.onDevice || it.audioTools } == true && ready(DNZ_ID) != null) {
                val n = impGet("dnz")
                log(if (n > 0) "🧹 التنقية (GTCRN): غيّرت $n مقطع فعلاً" else "🧹 التنقية (GTCRN): شغّالة بس بدون تأثير")
            }
            if (caps?.onDevice == true && cfg.bool("halfilt", true)) {
                val rep = impGet("hall"); val sil = impGet("vadseg"); val sec = impGet("vadsec10") / 10.0
                val vad = if (vadModelPresent()) " + VAD" else ""
                log(if (rep + sil > 0) "🧽 فلتر الهلوسة$vad: اتشال $rep مكرر و$sil مقطع في صمت (${"%.1f".format(java.util.Locale.US, sec)} ث)" else "🧽 فلتر الهلوسة$vad: شغّالة بس بدون تأثير")
            }
            if (punctOn() && ready(PNC_ID) != null && impGet("punct_calls") > 0) {
                val n = impGet("punct")
                log(if (n > 0) "✒ الترقيم: رقّم $n جملة فعلاً" else "✒ الترقيم: شغّالة بس بدون تأثير")
            }
        } catch (_: Throwable) {}
    }
    /** (v1694 — بطلب علي) تحكم On/Off في الأداة من جوه شيت المشغّل. بيرجّع null لو الأداة مالهاش مفتاح (OCR وPiper يدويين، VAD بيشتغل دايمًا مع التفريغ على الجهاز) */
    fun toolOn(key: String): Boolean? = when (key) { "dnz" -> dnzOn(); "punct" -> punctOn(); "diar" -> diarOn(); else -> null }
    fun toolSet(key: String, on: Boolean) { when (key) { "dnz" -> cfg.put("dnz", if (on) "1" else "0"); "punct" -> cfg.put("punct", if (on) "1" else "0"); "diar" -> cfg.put("diar", if (on) "1" else "0") } }
    class Tool(val key: String, val name: String, val ok: Boolean, val state: String, val useNote: String, val applies: Boolean = true)
    fun status(engId: String): List<Tool> {
        val cps = capsOf(engId)   // (v1694) الانطباق من قدرات المحرك مش من اسمه
        val local = cps?.onDevice == true
        val aTools = local || audioToolsOf(engId)
        val simple = local || cps?.cloudAsr == true
        fun st(dl: Boolean, on: Boolean, applies: Boolean): String = if (!dl) "⬇ مش منزّلة" else if (!on) "⏸ منزّلة بس مقفولة" else if (!applies) "✔ جاهزة · مش بتشتغل مع المحرك ده" else "✔ جاهزة وشغّالة"
        val n = { k: String -> usedN[k] ?: 0 }
        val dnzDl = ready(DNZ_ID) != null; val pncDl = ready(PNC_ID) != null; val diaDl = ready(DIA_ID) != null
        val vadDl = vadModelPresent(); val ocrDl = ocrAvail(); val ttsDl = ttsAvail()
        return listOf(
            Tool("dnz", "🧹 تنقية الصوت", dnzDl && dnzOn() && aTools, st(dnzDl, dnzOn(), aTools), "قبل الإرسال/التفريغ · اتطبّقت " + n("dnz") + " مرة", aTools),
            Tool("vad", "🎙 كشف الصمت VAD", vadDl && local, st(vadDl, true, local), "فلتر هلوسة التفريغ على الجهاز + زرار تخطّي الصمت (مفيش قص للصوت نفسه) · اشتغل " + n("vad") + " مرة", local),   // (v1694) الاسم كان «قص الصمت» والفعلي كشف بس — عيب 18
            Tool("punct", "✒ ترقيم", pncDl && punctOn() && (simple || aTools), st(pncDl, punctOn(), simple || aTools), "إنجليزي/صيني قبل الترجمة · اتضاف في " + n("punct") + " دفعة", simple || aTools),
            Tool("diar", "🗣 تقسيم المتكلمين", diaDl && diarOn() && local, st(diaDl, diarOn(), local), "التفريغ على الجهاز · اشتغل " + n("diar") + " مرة", local),
            Tool("ocr", "📷 OCR", ocrDl, if (ocrDl) "✔ جاهز · متاح كمصدر هارد صب" else "⬇ مش منزّل", "ترجمة الهارد صب + قراءة الشاشة", false),   // (v1696 — بطلب علي) OCR مش أداة تصحيح صوت: مدخله من قسم الترجمة البصرية
            Tool("tts", "🔊 قراءة صوتية (Piper)", ttsDl, if (ttsDl) "✔ جاهزة" else "⬇ مش منزّلة", "زرار القراءة بصوت عالي", false))   // (v1696) Piper كذلك — مش أداة باتش صوت (أدوات الصوت لمحركات الدفعات الصوتية بس)
    }
    /** سطر لوج لكل أداة في CheckLog: حالتها واستخدامها الفعلي */
    fun logAll(engId: String) {
        try { for (t in status(engId)) CheckLog.check(CheckLog.TOPIC_PLAYER, "tool." + t.key, t.name, "الأداة تتنادى في مسار الترجمة", t.state + " · " + t.useNote, t.ok) } catch (_: Throwable) {}
    }
    fun ttsAvail(): Boolean = libsReady() && ready(TTS_ID) != null
    fun ocrAvail(): Boolean = libsReady() && ready(OCR_ID) != null

    // ── الربط في مسار الترجمة (بتتنده من SimpleEngine) ──

    /** (v1694 تصحيح تعليق كاذب — عيب 18) تنقية GTCRN بس قبل التفريغ/الإرسال (مفيش قص صمت هنا — قص الصمت بيتعمل بـ AudioTools.trimSilence في مسار جيميناي، وVAD دوره فلتر الهلوسة + تخطّي الصمت). بيرجّع (wav, durSec) جديدين لو غيّر حاجة، null لو مفيش تغيير. الانطباق: caps.onDevice أو caps.audioTools */
    fun preAsr(engId: String, wav: ByteArray, log: (String) -> Unit): Pair<ByteArray, Double>? {
        if (!libsReady()) return null
        var pcm = AsrClean.pcm(wav) ?: return null
        var changed = false
        if (dnzOn() && (capsOf(engId)?.let { it.onDevice || it.audioTools } == true) && ready(DNZ_ID) != null) {
            val h = dnzHandle()
            if (h != 0L) {
                val out = try { DnzLib.nRun(h, pcm) } catch (_: Throwable) { null }
                if (out != null && out.size > 1600) { pcm = out; changed = true; mark("dnz"); impAdd("dnz", 1); log("🧹 تنقية GTCRN: اتطبّقت على المقطع (${"%.1f".format(pcm.size / 16000.0)} ث)") }
            }
        }
        if (!changed) return null
        val wav2 = AsrClean.wav(pcm) ?: return null
        return wav2 to pcm.size / 16000.0
    }

    /** (v1683 — بقرار علي، محركات محلية بس: مونشاين/سينس) فلتر هلوسة: (١) جملة اتكررت ٣ مرات أو أكتر في المقطع تفضل أول مرة بس
     *  (٢) جملة منتصفها في وقت VAD قال إنه صمت (بهامش نص ثانية) بتتشال. مفيش أي قص للصوت ولا تأثير على جيميناي/جروك. */
    fun cleanHallucinations(engId: String, wav: ByteArray, segs: List<SimpleEngine.Seg>, log: (String) -> Unit): List<SimpleEngine.Seg> {
        if (capsOf(engId)?.onDevice != true || segs.isEmpty() || !cfg.bool("halfilt", true)) return segs
        try {
            val norm = { t: String -> t.trim().lowercase().filter { it.isLetterOrDigit() } }
            val counts = HashMap<String, Int>()
            for (g in segs) { val k = norm(g.text); counts[k] = (counts[k] ?: 0) + 1 }
            val seen = HashSet<String>()
            var out = segs.filter { g -> val k = norm(g.text); if (k.isEmpty() || (counts[k] ?: 0) < 3) true else seen.add(k) }
            val rep = segs.size - out.size
            var sil = 0
            var silSec = 0.0
            if (vadModelPresent()) {
                val pcm = AsrClean.pcm(wav)
                if (pcm != null) {
                    val spans = vadSegs(pcm)
                    if (spans != null && spans.size >= 2) {
                        val beforeSil = out
                        out = out.filter { g ->
                            val mid = (g.start + g.end) / 2.0
                            var inSpeech = false
                            var i = 0
                            while (i + 1 < spans.size) { if (mid >= spans[i] - 0.5 && mid <= spans[i + 1] + 0.5) { inSpeech = true; break }; i += 2 }
                            inSpeech
                        }
                        sil = beforeSil.size - out.size
                        if (sil > 0) { val kept = out.toSet(); silSec = beforeSil.filter { it !in kept }.sumOf { it.end - it.start } }   // (v1694) مدد مقاطع الصمت اللي اتشالت بس
                    }
                }
            }
            if (rep + sil > 0) log("🧽 فلتر الهلوسة: اتشال " + rep + " مكرر و" + sil + " في صمت")
            if (rep > 0) impAdd("hall", rep.toLong())
            if (sil > 0) { impAdd("vadseg", sil.toLong()); impAdd("vadsec10", (silSec * 10).toLong()) }
            return out
        } catch (_: Throwable) { return segs }
    }

    /** ترقيم نصوص قبل الترجمة (en/zh بس — الموديل ct-transformer zh-en). بيرجّع النصوص مترقّمة أو نفسها */
    fun punctuate(texts: List<String>, lang: String, log: (String) -> Unit): List<String> {
        if (!punctOn() || texts.isEmpty() || ready(PNC_ID) == null) return texts
        val l = lang.lowercase()
        val okLang = l.startsWith("en") || l.startsWith("zh") || (l.isBlank() && texts.all { t -> t.count { it.code > 127 } * 5 < t.length })
        if (!okLang) return texts
        val h = pncHandle()
        if (h == 0L) return texts
        impAdd("punct_calls", 1)   // (v1694) الترقيم اشتغل فعلاً في الرن ده — سطر «بدون تأثير» بيظهر بس لما تكون اشتغلت
        var n = 0
        val out = texts.map { t ->
            if (t.length < 4 || t.any { it == '.' || it == ',' || it == '،' || it == '؟' || it == '?' }) t
            else try { val r = PncLib.nAdd(h, t); if (r != t) n++; r } catch (_: Throwable) { t }
        }
        if (n > 0) { mark("punct"); impAdd("punct", n.toLong()); log("✒ ترقيم: اتضاف لـ $n جملة قبل الترجمة") }
        return out
    }

    private val speakerMarks = listOf("①", "②", "③", "④", "⑤", "⑥", "⑦", "⑧", "⑨", "⑩")
    /** تقسيم المتكلمين: بيعلّم كل جملة بعلامة المتكلم الأغلب فيها. بيرجّع المقاطع معدّلة أو نفسها */
    fun tagSpeakers(engId: String, wav: ByteArray, segs: List<SimpleEngine.Seg>, log: (String) -> Unit): List<SimpleEngine.Seg> {
        if (!diarOn() || segs.isEmpty() || capsOf(engId)?.onDevice != true || ready(DIA_ID) == null) return segs
        val pcm = AsrClean.pcm(wav) ?: return segs
        val h = diaHandle()
        if (h == 0L) return segs
        val raw = try { DiaLib.nRun(h, pcm) } catch (_: Throwable) { "" }
        val lines = raw.split("\n").filter { it.isNotBlank() }
        if (lines.size < 2) return segs
        mark("diar")
        val nspk = lines[0].toIntOrNull() ?: 0
        data class DSeg(val s: Double, val e: Double, val spk: Int)
        val dsegs = lines.drop(1).mapNotNull { ln ->
            val p = ln.split("\t")
            if (p.size >= 3) DSeg(p[0].toDoubleOrNull() ?: return@mapNotNull null, p[1].toDoubleOrNull() ?: return@mapNotNull null, p[2].toIntOrNull() ?: return@mapNotNull null) else null
        }
        if (dsegs.isEmpty()) return segs
        log("👥 متكلمين: اتكشف $nspk متكلم في المقطع (${dsegs.size} جزء)")
        return segs.map { g ->
            var bestSpk = -1; var bestOv = 0.0
            for (d in dsegs) {
                val ov = minOf(g.end, d.e) - maxOf(g.start, d.s)
                if (ov > bestOv) { bestOv = ov; bestSpk = d.spk }
            }
            if (bestSpk >= 0 && bestOv > 0.1) SimpleEngine.Seg(g.start, g.end, speakerMarks[bestSpk.coerceIn(0, 9)] + " " + g.text) else g
        }
    }

    // ── قراءة صوتية + OCR من المشغّل ──

    // (v1691) قراءة متتابعة للترجمة بصوت Piper (قراءة بس — مش دبلجة، مش متزامنة مع الفيديو)
    @Volatile private var readGen = 0
    @Volatile var reading = false
    fun stopRead() { readGen++; reading = false }
    fun readAloud(lines: List<String>, log: (String) -> Unit, done: () -> Unit) {
        val g = ++readGen; reading = true
        Thread {
            var n = 0
            try {
                val h = ttsHandle()
                if (h == 0L) { main.post { log("⚠ القراءة الصوتية مش جاهزة — نزّل Piper من مركز الموديلات") }; return@Thread }
                val rate = TtsLib.nRate(h).takeIf { it >= 8000 } ?: 22050
                for (ln in lines) {
                    if (g != readGen) break
                    val pcm = try { TtsLib.nGen(h, ln.take(300), 1.0f) } catch (_: Throwable) { null }
                    if (pcm == null || pcm.isEmpty()) continue
                    val shorts = ShortArray(pcm.size) { (pcm[it].coerceIn(-1f, 1f) * 32767).toInt().toShort() }
                    val at = AudioTrack(AudioManager.STREAM_MUSIC, rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT, shorts.size * 2, AudioTrack.MODE_STATIC)
                    try {
                        at.write(shorts, 0, shorts.size); at.play(); n++
                        var left = (pcm.size * 1000L / rate) + 150L
                        while (left > 0 && g == readGen) { Thread.sleep(100); left -= 100 }
                    } finally { try { at.stop() } catch (_: Throwable) {}; try { at.release() } catch (_: Throwable) {} }
                }
            } catch (_: InterruptedException) {
            } catch (t: Throwable) { main.post { log("⚠ القراءة وقفت: " + (t.message ?: "").take(60)) } }
            finally { if (g == readGen) reading = false; main.post { log("🔊 القراءة خلصت — " + n + " سطر"); done() } }
        }.apply { isDaemon = true; name = "tools-tts-read" }.start()
    }

    // (v1698 — بطلب علي ١٠:٤٤م) دبلجة: Piper بيقرا كل سطر في وقته مع الفيديو (بيتابع موضع المشغّل، وبيعيد الضبط عند السحب)
    class DubCue(val start: Double, val end: Double, val text: String)
    @Volatile private var dubGen = 0
    @Volatile var dubbing = false
    fun stopDub() { dubGen++; dubbing = false }
    fun dubStart(cues: () -> List<DubCue>, posSec: () -> Double, speed: Float, duck: (Boolean) -> Unit, log: (String) -> Unit, done: () -> Unit) {
        val g = ++dubGen; dubbing = true; readGen++; reading = false
        Thread {
            var n = 0; var late = 0
            try {
                val h = ttsHandle()
                if (h == 0L) { main.post { log("⚠ الدبلجة: Piper مش جاهز — نزّله من مركز الموديلات") }; return@Thread }
                val rate = TtsLib.nRate(h).takeIf { it >= 8000 } ?: 22050
                var lastPos = -100.0; var next = 0; var lastSize = 0
                while (g == dubGen) {
                    val list = try { cues().filter { it.text.isNotBlank() }.sortedBy { it.start } } catch (_: Throwable) { emptyList() }
                    val pos = posSec()
                    if (pos < 0) { Thread.sleep(150); continue }
                    if (Math.abs(pos - lastPos) > 1.5 || list.size < lastSize) { val ix = list.indexOfFirst { it.end >= pos - 0.2 }; next = if (ix < 0) list.size else ix }
                    lastPos = pos; lastSize = list.size
                    if (next < list.size && list[next].start <= pos + 0.15) {
                        val c = list[next]; next++
                        if (pos > c.end + 2.0) { late++; continue }
                        val pcm = try { TtsLib.nGen(h, c.text.take(300), speed) } catch (_: Throwable) { null }
                        if (pcm == null || pcm.isEmpty()) continue
                        val shorts = ShortArray(pcm.size) { (pcm[it].coerceIn(-1f, 1f) * 32767).toInt().toShort() }
                        val at = AudioTrack(AudioManager.STREAM_MUSIC, rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT, shorts.size * 2, AudioTrack.MODE_STATIC)
                        val t0 = System.currentTimeMillis()
                        try {
                            at.write(shorts, 0, shorts.size); duck(true); at.play(); n++
                            var left = (pcm.size * 1000L / rate) + 150L
                            while (left > 0 && g == dubGen) {
                                Thread.sleep(100); left -= 100
                                val expect = pos + (System.currentTimeMillis() - t0) / 1000.0
                                if (Math.abs(posSec() - expect) > 2.5) break   // سحب/توقف: وقّف الجملة دي
                            }
                        } finally { try { at.stop() } catch (_: Throwable) {}; try { at.release() } catch (_: Throwable) {}; duck(false) }
                    } else Thread.sleep(80)
                }
            } catch (_: InterruptedException) {
            } catch (t: Throwable) { main.post { log("⚠ الدبلجة وقفت: " + (t.message ?: "").take(60)) } }
            finally { if (g == dubGen) dubbing = false; main.post { log("🎙 الدبلجة وقفت — اتقرا " + n + " سطر" + (if (late > 0) " · فات " + late + " متأخر" else "")); done() } }
        }.apply { isDaemon = true; name = "tools-tts-dub" }.start()
    }

    /** بيقرأ نص بصوت عربي (في الخلفية). بيرجّع رسالة نتيجة */
    fun say(text: String, log: (String) -> Unit) {
        Thread {
            var msg: String
            val h = ttsHandle()
            if (h == 0L) msg = "⚠ القراءة الصوتية مش جاهزة: " + (if (!libsReady()) "نزّل «مكتبات التشغيل» من المركز" else if (ready(TTS_ID) == null) "نزّل «قراءة الترجمة بصوت» من المركز" else "فشل التهيئة: " + lastErr().take(100))
            else {
                val pcm = try { TtsLib.nGen(h, text.take(300), 1.0f) } catch (_: Throwable) { null }
                if (pcm == null || pcm.isEmpty()) msg = "⚠ توليد الصوت فشل"
                else {
                    try {
                        val rate = TtsLib.nRate(h).takeIf { it >= 8000 } ?: 22050
                        val shorts = ShortArray(pcm.size) { (pcm[it].coerceIn(-1f, 1f) * 32767).toInt().toShort() }
                        val at = AudioTrack(AudioManager.STREAM_MUSIC, rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT, shorts.size * 2, AudioTrack.MODE_STATIC)
                        at.write(shorts, 0, shorts.size); at.play()
                        log("🔊 قراءة صوتية: «" + text.take(40) + "» (${"%.1f".format(pcm.size / rate.toDouble())} ث)")
                        msg = "🔊 بيقرأ (${"%.1f".format(pcm.size / rate.toDouble())} ث)"
                    } catch (t: Throwable) { msg = "⚠ تشغيل الصوت فشل: " + (t.message ?: "").take(60) }
                }
            }
            main.post { log(msg) }
        }.apply { isDaemon = true; name = "tools-tts" }.start()
    }

    /** OCR على صورة. بيرجّع النص المقروء (أو رسالة خطأ تبدأ بـ⚠) */
    fun ocrRead(bmp: Bitmap): String {
        val h = ocrHandle()
        if (h == 0L) return "⚠ OCR مش جاهز: " + (if (!libsReady()) "نزّل «مكتبات التشغيل» من المركز" else if (ready(OCR_ID) == null) "نزّل «قراءة الترجمة المحروقة» من المركز" else "فشل التهيئة: " + lastErr().take(100))
        var b = bmp
        val mx = maxOf(b.width, b.height)
        if (mx > 1280) { val s = 1280f / mx; b = Bitmap.createScaledBitmap(b, (b.width * s).toInt(), (b.height * s).toInt(), true) }
        val px = IntArray(b.width * b.height)
        b.getPixels(px, 0, b.width, 0, 0, b.width, b.height)
        return try { OcrLib.nRun(h, px, b.width, b.height).ifBlank { "（مفيش نص متعرّف عليه）" } } catch (t: Throwable) { "⚠ OCR فشل: " + (t.message ?: "").take(60) }
    }

    // ── أزرار «جرّب» — عينات مصنوعة محليًا ونتيجة ظاهرة ──
    private fun tone(sec: Double, hz: Double, noise: Double = 0.0): FloatArray {
        val n = (sec * 16000).toInt()
        val rnd = java.util.Random(42)
        return FloatArray(n) { i -> (Math.sin(2 * Math.PI * hz * i / 16000.0) * 0.4 + (rnd.nextDouble() - 0.5) * noise).toFloat() }
    }
    private fun silence(sec: Double) = FloatArray((sec * 16000).toInt())

    private fun tryTest(act: Activity, log: (String) -> Unit, kind: String) {
        Thread {
            try {
                if (!libsReady()) { log("⚠ نزّل «⚙ مكتبات التشغيل» من المركز الأول"); return@Thread }
                when (kind) {
                    "vad" -> {
                        val h = vadHandle(); if (h == 0L) { log("⚠ فشل التهيئة: " + lastErr().take(100)); return@Thread }
                        val pcm = silence(1.0) + tone(1.5, 300.0) + silence(1.0)
                        val sp = VadLib.nSegs(h, pcm)
                        if (sp != null && sp.size >= 2) log("✅ VAD شغّال: لقى ${sp.size / 2} مقطع كلام — من ${"%.1f".format(sp[0])} ث لـ ${"%.1f".format(sp[1])} ث (المتوقع ~1.0 ← ~2.5)")
                        else log("⚠ VAD رجّع من غير مقاطع — جرّب «إعادة تحميل» للموديل")
                    }
                    "dnz" -> {
                        val h = dnzHandle(); if (h == 0L) { log("⚠ فشل التهيئة: " + lastErr().take(100)); return@Thread }
                        val noisy = tone(2.0, 440.0, 0.6)
                        val out = DnzLib.nRun(h, noisy)
                        if (out != null && out.size > 1600) {
                            val rin = Math.sqrt(noisy.map { it * it }.average()); val rout = Math.sqrt(out.map { it * it }.average())
                            log("✅ التنقية شغّالة: ${out.size} عينة طلعت من ${noisy.size} · شدة الصوت ${"%.3f".format(rin)} ← ${"%.3f".format(rout)}")
                        } else log("⚠ التنقية رجّعت فاضي — جرّب «إعادة تحميل»")
                    }
                    "kara" -> {
                        val h = KaraokeTool.handle(); if (h == 0L) { log("⚠ فشل التهيئة: " + KaraokeTool.lastErr().take(100)); return@Thread }
                        val n2 = 44100 * 3
                        val pcm = FloatArray(n2 * 2)
                        for (i in 0 until n2) { val t = i.toDouble() / 44100.0; val v = (Math.sin(2 * Math.PI * 280.0 * t) * 0.4 + Math.sin(2 * Math.PI * 565.0 * t) * 0.2).toFloat(); pcm[2 * i] = v; pcm[2 * i + 1] = v }
                        val stems = SepLib.nStems(h)
                        val out = SepLib.nRun(h, pcm, 44100)
                        if (out != null && out.size >= pcm.size / 2) log("✅ الكاريوكي شغّال: $stems مخرج · ${out.size} عينة طلعت من ${pcm.size} (عينة صناعية — جودة الفصل بتتقاس على أغنية حقيقية)")
                        else log("⚠ الفصل رجّع فاضي — جرّب «إعادة تحميل» للموديل")
                    }
                    "pnc" -> {
                        val h = pncHandle(); if (h == 0L) { log("⚠ فشل التهيئة: " + lastErr().take(100)); return@Thread }
                        val r = PncLib.nAdd(h, "hello how are you today")
                        if (r.any { it == ',' || it == '.' || it == '?' }) log("✅ الترقيم شغّال: «hello how are you today» ← «$r»")
                        else log("⚠ الترقيم مشايلش حاجة: «$r» — جرّب «إعادة تحميل»")
                    }
                    "dia" -> {
                        val h = diaHandle(); if (h == 0L) { log("⚠ فشل التهيئة: " + lastErr().take(100)); return@Thread }
                        val pcm = tone(3.0, 250.0) + silence(0.5) + tone(3.0, 420.0)
                        val raw = DiaLib.nRun(h, pcm)
                        val ls = raw.split("\n").filter { it.isNotBlank() }
                        if (ls.isNotEmpty()) log("✅ المتكلمين شغّال: ${ls[0]} متكلم · ${ls.size - 1} مقطع (عينة صناعية بنغمتين — الأرقام تقريبية)")
                        else log("⚠ المتكلمين رجّع فاضي — جرّب «إعادة تحميل»")
                    }
                    "ocr" -> {
                        val h = ocrHandle(); if (h == 0L) { log("⚠ فشل التهيئة: " + lastErr().take(100)); return@Thread }
                        val bmp = Bitmap.createBitmap(420, 120, Bitmap.Config.ARGB_8888)
                        val cv = android.graphics.Canvas(bmp)
                        cv.drawColor(android.graphics.Color.WHITE)
                        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.BLACK; textSize = 72f }
                        cv.drawText("HELLO 123", 20f, 85f, p)
                        val r = ocrRead(bmp)
                        if (!r.startsWith("⚠") && r.uppercase().contains("HELLO")) log("✅ OCR شغّال: قرا «$r» من صورة اتكتب عليها HELLO 123")
                        else log("⚠ OCR قرا «$r» والمتوقع HELLO 123 — لو المفتاح على ياباني بدّله، أو جرّب «إعادة تحميل»")
                    }
                    "tts" -> {
                        val h = ttsHandle(); if (h == 0L) { log("⚠ فشل التهيئة: " + (if (ready(TTS_ID) != null && espeakDir(ready(TTS_ID)!!) == null) "بيانات espeak مش متفكوكة — جرّب «إعادة تحميل»" else lastErr().take(100))); return@Thread }
                        say("أهلا بيك في جوي بوي", log)
                    }
                }
            } catch (t: Throwable) { log("⚠ التجربة فشلت: " + (t.message ?: t.javaClass.simpleName).take(120)) }
        }.apply { isDaemon = true; name = "tools-try" }.start()
    }
}
