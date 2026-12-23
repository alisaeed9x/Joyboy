package com.tttt.subtitler

import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * (v2155) جسر Tiny-Voca — دالة JNI صغيرة جوه نفس المكتبة الأصلية svbridge (مفيش مكتبة جديدة ومفيش Gradle).
 * الموديل مش Piper/VITS زي جسر القراءة الصوتية القديم، فبيحتاج جلسة ONNX Runtime مباشرة: tokens/stress/voice/speed/pitch_shift/pitch_range.
 * المكتبة المنزّلة libonnxruntime.so هي نفسها اللي بتنزّلها محركات التفريغ المحلي — مفيش تحميل زيادة.
 * الاسم مرتبط بأسماء دوال C++ — مايتغيّرش.
 */
object TvLib {
    @Volatile var loaded = false
        private set
    @Volatile private var tried = false

    /** التحميل كسول ومأجّل: ممنوع يحصل وقت فتح التطبيق */
    @Synchronized fun ensure(): Boolean {
        if (!tried) { tried = true; try { System.loadLibrary("svbridge"); loaded = true } catch (_: Throwable) { loaded = false } }
        return loaded
    }

    @JvmStatic external fun nLoad(libDir: String, model: String, threads: Int): Long
    @JvmStatic external fun nFree(h: Long)
    @JvmStatic external fun nRate(h: Long): Int
    @JvmStatic external fun nGen(h: Long, tokens: LongArray, stress: LongArray, voice: Int, speed: Float, pitchShift: Float, pitchRange: Float): FloatArray?
    @JvmStatic external fun nLastErr(): String
}

/** WAV صغير: كتابة PCM 16-bit وقراءة الترويسة (مدة/معدل) — من غير أي مكتبة */
object DubWav {
    fun write(f: File, pcm: FloatArray, rate: Int, peakTarget: Float = 0.95f): Boolean {
        if (pcm.isEmpty() || rate <= 0) return false
        var peak = 0f
        for (v in pcm) { val a = if (v < 0) -v else v; if (a > peak) peak = a }
        val gain = if (peak > 0.0001f) peakTarget / peak else 1f
        return try {
            f.parentFile?.mkdirs()
            FileOutputStream(f).use { o ->
                val data = pcm.size * 2
                fun le32(v: Int) { o.write(v and 0xFF); o.write((v shr 8) and 0xFF); o.write((v shr 16) and 0xFF); o.write((v shr 24) and 0xFF) }
                fun le16(v: Int) { o.write(v and 0xFF); o.write((v shr 8) and 0xFF) }
                o.write("RIFF".toByteArray()); le32(36 + data); o.write("WAVE".toByteArray())
                o.write("fmt ".toByteArray()); le32(16); le16(1); le16(1); le32(rate); le32(rate * 2); le16(2); le16(16)
                o.write("data".toByteArray()); le32(data)
                val buf = ByteArray(4096); var n = 0
                for (v in pcm) {
                    val s = (v * gain * 32767f).toInt().coerceIn(-32768, 32767)
                    buf[n++] = (s and 0xFF).toByte()
                    buf[n++] = ((s shr 8) and 0xFF).toByte()
                    if (n >= buf.size) { o.write(buf, 0, n); n = 0 }
                }
                if (n > 0) o.write(buf, 0, n)
            }
            true
        } catch (e: Throwable) { LogStore.err("Wav:write", e); false }
    }

