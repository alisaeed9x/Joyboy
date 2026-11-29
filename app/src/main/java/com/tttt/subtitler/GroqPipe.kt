package com.tttt.subtitler

import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicInteger

/**
 * (v1417) ماسورة جروك: تفريغ Groq جوه عقد المواسير.
 * بتملك إعداداتها الخاصة: الموديل والمفتاح من Cfg، برومبت أسلوب التفريغ العربي،
 * وسياستها الخاصة في الإعادة (٤ محاولات بس عشان حصة الصوت) — مفيش مشاركة مع ماسورة تانية.
 * المرحلة د: نقل حرفي من Engine من غير أي تغيير في السلوك؛ المحرك بينادي الماسورة.
 */
class GroqPipe(
    private val host: Host,
    private val groqRan: ThreadLocal<Boolean?>,
    private val groqLang: ThreadLocal<String?>,
    private val groqDot: AtomicInteger
) {

    /** (v1419) بلوكات السرعة الثابتة بتاعت ماسورة جروك — نسخة خاصة بالماسورة دي بس، مابتتخلطش مع بلوكات محرك تاني */
    val blocks: Map<Pipe.Speed, Set<String>> = mapOf(
        Pipe.Speed.FAST to setOf("light", "race", "tone", "holes", "listen", "ctx"),
        Pipe.Speed.BALANCED to setOf("light", "race", "tone", "holes", "listen", "ctx", "fewshot", "topic", "fidelity", "refine"),
        Pipe.Speed.ACCURATE to setOf("light", "race", "hedge", "cache", "tone", "holes", "listen", "ctx", "fewshot", "topic", "fidelity", "refine", "chars", "pron", "relisten", "cross")
    )

    companion object {
        /** (v1379) كل إعادة في جروك بتحرق ثواني صوت من حصة ASH/ASD (باتش ٣٠د = ١٨٠٠ث) — ٤ محاولات كفاية */
        const val MAX_TRIES = 4
        private const val CHAT_URL = "https://api.groq.com/openai/v1/chat/completions"   // (v1422) ترجمة النص بجروك
        private const val CHAT_MODEL = "openai/gpt-oss-120b"   // (v1450) llama-3.3-70b اتشال من Groq (404). البديل الرسمي حسب console.groq.com/docs/deprecations
        private val CHAT_FALLBACKS = listOf("openai/gpt-oss-20b")   // لو الموديل الأساسي اتشال (404) نجرّب التالي. قابل للتغيير: الإعداد groq_chat_model بيغلب الافتراضي
        private val DEAD = setOf("llama-3.3-70b-versatile", "llama-3.1-8b-instant")   // أسماء اتشالت: لو كانت متخزنة في الإعدادات بنتجاهلها
    }

    fun transcribe(bytes: ByteArray, durSec: Double): Api.Result {
        groqDot.set(4)   // (v1373) 🟡 طلب Groq شغّال دلوقتي
        val key = Cfg.str("groq_key", "").trim()
        val model = Cfg.str("groq_model", "whisper-large-v3-turbo").trim().ifEmpty { "whisper-large-v3-turbo" }
        val lang = try { Offline.lang() } catch (_: Throwable) { "" }   // لغة الكلام اليدوية (لو متحددة) بتتبعت لـ Groq، غير كده بيكتشف لوحده
        val wav = bytes.size > 4 && bytes[0] == 'R'.toByte() && bytes[1] == 'I'.toByte() && bytes[2] == 'F'.toByte() && bytes[3] == 'F'.toByte()   // RIFF
        val stylePrompt = "Transcribe the audio exactly as spoken, in its own language. لو الكلام عربي، فرّغه بالعامية الطبيعية زي ما بيتقال بالظبط — من غير تحويله لفصحى رسمية ولا ألفاظ قديمة."   // (v1375 — بطلب علي: «التفريخ في الجروك عربي سيء جدا وطالع باشا»)
        val tG = System.currentTimeMillis(); val gDone = java.util.concurrent.atomic.AtomicBoolean(false)
        Thread { try { Thread.sleep(60_000L); if (!gDone.get()) host.log("⏳ Groq: لسه مستني الرد بقاله 60ث · الملف " + (bytes.size / 1024) + "KB") } catch (_: Throwable) {} }.apply { isDaemon = true; start() }   // (v1447) تشخيص رد جروك المتأخر
        val (dl, segs) = try { GhAudio.groqTranscribeAudio(key, model, lang, if (wav) "chunk.wav" else "chunk.m4a", if (wav) "audio/wav" else "audio/mp4", bytes, stylePrompt) { host.log(it) } } catch (e: Throwable) { gDone.set(true); groqDot.set(2); throw e }   // (v1373) 🔴 عند فشل الطلب
        gDone.set(true); if (System.currentTimeMillis() - tG > 60_000L) host.log("⏱ Groq: الرد جه بعد " + (System.currentTimeMillis() - tG) / 1000 + "ث")
        groqRan.set(true); groqLang.set(dl); groqDot.set(1); host.log("⚡ Groq (" + model + "): رجّع " + segs.size + " مقطع" + (if (dl.isNotEmpty()) " · اللغة: " + dl else ""))   // (v1371) إثبات واضح إن Groq هو اللي فرّغ
        val out = JSONArray()
        for (g in segs) {
            val t = g.third.trim()
            if (t.isEmpty() || t.startsWith("[") && t.endsWith("]") || t.startsWith("(") && t.endsWith(")")) continue   // [موسيقى] (تصفيق) — مش كلام
            out.put(JSONObject().put("start", g.first).put("end", g.second).put("original", t)
                .put("gender", "unknown").put("addressee", "unknown").put("topic_gender", "none")
                .put("people", JSONArray()).put("places", JSONArray()).put("is_song", false).put("emotion", "neutral")
                .put("low_confidence", false).put("overlap", false).put("speaker_tag", "").put("is_continuation", false).put("faint", false))
        }
        return Api.Result(JSONObject().put("subtitles", out).apply { if (dl.isNotEmpty()) put("detected_source_language", dl) }.toString(), "STOP")
    }

    /** (v1422) جروك كمترجم (ماسورة الويشبر، شيب «المترجم: جروك»): النص المفرّغ بيتترجم بموديل Llama على Groq — نفس عقد ExtTranslate.llmCall بتاع المترجمات النصية، واللهجة/الشدة/الأسلوب بيوصلوا لوحدهم من llmTarget */
    fun translate(texts: List<String>, sl: String): List<String?> {
        val key = Cfg.str("groq_key", "").trim()
        if (key.isEmpty()) throw java.io.IOException("مفتاح Groq ناقص")
        val cfgM = Cfg.str("groq_chat_model", "").trim().let { if (it in DEAD) "" else it }
        val cands = (listOf(cfgM.ifEmpty { CHAT_MODEL }) + CHAT_FALLBACKS).distinct()
        var last: Exception? = null
        for ((k, m) in cands.withIndex()) {
            try { return ExtTranslate.llmCall(CHAT_URL, key, m, texts, sl) }
            catch (e: java.io.IOException) {
                last = e
                val gone = (e.message ?: "").let { it.contains("404") || it.contains("does not exist") }
                if (!gone || k == cands.lastIndex) throw e
                host.log("⚠ موديل جروك " + m + " مش موجود — بجرّب " + cands[k + 1])
            }
        }
        throw last ?: java.io.IOException("ترجمة جروك فشلت")
    }

}
