package com.tttt.subtitler

import android.app.Activity
import android.os.Handler
import android.os.Looper
import java.io.File

/** جسر JNI لكاشف اللغة — نفس مكتبة svbridge (بتتنزّل مكتبات sherpa من مركز الموديلات). الاسم مرتبط بأسماء دوال C++ */
object LidLib {
    fun ensure(): Boolean = SvLib.ensure()
    @JvmStatic external fun nLoad(libDir: String, encoder: String, decoder: String, threads: Int): Long
    @JvmStatic external fun nFree(h: Long)
    @JvmStatic external fun nDetect(h: Long, pcm: FloatArray): String
}

/**
 * (v1585 — فويس علي ٢:١٦م) 🔤 كشف لغة الصوت تلقائيًا قبل بدء الترجمة: ٣ عينات قصيرة من أول الفيديو ← whisper-tiny (sherpa)
 * ← تصويت أغلبية (٢ من ٣ على الأقل) ← اختيار الموديل/اللغة الصح ← بدء فوري من غير سؤال. أوفلاين بالكامل بعد تنزيل الموديل (~٩٨ ميجا، اختياري من مركز الموديلات).
 * الرجوع الآمن: موديل مش منزّل / مكتبات ناقصة / تعادل أو عدم ثقة / فشل فك الصوت ← السلوك الحالي (السؤال أو الافتراضي) من غير أي تعطيل.
 * النطاق (قراري في التنفيذ): مونشاين بس — هو الوحيد اللي «اللغة = موديل لازم يتختار». سينس بيكتشف لغة كل مقطع لوحده أصلًا (قفل الجلسة من v1582)،
 * والسحابي (جيميناي/جروك) بيكتشف تلقائي. لو مونشاين منزّل منه لغة واحدة بس مفيش حاجة تتختار ← مفيش داعي للكشف. ما اتجرّبش على جهاز.
 */
object LidDetect {
    const val MODEL_ID = "lid-model"
    const val ENC_FILE = "tiny-encoder.int8.onnx"
    const val DEC_FILE = "tiny-decoder.int8.onnx"
    private const val HF = "https://huggingface.co/csukuangfj/sherpa-onnx-whisper-tiny/resolve/main/"
    private const val LICENSE = "MIT (OpenAI Whisper) + Apache-2.0 (sherpa-onnx) — حر"
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var handle = 0L
    @Volatile private var running = false
    @Volatile private var lastKey = ""   // آخر فيديو اتكشف — نفس الفيديو مايتكشفش تاني في نفس الجلسة

    /** تسجيل الموديل في مركز الموديلات — بينادى مرة واحدة مع بدء التطبيق (من Core جنب EngineRegistry.attach) */
    fun attach() {
        try {
            ModelDl.register(listOf(
                // (v1593 — طلب علي ٣:٢٤م) المدخل انتقل لقسم «🧰 أدوات ذكية» بنفس شكل باقي الأدوات (جرّب/شارة/إعادة تحميل) بدل قسم لوحده
                ModelDl.Entry(MODEL_ID, "🧰 أدوات ذكية (تحسين الترجمة والصوت)", "🔤 كشف اللغة التلقائي (whisper-tiny)", 98,
                    "بيعرّف لغة الفيديو من عينات صغيرة في أوله ويختار موديل مونشاين الصح — الترجمة تبدأ فورًا من غير سؤال. أوفلاين تمامًا بعد التنزيل. محتاج «⚙ مكتبات التشغيل» (نفس مكتبات سينس فويس) منزّلة",
                    LICENSE, "lid-model",
                    listOf(
                        ModelDl.Part(HF + ENC_FILE, ENC_FILE, 10_000_000L),
                        ModelDl.Part(HF + DEC_FILE, DEC_FILE, 80_000_000L)),
                    40, 0xFF5E35B1.toInt(), "", true, "🧰 أدوات ذكية", "تحسينات اختيارية للترجمة والصوت — كل واحدة بتتنزّل لوحدها وبتشتغل من غير نت", tool = "audio", stage = "lid")))
        } catch (t: Throwable) { LogStore.err("Lid:attach", t) }
        // (v1593) زرار «جرّب»: عينة صناعية على الموديل الحقيقي — بيثبت إن التحميل والتشغيل سليمين (النتيجة على صوت صناعي مش معيار للغة)
        try {
            ModelTry.testers[MODEL_ID] = { _act, log ->
                Thread {
                    try {
                        val h = ensureHandle()
                        if (h == 0L) { log("⚠ فشل التهيئة — نزّل «⚙ مكتبات التشغيل» من المركز الأول أو جرّب «إعادة تحميل»"); return@Thread }
                        val pcm = FloatArray(16000 * 2) { kotlin.math.sin(it * 2.0 * Math.PI * 440.0 / 16000.0).toFloat() * 0.5f }
                        val r = try { LidLib.nDetect(h, pcm).trim() } catch (_: Throwable) { "" }
                        if (r.isNotEmpty()) log("✅ كشف اللغة شغّال: الموديل اتمحّل ورجّع «$r» على عينة صناعية (نتيجة اللغة على صوت صناعي عشوائية — المهم إن المسار بيشتغل)")
                        else log("⚠ الكشف رجّع فاضي — جرّب «إعادة تحميل» للموديل")
                    } catch (t: Throwable) { log("⚠ التجربة فشلت: " + (t.message ?: "").take(60)) }
                }.apply { isDaemon = true; name = "lid-try" }.start()
            }
        } catch (t: Throwable) { LogStore.err("Lid:tester", t) }
    }