    /** (معدل العينات, القنوات, المدة بالمللي) — 0,0,0 لو الملف مش مفهوم */
    fun info(f: File): Triple<Int, Int, Long> {
        if (!f.isFile || f.length() < 44) return Triple(0, 0, 0L)
        return try {
            RandomAccessFile(f, "r").use { r ->
                val hdr = ByteArray(12); r.readFully(hdr)
                if (String(hdr, 0, 4) != "RIFF") return Triple(0, 0, 0L)
                var rate = 0; var ch = 0; var bits = 16
                var dataLen = 0L
                var pos = 12L
                val len = r.length()
                while (pos + 8 <= len) {
                    r.seek(pos)
                    val id = ByteArray(4); r.readFully(id)
                    val sz = r.readInt().let { ((it and 0xFF) shl 24) or ((it shr 8 and 0xFF) shl 16) or ((it shr 16 and 0xFF) shl 8) or (it ushr 24 and 0xFF) }
                    val name = String(id)
                    if (name == "fmt ") {
                        val b = ByteArray(16); r.readFully(b)
                        ch = ((b[2].toInt() and 0xFF) or ((b[3].toInt() and 0xFF) shl 8))
                        rate = (b[4].toInt() and 0xFF) or ((b[5].toInt() and 0xFF) shl 8) or ((b[6].toInt() and 0xFF) shl 16) or ((b[7].toInt() and 0xFF) shl 24)
                        bits = ((b[14].toInt() and 0xFF) or ((b[15].toInt() and 0xFF) shl 8))
                    } else if (name == "data") {
                        dataLen = if (sz > 0) sz.toLong() else (len - pos - 8)
                        break
                    }
                    pos += 8 + sz + (sz and 1)
                }
                val bytesPerSec = (rate.toLong() * ch.coerceAtLeast(1) * (bits / 8).coerceAtLeast(1))
                val ms = if (bytesPerSec > 0) dataLen * 1000L / bytesPerSec else 0L
                Triple(rate, ch, ms)
            }
        } catch (_: Throwable) { Triple(0, 0, 0L) }
    }
}

/**
 * (v2155) موديل Tiny-Voca Arabic v2.1 في مركز الموديلات — بطاقة حقيقية بروابط وبصمات SHA-256.
 * المصدر الرسمي: https://huggingface.co/oddadmix/tiny-voca-arabic-v2.1 (Apache-2.0).
 * البصمات دي محسوبة من الملفات نفسها المنشورة على المصدر (مش من الخطة).
 */
object DubModels {
    const val LIBS_ID = "dub_tts_libs"
    const val MODEL_ID = "dub_tts_tinyvoca"

    private const val LIBS_URL = "https://github.com/alisaeed9x/Joyboy/releases/download/plugins-v1/"
    private const val HF = "https://huggingface.co/oddadmix/tiny-voca-arabic-v2.1/resolve/main/"
    const val LICENSE = "Apache-2.0 (tiny-voca-arabic v2.1 / ONNX Runtime) — حر"

    private const val SHA_MODEL = "5e4d26c9188345142080dd84f1382678e8ec066798bdf36607a42ad23ab2d1ca"
    private const val SHA_MODEL_JSON = "e622c35c3a872633b6655da174fd20fc26572816f321678c3c379d9f8031a984"
    private const val SHA_CONFIG = "22359e75b39a748363bc2ec6e06a3c59193239cb7683b76bcd80f0d56657f848"
    private const val SHA_LICENSE = "cfc7749b96f63bd31c3c42b5c471bf756814053e847c10f3eb003417bc523d30"

    private fun abi(): String = if (android.os.Process.is64Bit()) "arm64-v8a" else "armeabi-v7a"

    /** بدايل Tiny-Voca من نفس العيلة: نفس المدخلات ونفس ترتيب الأصوات التمانية */
    class Variant(val id: String, val entryId: String, val name: String, val repo: String, val mb: Int, val minBytes: Long)
    val VARIANTS = listOf(
        Variant("tinyvoca", MODEL_ID, "Tiny-Voca v2.1", "tiny-voca-arabic-v2.1", 22, 21_000_000L),
        Variant("microvoca", "dub_tts_microvoca", "Micro-Voca (أخف)", "micro-voca-arabic", 12, 8_000_000L),
        Variant("nanovoca", "dub_tts_nanovoca", "Nano-Voca (أخف كمان)", "nano-voca-arabic", 8, 3_000_000L)
    )
    fun variant(id: String): Variant = VARIANTS.firstOrNull { it.id == id } ?: VARIANTS[0]

    @Volatile private var done = false

