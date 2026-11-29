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

    /** (v1451) لغة الجلسة: أول باتش فيه كلام فعلي بيثبّتها، وباقي الباتشات بتتبعت بيها (الكشف التلقائي على الضوضاء/الموسيقى كان بيقلب لعربي ويطلّع هلوسة) */
    @Volatile private var lockedLang = ""
    private fun isoOf(name: String): String = when (name.trim().lowercase()) {
        "english", "en" -> "en"; "arabic", "ar" -> "ar"; "french", "fr" -> "fr"; "spanish", "es" -> "es"; "german", "de" -> "de"; "turkish", "tr" -> "tr"
        "russian", "ru" -> "ru"; "japanese", "ja" -> "ja"; "korean", "ko" -> "ko"; "chinese", "zh" -> "zh"; "italian", "it" -> "it"; "portuguese", "pt" -> "pt"
        "hindi", "hi" -> "hi"; "persian", "fa" -> "fa"; "urdu", "ur" -> "ur"; "czech", "cs" -> "cs"; "dutch", "nl" -> "nl"; "polish", "pl" -> "pl"; else -> ""
    }
    private var lastKept = ""
    /** (v1451) عبارات هلوسة معروفة بتطلع من Whisper على الصمت/الموسيقى (الجملة كلها بس، مش جزء من كلام طويل) */
    private fun isHallucination(t: String): Boolean {
        val n = t.lowercase().replace(Regex("[\\p{P}\\p{S}\\s]+"), " ").trim()
        if (n.isEmpty()) return false
        if (n.contains("ترجمة نانسي قنقر") || n.contains("نانسي قنقر")) return true
        if (n.contains("do not translate") || n == "لا تترجم" || n.contains("transcribe the audio exactly")) return true   // (v1453) تسريب البرومبت
        if (n.replace("ـ", "") == "ال" || (n.none { it.isLetter() } && n.length <= 6)) return true   // (v1453) بقايا تافهة: «الـ» لوحدها أو أرقام من غير كلام
        if (n.length < 45 && ((n.contains("اشترك") && n.contains("القنا")) || (n.contains("subscribe") && n.contains("channel")))) return true
        return n == "thanks for watching" || n == "thank you for watching" || n == "please subscribe" || n == "شكرا للمشاهدة" || n == "شكرا على المشاهدة"
    }
    @Volatile private var aacBad = false
    /** (v1452) الرفع بالـAAC المضغوط (نفس cache الضغط اللي في تجهيز الباتش) بدل WAV الخام 9.5MB. لو جروك رفض الصيغة (400) بنرجع WAV ونفتكر ده للجلسة */
    private fun callGroq(key: String, model: String, lang: String, wav: Boolean, bytes: ByteArray, style: String): Pair<String, List<Triple<Double, Double, String>>> {
        val pk0 = if (wav && !aacBad) try { AudioEnc.pack(bytes).takeIf { !it.mime.endsWith("wav") } } catch (_: Throwable) { null } else null
        val m4 = pk0?.let { AudioEnc.toM4a(it.bytes) }   // (v1454) m4a حقيقي بدل ADTS خام
        val pk = if (m4 != null) AudioEnc.Packed(m4, "audio/mp4", pk0!!.srcSize) else null
        if (pk0 != null && m4 == null) host.log("⚠ تغليف m4a فشل — رفع WAV")
        if (pk == null) return GhAudio.groqTranscribeAudio(key, model, lang, if (wav) "chunk.wav" else "chunk.m4a", if (wav) "audio/wav" else "audio/mp4", bytes, style) { host.log(it) }
        try { return GhAudio.groqTranscribeAudio(key, model, lang, "chunk.m4a", "audio/mp4", pk.bytes, style) { host.log(it) } }
        catch (e: java.io.IOException) {
            val m = e.message ?: ""
            if (e !is GroqBadRequest) throw e   // (v1454) أول 400 = AAC متقفل للجلسة فورًا من غير إعادات
            aacBad = true; host.log("⚠ جروك رفض صيغة m4a (" + m.take(300) + ") — رجعت لـ WAV للجلسة دي")
            return GhAudio.groqTranscribeAudio(key, model, lang, "chunk.wav", "audio/wav", bytes, style) { host.log(it) }
        }
    }
    private val firstGate = java.util.concurrent.locks.ReentrantLock()
    private val gatedRuns = java.util.concurrent.atomic.AtomicInteger(0)
    /** (v1455) لغة الجلسة لسه مش مثبّتة: أول باتشات بتتفرّغ واحد ورا واحد (لحد 3) عشان رد الأول يثبّت اللغة قبل ما الباقي يتبعت من غير قفل (كان بيهلّس إنجليزي) */
    fun transcribe(bytes: ByteArray, durSec: Double): Api.Result {
        val manual = try { Offline.lang() } catch (_: Throwable) { "" }
        val gated = lockedLang.isEmpty() && manual.isEmpty() && gatedRuns.get() < 3
        if (!gated) return transcribeInner(bytes, durSec)
        firstGate.lock()
        try {
            if (lockedLang.isNotEmpty()) return transcribeInner(bytes, durSec)
            try { return transcribeInner(bytes, durSec) } finally { gatedRuns.incrementAndGet() }
        } finally { firstGate.unlock() }
    }
    private fun transcribeInner(bytes: ByteArray, durSec: Double): Api.Result {
        groqDot.set(4)   // (v1373) 🟡 طلب Groq شغّال دلوقتي
        val key = Cfg.str("groq_key", "").trim()
        val model = Cfg.str("groq_model", "whisper-large-v3-turbo").trim().ifEmpty { "whisper-large-v3-turbo" }
        val manualLang = try { Offline.lang() } catch (_: Throwable) { "" }
        val lang = manualLang.ifEmpty { lockedLang }   // (v1451) اليدوي أولًا وبعده لغة الجلسة المثبّتة // لغة الكلام اليدوية (لو متحددة) بتتبعت لـ Groq، غير كده بيكتشف لوحده
        val wav = bytes.size > 4 && bytes[0] == 'R'.toByte() && bytes[1] == 'I'.toByte() && bytes[2] == 'F'.toByte() && bytes[3] == 'F'.toByte()   // RIFF
        val arPrompt = "Transcribe the audio exactly as spoken, in its own language. لو الكلام عربي، فرّغه بالعامية الطبيعية زي ما بيتقال بالظبط — من غير تحويله لفصحى رسمية ولا ألفاظ قديمة."   // (v1375 — بطلب علي: «التفريخ في الجروك عربي سيء جدا وطالع باشا»)
        val stylePrompt = if (lang == "ar") arPrompt else ""   // (v1451) البرومبت العربي بيشدّ الضوضاء لعربي: بنستخدمه بس لما اللغة عربي
        val tG = System.currentTimeMillis(); val gDone = java.util.concurrent.atomic.AtomicBoolean(false)
        Thread { try { Thread.sleep(60_000L); if (!gDone.get()) host.log("⏳ Groq: لسه مستني الرد بقاله 60ث · الملف " + (bytes.size / 1024) + "KB") } catch (_: Throwable) {} }.apply { isDaemon = true; start() }   // (v1447) تشخيص رد جروك المتأخر
        val (dl, segs) = try { callGroq(key, model, lang, wav, bytes, stylePrompt) } catch (e: Throwable) { gDone.set(true); groqDot.set(2); throw e }   // (v1373) 🔴 عند فشل الطلب
        gDone.set(true); if (System.currentTimeMillis() - tG > 60_000L) host.log("⏱ Groq: الرد جه بعد " + (System.currentTimeMillis() - tG) / 1000 + "ث")
        groqRan.set(true); groqLang.set(dl); groqDot.set(1); host.log("⚡ Groq (" + model + "): رجّع " + segs.size + " مقطع" + (if (dl.isNotEmpty()) " · اللغة: " + dl else ""))   // (v1371) إثبات واضح إن Groq هو اللي فرّغ
        if (lockedLang.isEmpty() && manualLang.isEmpty() && segs.count { it.third.isNotBlank() } >= 5) { val iso = isoOf(dl); if (iso.isNotEmpty()) { lockedLang = iso; host.log("🔒 لغة جروك اتثبّتت للجلسة: " + iso) } }
        val out = JSONArray()
        for (g in segs) {
            val t = g.third.trim()
            if (isHallucination(t)) { host.log("🧹 هلوسة اتشالت: " + t.take(40)); continue }
            val tn = t.lowercase().replace(Regex("[\\p{P}\\p{S}\\s]+"), " ").trim()
            if (tn.isNotEmpty() && tn == lastKept) continue   // (v1451) تكرار متتالي لنفس الجملة
            if (tn.isNotEmpty()) lastKept = tn
            if (t.isEmpty() || t.startsWith("[") && t.endsWith("]") || t.startsWith("(") && t.endsWith(")")) continue   // [موسيقى] (تصفيق) — مش كلام
            out.put(JSONObject().put("start", g.first).put("end", g.second).put("original", t)
                .put("gender", "unknown").put("addressee", "unknown").put("topic_gender", "none")
                .put("people", JSONArray()).put("places", JSONArray()).put("is_song", false).put("emotion", "neutral")
                .put("low_confidence", false).put("overlap", false).put("speaker_tag", "").put("is_continuation", false).put("faint", false))
        }
        return Api.Result(JSONObject().put("subtitles", out).apply { if (dl.isNotEmpty()) put("detected_source_language", dl) }.toString(), "STOP")
    }

    /** (v1422) جروك كمترجم (ماسورة الويشبر، شيب «المترجم: جروك»): النص المفرّغ بيتترجم بموديل Llama على Groq — واللهجة/الشدة/الأسلوب بيوصلوا لوحدهم من llmTarget */
    fun translate(texts: List<String>, sl: String): List<String?> {
        val key = Cfg.str("groq_key", "").trim()
        if (key.isEmpty()) throw java.io.IOException("مفتاح Groq ناقص")
        val cfgM = Cfg.str("groq_chat_model", "").trim().let { if (it in DEAD) "" else it }
        val cands = (listOf(cfgM.ifEmpty { CHAT_MODEL }) + CHAT_FALLBACKS).distinct()
        var last: Exception? = null
        for ((k, m) in cands.withIndex()) {
            try { return llmCall(CHAT_URL, key, m, texts, sl) }
            catch (e: java.io.IOException) {
                last = e
                val gone = (e.message ?: "").let { it.contains("404") || it.contains("does not exist") }
                if (!gone || k == cands.lastIndex) throw e
                host.log("⚠ موديل جروك " + m + " مش موجود — بجرّب " + cands[k + 1])
            }
        }
        throw last ?: java.io.IOException("ترجمة جروك فشلت")
    }


    private fun llmTarget(): String {
        val d = try { TrWizard.dialectWanted() } catch (_: Throwable) { "" }
        val style = Cfg.str("tone_style", "").ifBlank { "تلقائي" }
        val deg = Cfg.str("tone_strength", "متوسطة")
        val sb = StringBuilder()
        if (d.isBlank()) sb.append("Translate into Modern Standard Arabic (fusha). ")
        else {
            sb.append("Translate into the Arabic dialect: ").append(d).append(" — real colloquial speech as native speakers talk, NOT Modern Standard Arabic. ")
            if (d == "مصري") sb.append("Use pure Egyptian Arabic: ده/دي/دول, إيه, ليه, إزاي, فين, إمتى, مين, اللي, مش, مفيش, عايز, دلوقتي, كده, عشان, أوي; present tense with ب (بيقول), future with ه (هعمل), negation ما…ش; never use لقد/سوف/لماذا/ماذا/هذا/الآن/أريد/كيف/أين. ")
        }
        if (TrNorm.style(style) == TrNorm.FAMILY) sb.append("Style: family-friendly — soften profanity, insults and sexual innuendo into mild, polite wording suitable for all ages while keeping the meaning (e.g. the polite word for body parts, light insults like 'son of a dog'). ")
        else sb.append("Style: literal — translate exactly what was said with the same words and the same strength of swearing, no softening and no polishing. ")
        sb.append("Translate only what was actually said — do not add words or meanings that are not in the original, and do not remove what is there. ")
        return sb.toString()
    }

    private fun llmCall(url: String, key: String, model: String, texts: List<String>, sl0: String): List<String?> {
        val sys = "You are a professional subtitle translator. " + llmTarget() +
            "Keep the meaning, tone, names and numbers; never merge or split items; do not explain. " +
            "The input is a JSON array of objects {\"i\": index, \"t\": text}. Reply with ONLY a JSON array of objects {\"i\": index, \"t\": translation} using the same i values."
        val arrIn = org.json.JSONArray()
        for ((i, t) in texts.withIndex()) arrIn.put(org.json.JSONObject().put("i", i).put("t", t))
        val user = (if (sl0.isNotEmpty() && sl0 != "auto") "Source language: $sl0\n" else "") + arrIn.toString()
        val msgs = org.json.JSONArray().put(org.json.JSONObject().put("role", "system").put("content", sys)).put(org.json.JSONObject().put("role", "user").put("content", user))
        val body = org.json.JSONObject().put("model", model).put("messages", msgs).put("temperature", 0.2).put("stream", false)
        if (model.startsWith("openai/gpt-oss") && url.contains("groq.com")) body.put("reasoning_effort", "low")   // (v1450) موديل تفكير: تفكير خفيف عشان الترجمة تيجي بسرعة
        val raw = groqPost(url, key, body.toString(), 120000)
        val content = org.json.JSONObject(raw).optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")?.optString("content", "") ?: ""
        val a = content.indexOf('['); val b = content.lastIndexOf(']')
        if (a < 0 || b <= a) throw java.io.IOException("رد " + model + " مش JSON array")
        val arr = org.json.JSONArray(content.substring(a, b + 1))
        val out = arrayOfNulls<String>(texts.size)
        for (k in 0 until arr.length()) {
            val o = arr.opt(k)
            if (o is org.json.JSONObject) {
                val i = o.optInt("i", -1); val t = o.optString("t", "").trim()
                if (i in out.indices && t.isNotEmpty()) out[i] = t
            } else if (o is String && arr.length() == texts.size) {
                val t = o.trim(); if (t.isNotEmpty()) out[k] = t
            }
        }
        if (out.all { it == null }) throw java.io.IOException("رد " + model + " مفيهوش ترجمة")
        return out.toList()
    }

    private fun groqPost(url: String, key: String, body: String, readMs: Int): String {
        val c = java.net.URL(url).openConnection() as java.net.HttpURLConnection
        try {
            c.requestMethod = "POST"; c.connectTimeout = 15000; c.readTimeout = readMs; c.doOutput = true
            c.setRequestProperty("Authorization", "Bearer $key"); c.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = c.responseCode
            val txt = (if (code in 200..299) c.inputStream else c.errorStream)?.use { String(it.readBytes(), Charsets.UTF_8) } ?: ""
            if (code !in 200..299) throw java.io.IOException("HTTP " + code + " — " + txt.take(120))
            return txt
        } finally { try { c.disconnect() } catch (_: Throwable) {} }
    }
}
