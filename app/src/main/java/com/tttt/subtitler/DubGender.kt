package com.tttt.subtitler

import java.io.File

/**
 * (v2241) موديل «راجل ولا ست» من صوت المتكلم نفسه (ECAPA-TDNN · JaesungHuh · MIT · ONNX من Alice-Sabrina-Ivy).
 * دخله عيّنة مونو 16k خام، وخرجه رقمين: [راجل، ست].
 */
object DubGender {
    const val ID = "dub_gender_ecapa"
    private const val SURE = 0.8

    fun attach(group: String, sec: String) {
        val u = "https://huggingface.co/Alice-Sabrina-Ivy/voice-gender-classifier-onnx-q8-v2/resolve/main/onnx/"
        ModelDl.register(listOf(ModelDl.Entry(ID, group, "🚻 راجل ولا ست (من صوت المتكلم)", 16,
            "بيحدد نوع كل متكلم في الدبلجة — محتاج تحديد المتكلمين", "MIT", "dub-gender",
            listOf(ModelDl.Part(u + "model_quantized.onnx", "gender.onnx", 15_000_000L, sha256 = "fdc2dbdcf99b9217977f7472f7d677dd48219c4759ca3f38d0626b600d86c252")),
            46, 0xFF5D4037.toInt(), "", false, group, sec, "ar", "audio", "tts")))
    }

    fun ready(): Boolean = DubModels.libsDir() != null && ModelDl.isReady(ID)

    private var h = 0L
    private val cache = HashMap<String, String>()

    @Synchronized fun close() {
        if (h != 0L) try { TvLib.nFree(h) } catch (_: Throwable) {}
        h = 0L; cache.clear()
    }

    /** "f" / "m"، وفاضي لو الموديل مش جاهز أو مش متأكد. على الخيط الرئيسي: المحفوظ بس */
    @Synchronized fun of(key: String, ref: () -> FloatArray?): String {
        cache[key]?.let { return it }
        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper() || !ready()) return ""
        return try {
            val pcm = ref() ?: return ""
            if (pcm.size < 16000) return ""
            if (h == 0L) {
                val libs = DubModels.libsDir() ?: return ""
                val d = ModelDl.byId(ID)?.let { ModelDl.ready(it) } ?: return ""
                if (!TvLib.ensure()) return ""
                h = TvLib.nLoad(libs.absolutePath, File(d, "gender.onnx").absolutePath, 2)
                if (h == 0L) { LogStore.add("🚻 دبلجة: ✗ " + TvLib.nLastErr().take(120)); return "" }
            }
            val o = TvLib.nGender(h, pcm)
            if (o == null || o.size < 2) { LogStore.add("🚻 دبلجة: ✗ " + TvLib.nLastErr().take(120)); return "" }
            val pf = 1.0 / (1.0 + kotlin.math.exp((o[0] - o[1]).toDouble()))
            val g = if (pf >= SURE) "f" else if (pf <= 1.0 - SURE) "m" else ""
            // عيّنة قصيرة لسه ممكن تكبر: ما بنثبّتش الحكم غير من ٢ ثانية
            if (g.isNotEmpty() && pcm.size >= 32000) cache[key] = g
            LogStore.add("🚻 دبلجة: «" + key.substringAfter(':') + "» = " + (if (g == "f") "ست" else if (g == "m") "راجل" else "مش واضح") + " (" + Math.round(maxOf(pf, 1.0 - pf) * 100) + "%)")
            g
        } catch (e: Throwable) { LogStore.err("DubGender", e); "" }
    }
}