    fun attach() {
        if (done) return
        done = true
        try {
            val abi = abi()
            val secD = "دبلجة: صوت عربي على الجهاز (Tiny-Voca)"
            ModelDl.register(listOf(
                ModelDl.Entry(LIBS_ID, "🎙 دبلجة عربية (Tiny-Voca)", "⚙ مكتبة التشغيل ($abi)", if (abi == "arm64-v8a") 15 else 11,
                    "مكتبة ONNX Runtime اللي بتشغّل موديل الصوت — نفس المكتبة اللي محركات التفريغ المحلي بتستخدمها", LICENSE, "dub-libs",
                    listOf(ModelDl.Part(LIBS_URL + "libonnxruntime." + abi + ".so", "libonnxruntime.so", 10_000_000L)),
                    45, 0xFF6D4C41.toInt(), "", false, "🎙 دبلجة عربية (Tiny-Voca)", secD, "ar", "audio", "runtime"),
                ModelDl.Entry(MODEL_ID, "🎙 دبلجة عربية (Tiny-Voca)", "🎙 موديل Tiny-Voca Arabic v2.1", 22,
                    "٨ أصوات عربية فصحى (٤ أنماط × ذكر/أنثى) — ٢٤ كيلوهرتز، بيشتغل على الجهاز من غير نت", LICENSE, "dub-tinyvoca",
                    listOf(
                        ModelDl.Part(HF + "onnx/model.onnx", "model.onnx", 21_000_000L, false, SHA_MODEL),
                        ModelDl.Part(HF + "onnx/model.json", "model.json", 500L, false, SHA_MODEL_JSON),
                        ModelDl.Part(HF + "config.json", "config.json", 300L, false, SHA_CONFIG),
                        ModelDl.Part(HF + "LICENSE", "LICENSE", 5000L, false, SHA_LICENSE),
                        // ملفات الواجهة العربية المصدرية — للتدقيق على الجهاز (الكود المشغّل نسخة Kotlin في DubArabic.kt)
                        ModelDl.Part(HF + "code/arabic_frontend.py", "arabic_frontend.py", 8000L),
                        ModelDl.Part(HF + "code/text.py", "text.py", 3000L),
                        ModelDl.Part(HF + "code/numbers.py", "numbers.py", 1500L)
                    ),
                    45, 0xFF6D4C41.toInt(), "", true, "🎙 دبلجة عربية (Tiny-Voca)", secD, "ar", "audio", "tts")
            ))
            ModelDl.register(VARIANTS.drop(1).map { v ->
                val base = "https://huggingface.co/oddadmix/" + v.repo + "/resolve/main/"
                ModelDl.Entry(v.entryId, "🎙 دبلجة عربية (Tiny-Voca)", "🎙 " + v.name, v.mb,
                    "بديل أصغر وأسرع من Tiny-Voca — نفس الأصوات التمانية", LICENSE, "dub-" + v.id,
                    listOf(
                        ModelDl.Part(base + "onnx/model.onnx", "model.onnx", v.minBytes),
                        ModelDl.Part(base + "onnx/model.json", "model.json", 500L),
                        ModelDl.Part(base + "config.json", "config.json", 100L)
                    ),
                    45, 0xFF6D4C41.toInt(), "", false, "🎙 دبلجة عربية (Tiny-Voca)", secD, "ar", "audio", "tts")
            })
            val mmsUrl = "https://huggingface.co/willwade/mms-tts-multilingual-models-onnx/resolve/main/ara/"
            ModelDl.register(listOf(ModelDl.Entry(MmsTts.ENTRY_ID, "🎙 دبلجة عربية (Tiny-Voca)", "🎙 " + MmsTts.NAME, 145,
                "صوت عربي أوفلاين من Meta (ترخيص غير تجاري) — محتاج كمان مكتبات تشغيل سينس فويس", "CC-BY-NC-4.0", "dub-mms-ara",
                listOf(
                    ModelDl.Part(mmsUrl + "model.onnx", "model.onnx", 30_000_000L),
                    ModelDl.Part(mmsUrl + "tokens.txt", "tokens.txt", 50L)
                ),
                45, 0xFF6D4C41.toInt(), "", false, "🎙 دبلجة عربية (Tiny-Voca)", secD, "ar", "audio", "tts")))
            DubMoreModels.attach()
            DubTkModel.attach()
        } catch (e: Throwable) { LogStore.err("DubModels:attach", e) }
    }