    fun ready(): Boolean = ModelDl.byId(MODEL_ID)?.let { ModelDl.ready(it) } != null
    private fun libsDir(): File? = try { SensePlug.libsDir() } catch (_: Throwable) { null }
    private fun modelDir(): File? = ModelDl.byId(MODEL_ID)?.let { ModelDl.ready(it) }

    @Synchronized private fun ensureHandle(): Long {
        if (handle != 0L) return handle
        if (!LidLib.ensure()) return 0L
        val ld = libsDir() ?: return 0L
        val md = modelDir() ?: return 0L
        val h = try { LidLib.nLoad(ld.absolutePath, File(md, ENC_FILE).absolutePath, File(md, DEC_FILE).absolutePath, 2) } catch (_: Throwable) { 0L }
        if (h != 0L) handle = h
        return h
    }

    /** الكشف بيشتغل بس لو فيه اختيار فعلي: مونشاين منزّل منه موديلات بلغتين مختلفتين أو أكتر (وضع اللغتين اليدوي بيكسب) */
    private fun applies(): Boolean {
        val pl = try { EngineRegistry.current() } catch (_: Throwable) { return false }
        if (pl !is MoonPlug) return false
        if (MoonPlug.model2Active() != null) return false
        val dl = MoonPlug.models.filter { MoonPlug.modelDir(it) != null }
        return dl.map { it.lang }.distinct().size >= 2
    }

    private fun sampleWindows(dur: Double): List<Pair<Double, Double>> {
        val w = 10.0
        if (dur <= 40.0) return listOf(2.0 to 12.0)
        val pts = listOf(dur * 0.12, dur * 0.30, dur * 0.50).map { it.coerceIn(1.0, (dur - w - 1.0).coerceAtLeast(1.0)) }.distinct()   // بعيد عن تيتر البداية (موسيقى)
        return pts.map { it to (it + w) }
    }

    private fun detect(h: Long, w: WavChunk): String? {
        if (w.silent) return null
        val pcm = AsrClean.pcm(w.bytes) ?: return null
        val r = try { LidLib.nDetect(h, pcm) } catch (_: Throwable) { "" }
        return r.trim().lowercase().takeIf { it.length in 2..3 }
    }

    private fun apply(lang: String): Boolean {
        val pl = try { EngineRegistry.current() } catch (_: Throwable) { return false }
        if (pl !is MoonPlug) return false
        val dl = MoonPlug.models.mapIndexedNotNull { i, m -> if (MoonPlug.modelDir(m) != null) i to m else null }
        val match = dl.filter { it.second.lang == lang }
        if (match.isEmpty()) return false
        val pick = match.firstOrNull { it.second.arch == 1 } ?: match.first()   // base أولًا (المقترح ⭐) وإلا أي موديل منزّل بنفس اللغة
        try { EngineRegistry.setChoice("model", pick.first) } catch (_: Throwable) {}
        LogStore.add("🔤 كشف اللغة: «$lang» — اتختار تلقائيًا: ${pick.second.label}")
        return true
    }

    /**
     * بيرجّع true لو اتولّى البدء: كشف في الخلفية وبعدين cont(applied) على المين ثريد — applied=true يعني اللغة اتقفلت بنجاح،
     * false يعني رجوع للسلوك الحالي (سؤال/افتراضي). مابيتولّاش لو: الموديل مش منزّل، أو مفيش اختيار لغة فعلي، أو الفيديو ده اتكشف قبل كده.
     */
    fun tryBegin(act: Activity, key: String, source: () -> AudioSource, cont: (Boolean) -> Unit): Boolean {
        if (running || key.isEmpty() || key == lastKey) return false
        if (!ready() || libsDir() == null) return false
        if (!applies()) return false
        running = true
        lastKey = key
        Thread {
            var applied = false
            try {
                val h = ensureHandle()
                if (h != 0L) {
                    val src = try { source() } catch (_: Throwable) { null }
                    if (src != null) {
                        try {
                            val votes = LinkedHashMap<String, Int>()
                            for (win in sampleWindows(src.durationSec())) {
                                val chunk = try { src.wav(win.first, win.second) } catch (_: Throwable) { null } ?: continue
                                val lg = detect(h, chunk) ?: continue
                                votes[lg] = (votes[lg] ?: 0) + 1
                                if ((votes.values.maxOrNull() ?: 0) >= 2) break   // أغلبية مبكرة
                            }
                            val best = votes.maxByOrNull { it.value }
                            if (best != null && best.value >= 2) applied = apply(best.key)
                            else LogStore.add("🔤 كشف اللغة: نتيجة غير حاسمة (${votes.entries.joinToString { it.key + "×" + it.value }.ifEmpty { "مفيش كلام واضح" }}) — رجوع للسؤال العادي")
                        } finally { try { src.close() } catch (_: Throwable) {} }
                    }
                } else LogStore.add("🔤 كاشف اللغة ما اتهيّأش: " + try { SvLib.nLastErr() } catch (_: Throwable) { "" })
            } catch (t: Throwable) { LogStore.err("Lid:run", t) }
            running = false
            val a = applied
            main.post { try { cont(a) } catch (t: Throwable) { LogStore.err("Lid:cont", t) } }
        }.apply { isDaemon = true }.start()
        return true
    }
}
