package com.tttt.subtitler

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

/** (v1529) محرك جروك (Groq): طبقة الاتصال + المفاتيح + الإعدادات. كل اللي بيخص جروك في ملفات EngGroq*.kt بس. */

/** خطأ طلب مش قابل للإعادة (400/413/415/422) */
class GroqBadRequest(msg: String) : IOException(msg)

/** مفتاح مرفوض (401/403) */
class GroqAuthError(msg: String) : IOException(msg)

/** ضغط/كوتا (429) — waitSec = الانتظار المطلوب بالثواني (0 = مش معروف) */
class GroqRateLimit(msg: String, val waitSec: Int) : IOException(msg)

/** إعدادات جروك — كلها في مساحة e.groq.* */
object GroqCfg {
    const val ID = "groq"
    const val STT_DEFAULT = "whisper-large-v3-turbo"
    const val CHAT_DEFAULT = "openai/gpt-oss-120b"
    val cfg: EngineCfg get() = EngineCfg(ID)

    fun sttModel(): String = cfg.str("model", STT_DEFAULT).trim().ifEmpty { STT_DEFAULT }

    fun chatModel(): String = cfg.str("chat_model", "").trim().ifEmpty { CHAT_DEFAULT }

    /** طول الباتش بالثواني: 60 / 180 / 300 (الـWAV الخام 300ث = 9.6MB تحت حد 25MB) */
    fun chunkSec(): Double = when (cfg.int("chunk_i", 1)) {
        0 -> 60.0
        2 -> 300.0
        else -> 180.0
    }
}

/** مفاتيح جروك: سطر لكل مفتاح في e.groq.keys */
object GroqKeys : EngineKeys {
    const val KEY = "e.groq.keys"
    override fun all(): List<String> = Cfg.keys(KEY)
    override fun add(k: String): Boolean {
        val t = k.trim()
        if (t.length < 10 || t in all()) return false
        Cfg.put(KEY, (all() + t).joinToString("\n"))
        return true
    }
    override fun summary(): String = all().size.toString() + " مفتاح جروك — بيتبدّلوا تلقائي لو واحد خلّص الكوتا"
}

/** أدوات نصية للتفريغ: لغة ISO + فلتر هلوسات Whisper */
object GroqText {
    fun isoOf(name: String): String = when (name.trim().lowercase()) {
        "english", "en" -> "en"
        "arabic", "ar" -> "ar"
        "french", "fr" -> "fr"
        "spanish", "es" -> "es"
        "german", "de" -> "de"
        "turkish", "tr" -> "tr"
        "russian", "ru" -> "ru"
        "japanese", "ja" -> "ja"
        "korean", "ko" -> "ko"
        "chinese", "zh" -> "zh"
        "italian", "it" -> "it"
        "portuguese", "pt" -> "pt"
        "hindi", "hi" -> "hi"
        "persian", "fa" -> "fa"
        "urdu", "ur" -> "ur"
        "czech", "cs" -> "cs"
        "dutch", "nl" -> "nl"
        "polish", "pl" -> "pl"
        else -> ""
    }

    fun norm(t: String): String = t.lowercase().replace(Regex("[\\p{P}\\p{S}\\s]+"), " ").trim()

    /** عبارات هلوسة معروفة بتطلع من Whisper على الصمت/الموسيقى */
    fun isHallucination(t: String): Boolean {
        val n = norm(t)
        if (n.isEmpty()) return false
        if (n.contains("ترجمة نانسي قنقر") || n.contains("نانسي قنقر")) return true
        if (n.contains("do not translate") || n == "لا تترجم" || n.contains("transcribe the audio exactly")) return true
        if (n.replace("ـ", "") == "ال" || (n.none { it.isLetter() } && n.length <= 6)) return true
        if (n.length < 45 && ((n.contains("اشترك") && n.contains("القنا")) || (n.contains("subscribe") && n.contains("channel")))) return true
        return n == "thanks for watching" || n == "thank you for watching" || n == "please subscribe" || n == "شكرا للمشاهدة" || n == "شكرا على المشاهدة"
    }
}

object GroqApi {
    const val BASE = "https://api.groq.com/openai/v1"

    class Seg(val start: Double, val end: Double, val text: String, val avgLogprob: Double, val noSpeech: Double)
    class Stt(val lang: String, val segs: List<Seg>)
    private class Resp(val code: Int, val body: String, val retryAfter: Int)

    private fun send(url: String, method: String, key: String, contentType: String?, body: ByteArray?, readMs: Int, owner: CallOwner?): Resp {
        val c = java.net.URL(url).openConnection() as java.net.HttpURLConnection
        owner?.track(c)
        try {
            c.requestMethod = method
            c.connectTimeout = 20000
            c.readTimeout = readMs
            c.setRequestProperty("Authorization", "Bearer $key")
            if (body != null) {
                c.doOutput = true
                c.setRequestProperty("Content-Type", contentType ?: "application/json")
                c.outputStream.use { it.write(body) }
            }
            val code = c.responseCode
            val txt = (if (code in 200..299) c.inputStream else c.errorStream)?.use { String(it.readBytes(), Charsets.UTF_8) } ?: ""
            val ra = c.getHeaderField("retry-after")?.trim()?.toDoubleOrNull()?.toInt() ?: 0
            return Resp(code, txt, ra)
        } finally {
            owner?.untrack(c)
            try { c.disconnect() } catch (_: Throwable) {}
        }
    }