    fun libsDir(): File? = ModelDl.byId(LIBS_ID)?.let { ModelDl.ready(it) }
    fun modelDir(id: String = "tinyvoca"): File? = ModelDl.byId(variant(id).entryId)?.let { ModelDl.ready(it) }

    /** ملفات الموديل جاهزة ومتحققة؟ (البصمة بتتحقق وقت التنزيل في ModelDl) */
    fun ready(id: String = "tinyvoca"): Boolean = libsDir() != null && modelDir(id) != null

    fun whyNot(id: String = "tinyvoca"): String = when {
        !TvLib.ensure() -> "جسر الصوت مش متاح على الجهاز"
        libsDir() == null -> "مكتبة التشغيل مش متنزّلة — من «المزيد ← مركز الموديلات»"
        modelDir(id) == null -> "موديل " + variant(id).name + " مش متنزّل — من «المزيد ← مركز الموديلات»"
        else -> ""
    }
}

/**
 * (v2155) محرك الصوت الأساسي المعتمد: Tiny-Voca Arabic v2.1 على الجهاز.
 * القسم ٣.٤ من الخطة: قرار ثابت لكل شخصية (voiceIndex) + سرعة/طبقة محفوظة، والمدخلات tokens/stress.
 * المحرك مش بديل ولا احتياطي — ده المحرك الأساسي؛ Android TTS بيتفتح بس لو ملفاته مش موجودة (وبإعلان واضح).
 */
class TinyVocaTts(override val id: String = "tinyvoca") : DubTtsPlugin {
    override val label = DubModels.variant(id).name + " (على الجهاز)"
    override val caps = DubCaps(languages = listOf("ar"), offline = true, streaming = false, overlap = true, ramMb = 120)

    @Volatile private var h = 0L
    @Volatile private var rate = 24000
    @Volatile override var lastError = ""
        private set

    override fun ready(): Boolean = DubModels.ready(id)

    override fun whyNot(): String = DubModels.whyNot(id)

    override fun open(): Boolean {
        if (h != 0L) return true
        val libs = DubModels.libsDir() ?: run { lastError = DubModels.whyNot(id); return false }
        val md = DubModels.modelDir(id) ?: run { lastError = DubModels.whyNot(id); return false }
        val model = File(md, "model.onnx")
        if (!model.isFile) { lastError = "ملف الموديل مش موجود"; return false }
        if (!TvLib.ensure()) { lastError = "جسر الصوت (svbridge) مش اتحمّل على الجهاز"; return false }
        val t0 = System.currentTimeMillis()
        val hh = try { TvLib.nLoad(libs.absolutePath, model.absolutePath, 2) } catch (e: Throwable) { LogStore.err("TinyVoca:load", e); 0L }
        if (hh == 0L) {
            val err = try { TvLib.nLastErr() } catch (_: Throwable) { "" }
            lastError = if (err.isBlank()) "تحميل الموديل فشل" else err.take(240)
            LogStore.add("🎙 دبلجة: ✗ Tiny-Voca مش اتحمّل — " + lastError)
            return false
        }
        h = hh
        rate = try { TvLib.nRate(hh).let { if (it > 0) it else 24000 } } catch (_: Throwable) { 24000 }
        LogStore.add("🎙 دبلجة: Tiny-Voca جاهز (" + rate + " هرتز · " + (System.currentTimeMillis() - t0) + "م.ث)")
        return true
    }

    override fun close() {
        val x = h; h = 0L
        if (x != 0L) try { TvLib.nFree(x) } catch (_: Throwable) {}
    }

    /** تقسيم النص الطويل على حدود الكلمات (ويفضّل بعد علامة وقف) */
    private fun pieces(t: String): List<String> {
        if (t.length <= 220) return listOf(t)
        val out = ArrayList<String>()
        val sb = StringBuilder()
        for (w in t.split(Regex("\\s+"))) {
            if (sb.isNotEmpty() && sb.length + w.length > 220) { out.add(sb.toString()); sb.setLength(0) }
            if (sb.isNotEmpty()) sb.append(' ')
            sb.append(w)
            if (sb.length > 120 && w.isNotEmpty() && w.last() in "،.؟!؛,?;:") { out.add(sb.toString()); sb.setLength(0) }
        }
        if (sb.isNotEmpty()) out.add(sb.toString())
        return out
    }

    private fun join(list: List<FloatArray>, gap: Int): FloatArray? {
        if (list.isEmpty()) return null
        if (list.size == 1) return list[0]
        val all = FloatArray(list.sumOf { it.size } + gap * (list.size - 1))
        var at = 0
        for (p in list) { p.copyInto(all, at); at += p.size + gap }
        return all
    }

    override fun synth(text: String, sp: DubSpeaker, speed: Float, out: File): DubAsset? {
        lastError = ""
        val clean = text.trim()
        if (clean.isEmpty()) { lastError = "نص فاضي"; return null }
        val phs = pieces(clean).mapNotNull { DubArabic.phonemize(it) }
        if (phs.isEmpty()) { lastError = "مفيش حاجة تتنطق في الجملة"; return null }
        if (phs.any { it.size > DubArabic.MAX_TOKENS }) { lastError = "الجملة أطول من حد الموديل"; return null }
        if (!open()) return null
        val vi = if (sp.voiceIndex in 0..7) sp.voiceIndex else 0
        val t0 = System.currentTimeMillis()
        val pcm = try {
            val got = ArrayList<FloatArray>()
            for (ph in phs) {
                val one = TvLib.nGen(h, ph.ids, ph.stress, vi, speed.coerceIn(0.6f, 1.6f), sp.pitch, sp.pitchRange.coerceIn(0.5f, 1.6f))
                if (one == null || one.isEmpty()) { got.clear(); break }
                got.add(one)
            }
            join(got, rate / 12)
        } catch (e: Throwable) { LogStore.err("TinyVoca:gen", e); null }
        if (pcm == null || pcm.isEmpty()) {
            lastError = try { TvLib.nLastErr() } catch (_: Throwable) { "" }.ifBlank { "التوليد رجّع صوت فاضي" }
            LogStore.add("🎙 دبلجة: ✗ توليد فشل — " + lastError.take(160))
            return null
        }
        if (!DubWav.write(out, pcm, rate)) { lastError = "كتابة ملف الصوت فشلت"; return null }
        val ms = pcm.size * 1000L / rate
        LogStore.add("🎙 دبلجة: جملة صوت " + (ms / 1000.0).toString().take(4) + "ث · صوت " + vi + " · " + (System.currentTimeMillis() - t0) + "م.ث")
        return DubAsset("", out.absolutePath, ms, rate, sp.id, id, DubModels.variant(id).repo)
    }
}

/**
 * (v2155) احتياطي معلن: صوت أندرويد العربي. مش المحرك الأساسي ومش بديل صامت —
 * بيتفتح بس لو ملفات Tiny-Voca مش متنزّلة، والتطبيق بيقول كده في اللوج وفي سطر الحالة (القسم ٣.١.٦).
 */
class AndroidTts(private val act: Activity) : DubTtsPlugin {
    override val id = "android"
    override val label = "صوت الموبايل العربي (احتياطي)"
    override val caps = DubCaps(languages = listOf("ar"), offline = true, streaming = false, overlap = true, ramMb = 40)

    private var tts: TextToSpeech? = null
    @Volatile private var ok = false
    @Volatile override var lastError = ""
        private set
    private val n = AtomicInteger(0)

    override fun ready(): Boolean = true
    override fun whyNot(): String = ""