    private fun waitFor(r: Resp): Int {
        if (r.retryAfter > 0) return r.retryAfter
        val m = Regex("""try again in (?:(\d+)m)?\s*(?:([\d.]+)s)?""").find(r.body) ?: return 0
        val mins = m.groupValues[1].toIntOrNull() ?: 0
        val sec = m.groupValues[2].toDoubleOrNull() ?: 0.0
        return mins * 60 + Math.ceil(sec).toInt()
    }

    private fun check(r: Resp, what: String) {
        if (r.code in 200..299) return
        val m = what + " (" + r.code + "): " + r.body.take(300)
        when {
            r.code == 401 || r.code == 403 -> throw GroqAuthError("مفتاح Groq غلط أو مرفوض — صحّحه من الإعدادات ← 🔑 المفاتيح")
            r.code == 429 -> throw GroqRateLimit("Groq ضغط/كوتا: " + r.body.take(200), waitFor(r))
            r.code == 400 || r.code == 413 || r.code == 415 || r.code == 422 -> throw GroqBadRequest(m)
            else -> throw IOException(m)
        }
    }

    /** تفريغ بايتات صوت بـ Whisper على جروك. محاولة واحدة — الإعادة وتبديل المفاتيح في الجلسة. */
    fun transcribe(key: String, model: String, lang: String, fileName: String, mime: String, bytes: ByteArray, prompt: String, owner: CallOwner?): Stt {
        val b = "----JoyboyGroqBoundary91"
        val o = java.io.ByteArrayOutputStream()
        fun w(x: String) = o.write(x.toByteArray(Charsets.UTF_8))
        fun field(n: String, v: String) = w("--" + b + "\r\nContent-Disposition: form-data; name=\"" + n + "\"\r\n\r\n" + v + "\r\n")
        field("model", model)
        field("response_format", "verbose_json")
        field("timestamp_granularities[]", "segment")
        field("temperature", "0")
        if (lang.isNotBlank() && lang != "auto") field("language", lang)
        if (prompt.isNotBlank()) field("prompt", prompt)
        w("--" + b + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"" + fileName + "\"\r\nContent-Type: " + mime + "\r\n\r\n")
        o.write(bytes)
        w("\r\n--" + b + "--\r\n")
        val r = send(BASE + "/audio/transcriptions", "POST", key, "multipart/form-data; boundary=" + b, o.toByteArray(), 180000, owner)
        check(r, "Groq رفض التفريغ")
        val j = JSONObject(r.body)
        val dl = j.optString("language").trim()
        val arr = j.optJSONArray("segments")
        val out = ArrayList<Seg>()
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val g = arr.optJSONObject(i) ?: continue
                val t = g.optString("text").trim()
                if (t.isNotEmpty()) out.add(Seg(g.optDouble("start", 0.0), g.optDouble("end", 0.0), t, g.optDouble("avg_logprob", 0.0), g.optDouble("no_speech_prob", 0.0)))
            }
        }
        if (out.isEmpty()) {
            val t = j.optString("text").trim()
            if (t.isNotEmpty()) out.add(Seg(0.0, 0.0, t, 0.0, 0.0))
        }
        return Stt(dl, out)
    }

    /** ترجمة نص بموديل شات على جروك (gpt-oss). بيرجّع محتوى رد الموديل الخام. */
    fun chat(key: String, model: String, system: String, user: String, owner: CallOwner?): String {
        val msgs = JSONArray()
            .put(JSONObject().put("role", "system").put("content", system))
            .put(JSONObject().put("role", "user").put("content", user))
        val body = JSONObject().put("model", model).put("messages", msgs).put("temperature", 0.2).put("stream", false)
        if (model.startsWith("openai/gpt-oss")) body.put("reasoning_effort", "low")
        val r = send(BASE + "/chat/completions", "POST", key, "application/json; charset=UTF-8", body.toString().toByteArray(Charsets.UTF_8), 120000, owner)
        check(r, "Groq رفض الترجمة")
        return JSONObject(r.body).optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")?.optString("content", "") ?: ""
    }

    /** موديلات التفريغ (whisper) المتاحة على المفتاح ده */
    fun listModels(key: String): List<ModelRow> {
        val r = send(BASE + "/models", "GET", key, null, null, 20000, null)
        check(r, "Groq رفض قايمة الموديلات")
        val a = JSONObject(r.body).optJSONArray("data") ?: return emptyList()
        val out = ArrayList<ModelRow>()
        for (i in 0 until a.length()) {
            val id = a.optJSONObject(i)?.optString("id", "") ?: ""
            if (id.contains("whisper")) out.add(ModelRow(id, id))
        }
        return out
    }
}