    override fun open(): Boolean {
        if (tts != null && ok) return true
        val latch = CountDownLatch(1)
        try {
            val made = TextToSpeech(act.applicationContext) { _ -> latch.countDown() }
            tts = made
            latch.await(12, TimeUnit.SECONDS)
            // اللغة بتتظبط بعد ما التهيئة تخلص (الاستدعاء جاي من خيط تاني، فالاعتماد على ترتيب الكولباك مش أمان)
            val lang = try { made.setLanguage(Locale("ar")) } catch (_: Throwable) { TextToSpeech.LANG_NOT_SUPPORTED }
            ok = lang >= TextToSpeech.LANG_AVAILABLE
        } catch (e: Throwable) { LogStore.err("AndroidTts:open", e) }
        if (!ok) {
            lastError = "مفيش صوت عربي على الموبايل — نزّله من إعدادات «تحويل النص لكلام»"
            return false
        }
        try {
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) {}
                override fun onDone(id: String?) {}
                @Deprecated("Deprecated in Java")
                override fun onError(id: String?) {}
            })
        } catch (_: Throwable) {}
        return true
    }

    override fun close() { try { tts?.shutdown() } catch (_: Throwable) {}; tts = null; ok = false }

    override fun synth(text: String, sp: DubSpeaker, speed: Float, out: File): DubAsset? {
        lastError = ""
        if (text.isBlank()) { lastError = "نص فاضي"; return null }
        if (!open()) return null
        val t = tts ?: run { lastError = "محرك الصوت مش جاهز"; return null }
        return try {
            out.parentFile?.mkdirs()
            try { if (out.exists()) out.delete() } catch (_: Throwable) {}
            val id = "dub" + n.incrementAndGet()
            val latch = CountDownLatch(1)
            val err = arrayOfNulls<String>(1)
            t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(uid: String?) {}
                override fun onDone(uid: String?) { latch.countDown() }
                @Deprecated("Deprecated in Java")
                override fun onError(uid: String?) { err[0] = "خطأ في النطق"; latch.countDown() }
                override fun onError(uid: String?, errorCode: Int) { err[0] = "خطأ " + errorCode; latch.countDown() }
            })
            // طبقة مختلفة لكل شخصية عشان الأصوات تفضل متمايزة في الوضع الاحتياطي
            val vi = if (sp.voiceIndex in 0..7) sp.voiceIndex else 0
            t.setPitch(floatArrayOf(1.25f, 0.85f, 1.12f, 0.95f, 1.38f, 0.75f, 1.18f, 0.90f)[vi])   // (v2195) زوجي أنثى عالي · فردي ذكر أوطى
            t.setSpeechRate(speed.coerceIn(0.6f, 1.6f))
            val params = Bundle()
            params.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1f)
            val r = t.synthesizeToFile(text, params, out, id)
            if (r != TextToSpeech.SUCCESS) { lastError = "الموبايل رفض تحويل النص لملف (code=" + r + ")"; return null }
            latch.await(25, TimeUnit.SECONDS)
            if (err[0] != null) { lastError = err[0] ?: ""; return null }
            val (rate, _ch, ms) = DubWav.info(out)
            if (rate <= 0 || ms <= 0) { lastError = "ملف الصوت الاحتياطي مش مفهوم"; return null }
            DubAsset("", out.absolutePath, ms, rate, sp.id, "android", "")
        } catch (e: Throwable) {
            lastError = (e.message ?: e.javaClass.simpleName).take(120)
            LogStore.err("AndroidTts:synth", e)
            null
        }
    }
}

/**
 * صوت Gemini TTS (سحابي): النص + الإحساس كتعليمات أداء، والرد WAV 24kHz.
 * بيلف على مفاتيح جيميناي، واللي ياخد 429 بيرتاح دقيقة.
 */
class GeminiTts(override val id: String) : DubTtsPlugin {
    companion object {
        const val LITE = "gtts-lite"
        const val FULL = "gtts"
        fun isGemini(id: String) = id == LITE || id == FULL
        fun nameOf(id: String) = if (id == FULL) "صوت جيميناي (تمثيل أقوى)" else "صوت جيميناي (سريع)"
        /** بترتيب أصوات الدبلجة: زوجي أنثى · فردي ذكر */
        private val VOICES = listOf("Kore", "Puck", "Leda", "Charon", "Aoede", "Fenrir", "Sulafat", "Orus")
    }
    override val label = nameOf(id)
    override val caps = DubCaps(languages = listOf("ar"), offline = false, streaming = false, overlap = true, ramMb = 0)
    private val model = if (id == FULL) "gemini-3.8-flash-tts" else "gemini-3.8-flash-lite-tts"
    /** الإحساس للجملة الجاية (بيتظبط من خيط التوليد الواحد قبل synth) */
    @Volatile var style = ""
    @Volatile override var lastError = ""
        private set
    private val cool = HashMap<String, Long>()

    private fun keys(): List<String> = try { EngineRegistry.ALL.flatMap { it.dubSpeechKeys() }.filter { it.isNotBlank() } } catch (_: Throwable) { emptyList() }
    override fun ready(): Boolean = keys().isNotEmpty()
    override fun whyNot(): String = if (ready()) "" else "مفيش مفتاح جيميناي"
    override fun open(): Boolean { if (!ready()) { lastError = whyNot(); return false }; return true }
    override fun close() {}

    override fun synth(text: String, sp: DubSpeaker, speed: Float, out: File): DubAsset? {
        lastError = ""
        val part = org.json.JSONObject().put("text", text.trim())
        if (style.isNotBlank() && style != "neutral") part.put("speech_metadata", org.json.JSONObject().put("style", style))
        val voice = VOICES[if (sp.voiceIndex in 0..7) sp.voiceIndex else 0]
        val body = org.json.JSONObject()
            .put("contents", org.json.JSONArray().put(org.json.JSONObject().put("role", "user").put("parts", org.json.JSONArray().put(part))))
            .put("generationConfig", org.json.JSONObject()
                .put("responseModalities", org.json.JSONArray().put("AUDIO"))
                .put("speechConfig", org.json.JSONObject().put("voiceConfig", org.json.JSONObject().put("voice", voice))))
            .toString().toByteArray(Charsets.UTF_8)
        // محاولتين: لو كل المفاتيح مستنية الحد، نستنى لحد أقرب واحد يفتح
        for (round in 0..1) {
            val all = keys()
            val now = System.currentTimeMillis()
            val free = all.filter { (cool[it] ?: 0L) <= now }
            if (free.isEmpty()) {
                if (all.isEmpty() || round == 1) break
                val wait = (all.minOf { cool[it] ?: now } - now).coerceIn(1000L, 60_000L)
                LogStore.add("🎙 دبلجة: حد صوت جيميناي — مستني " + (wait / 1000) + "ث")
                try { Thread.sleep(wait) } catch (_: Throwable) { return null }
                continue
            }
            for (key in free) {
                var c: java.net.HttpURLConnection? = null
                try {
                    c = java.net.URL("https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent").openConnection() as java.net.HttpURLConnection
                    c.requestMethod = "POST"; c.doOutput = true; c.connectTimeout = 15000; c.readTimeout = 60000
                    c.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    c.setRequestProperty("x-goog-api-key", key)
                    c.outputStream.use { it.write(body) }
                    val code = c.responseCode
                    if (code != 200) {
                        lastError = "صوت جيميناي: HTTP " + code
                        if (code == 429) cool[key] = System.currentTimeMillis() + 60_000L
                        LogStore.add("🎙 دبلجة: ✗ " + lastError)
                        continue
                    }
                    val txt = c.inputStream.bufferedReader().use { it.readText() }
                    val data = org.json.JSONObject(txt).getJSONArray("candidates").getJSONObject(0).getJSONObject("content")
                        .getJSONArray("parts").getJSONObject(0).getJSONObject("inlineData").getString("data")
                    out.parentFile?.mkdirs()
                    out.writeBytes(android.util.Base64.decode(data, android.util.Base64.DEFAULT))
                    val (rate, _, ms) = DubWav.info(out)
                    if (rate <= 0 || ms <= 0) { lastError = "صوت جيميناي رجّع ملف مش مفهوم"; return null }
                    return DubAsset("", out.absolutePath, ms, rate, sp.id, id, model)
                } catch (e: Throwable) {
                    lastError = "صوت جيميناي: " + (e.message ?: e.javaClass.simpleName).take(100)
                    LogStore.add("🎙 دبلجة: ✗ " + lastError)
                } finally { try { c?.disconnect() } catch (_: Throwable) {} }
            }
        }
        return null
    }
}

/** جسر sherpa-onnx للقراءة (الكود الأصلي في svbridge.cpp) */
object TtsLib {
    @JvmStatic external fun nLoad(libDir: String, model: String, tokens: String, dataDir: String, threads: Int): Long
    @JvmStatic external fun nFree(h: Long)
    @JvmStatic external fun nRate(h: Long): Int
    @JvmStatic external fun nGen(h: Long, text: String, speed: Float): FloatArray?
}

/**
 * صوت أوفلاين تاني (مش من عيلة Voca): Meta MMS عربي — VITS بيقرا الحروف مباشرة، صوت راجل واحد 16kHz.
 * بيشتغل بمكتبات sherpa-onnx بتاعة سينس فويس. أصوات الشخصيات بتتفرّق بطبقة الصوت وقت التشغيل.
 */
class MmsTts : DubTtsPlugin {
    companion object {
        const val ID = "mms"
        const val NAME = "MMS عربي (أوفلاين)"
        const val ENTRY_ID = "dub_tts_mms_ara"
        fun modelDir(): File? = ModelDl.byId(ENTRY_ID)?.let { ModelDl.ready(it) }
        fun ready(): Boolean = SensePlug.libsDir() != null && modelDir() != null
    }
    override val id = ID
    override val label = NAME
    override val caps = DubCaps(languages = listOf("ar"), offline = true, streaming = false, overlap = true, ramMb = 300)
    private var h = 0L
    @Volatile override var lastError = ""
        private set

    override fun ready(): Boolean = Companion.ready()
    override fun whyNot(): String = when {
        SensePlug.libsDir() == null -> "مكتبات التشغيل مش متنزّلة"
        modelDir() == null -> "موديل MMS العربي مش متنزّل"
        else -> ""
    }

    @Synchronized override fun open(): Boolean {
        if (h != 0L) return true
        val libs = SensePlug.libsDir()
        val md = modelDir()
        if (libs == null || md == null) { lastError = whyNot(); return false }
        if (!SvLib.ensure()) { lastError = "جسر الصوت مش متاح على الجهاز ده"; return false }
        h = try { TtsLib.nLoad(libs.absolutePath, File(md, "model.onnx").absolutePath, File(md, "tokens.txt").absolutePath, "", 2) }
            catch (e: Throwable) { LogStore.err("Mms:load", e); 0L }
        if (h == 0L) lastError = try { SvLib.nLastErr() } catch (_: Throwable) { "فشل تحميل موديل MMS" }
        return h != 0L
    }

    @Synchronized override fun synth(text: String, sp: DubSpeaker, speed: Float, out: File): DubAsset? {
        lastError = ""
        if (!open()) return null
        val pcm = try { TtsLib.nGen(h, text.trim(), speed.coerceIn(0.6f, 1.6f)) } catch (e: Throwable) { LogStore.err("Mms:gen", e); null }
        if (pcm == null || pcm.isEmpty()) { lastError = "MMS ماطلّعش صوت للجملة"; return null }
        val rate = try { TtsLib.nRate(h) } catch (_: Throwable) { 16000 }
        out.parentFile?.mkdirs()
        if (rate <= 0 || !DubWav.write(out, pcm, rate)) { lastError = "كتابة ملف الصوت فشلت"; return null }
        val ms = pcm.size * 1000L / rate
        return DubAsset("", out.absolutePath, ms, rate, sp.id, ID, "mms-tts-ara")
    }

    @Synchronized override fun close() {
        if (h != 0L) { try { TtsLib.nFree(h) } catch (_: Throwable) {}; h = 0L }
    }
}
