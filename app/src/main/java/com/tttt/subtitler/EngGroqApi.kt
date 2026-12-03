package com.tttt.subtitler

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

/** (v1532) طلبات Groq: تفريغ صوت (Whisper السحابي) وترجمة نص (gpt-oss). مفاتيح وبرومبتات خاصة بالمحرك ده بس. ما اتجرّبش على جهاز. */
class GroqBadRequest(m: String) : IOException(m)

object GroqApi {
    const val ASR_URL = "https://api.groq.com/openai/v1/audio/transcriptions"
    const val CHAT_URL = "https://api.groq.com/openai/v1/chat/completions"
    const val ASR_MODEL = "whisper-large-v3"   // (v1556) الافتراضي بقى large-v3 الكامل بدل turbo (turbo ماكانش بيفرّغ/يترجم عند علي)
    const val CHAT_MODEL = "openai/gpt-oss-120b"
    /** (v1549) قوائم معروفة لشيبس المنتقي — النص الحر متاح لأي موديل جديد */
    val ASR_MODELS = listOf(ASR_MODEL, "whisper-large-v3-turbo", "distil-whisper-large-v3-en")
    val CHAT_MODELS = listOf(CHAT_MODEL, "openai/gpt-oss-20b", "llama-3.3-70b-versatile", "llama-3.1-8b-instant")
    val CHAT_FALLBACKS = listOf("openai/gpt-oss-20b")
    /** برومبت أسلوب التفريغ العربي (بيتبعت بس لما اللغة عربي) */
    const val AR_PROMPT = "Transcribe the audio exactly as spoken, in its own language. لو الكلام عربي، فرّغه بالعامية الطبيعية زي ما بيتقال بالظبط — من غير تحويله لفصحى رسمية ولا ألفاظ قديمة."

    /** (v1549) قايمة موديلات الحساب (GET /models) — بتغذّي منتقي الموديل في المشغّل */
    fun listModels(key: String): List<String> {
        val c = java.net.URL("https://api.groq.com/openai/v1/models").openConnection() as java.net.HttpURLConnection
        c.connectTimeout = 15000; c.readTimeout = 20000
        c.setRequestProperty("Authorization", "Bearer " + key)
        try {
            val code = c.responseCode
            val body = (if (code in 200..299) c.inputStream else c.errorStream)?.readBytes()?.toString(Charsets.UTF_8) ?: ""
            if (code !in 200..299) throw java.io.IOException("HTTP " + code + " — " + body.take(80))
            return Regex("\"id\"\\s*:\\s*\"([^\"]+)\"").findAll(body).map { it.groupValues[1] }.toList()
        } finally { c.disconnect() }
    }
    fun isoOf(name: String): String = when (name.trim().lowercase()) {
        "english", "en" -> "en"; "arabic", "ar" -> "ar"; "french", "fr" -> "fr"; "spanish", "es" -> "es"; "german", "de" -> "de"; "turkish", "tr" -> "tr"
        "russian", "ru" -> "ru"; "japanese", "ja" -> "ja"; "korean", "ko" -> "ko"; "chinese", "zh" -> "zh"; "italian", "it" -> "it"; "portuguese", "pt" -> "pt"
        "hindi", "hi" -> "hi"; "persian", "fa" -> "fa"; "urdu", "ur" -> "ur"; "czech", "cs" -> "cs"; "dutch", "nl" -> "nl"; "polish", "pl" -> "pl"; else -> ""
    }


    /** يرفع ملف صوت ويرجّع (اللغة المكتشفة، مقاطع بداية/نهاية/نص). 429/5xx بإعادة، 401/403 = FatalEngineErr، 400 = GroqBadRequest */
    fun transcribe(key: String, model: String, lang: String, fileName: String, mime: String, bytes: ByteArray, prompt: String, log: (String) -> Unit): Pair<String, List<Triple<Double, Double, String>>> {
        var lastErr = "Groq فشل"
        for (attempt in 1..3) {
            try {
                val b = "----JoyboyGroqBoundary91"
                val o = java.io.ByteArrayOutputStream()
                fun w(x: String) = o.write(x.toByteArray(Charsets.UTF_8))
                w("--$b\r\nContent-Disposition: form-data; name=\"model\"\r\n\r\n" + model + "\r\n")
                w("--$b\r\nContent-Disposition: form-data; name=\"response_format\"\r\n\r\nverbose_json\r\n")
                w("--$b\r\nContent-Disposition: form-data; name=\"timestamp_granularities[]\"\r\n\r\nsegment\r\n")
                w("--$b\r\nContent-Disposition: form-data; name=\"temperature\"\r\n\r\n0\r\n")   // (v1582) temperature=0 زي مسار «تفريغ جروك» القديم الشغال — بيقلّل الهلوسة
                if (lang.isNotBlank() && lang != "auto") w("--$b\r\nContent-Disposition: form-data; name=\"language\"\r\n\r\n" + lang + "\r\n")
                if (prompt.isNotBlank()) w("--$b\r\nContent-Disposition: form-data; name=\"prompt\"\r\n\r\n" + prompt + "\r\n")
                w("--$b\r\nContent-Disposition: form-data; name=\"file\"; filename=\"" + fileName + "\"\r\nContent-Type: " + mime + "\r\n\r\n")
                o.write(bytes); w("\r\n--$b--\r\n")
                val body = o.toByteArray()
                log("📤 رفع " + body.size / 1024 + "KB " + fileName + " (محاولة " + attempt + ")")   // (v1582) الصيغة في اللوج (wav/m4a) عشان تشخيص الجهاز
                val c = java.net.URL(ASR_URL).openConnection() as java.net.HttpURLConnection
                try {
                    c.requestMethod = "POST"; c.doOutput = true; c.connectTimeout = 20000; c.readTimeout = 180000
                    c.setRequestProperty("Authorization", "Bearer " + key)
                    c.setRequestProperty("Content-Type", "multipart/form-data; boundary=$b")
                    c.outputStream.use { it.write(body) }
                    val code = c.responseCode
                    val txt = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
                    if (code in 200..299) {
                        try { NetUse.api(body.size.toLong(), txt) } catch (_: Throwable) {}
                        val j = JSONObject(txt)
                        val dl = j.optString("language").trim()
                        val arr = j.optJSONArray("segments")
                        val out = ArrayList<Triple<Double, Double, String>>()
                        if (arr != null) for (i in 0 until arr.length()) {
                            val g = arr.optJSONObject(i) ?: continue
                            val t = g.optString("text").trim()
                            if (t.isNotEmpty()) out.add(Triple(g.optDouble("start"), g.optDouble("end"), t))
                        }
                        if (out.isEmpty()) { val t = j.optString("text").trim(); if (t.isNotEmpty()) out.add(Triple(0.0, 0.0, t)) }
                        return dl to out
                    }
                    lastErr = "Groq رفض (كود " + code + "): " + txt.take(160)
                    if (code == 401 || code == 403) throw FatalEngineErr("مفتاح Groq غلط أو مرفوض — صحّحه من إعدادات المحرك")
                    if (code == 429 || code >= 500) {   // (v1587 — بند ٤) احترام Retry-After من جروك لو موجود (حصة مجانية)
                        val ra = try { c.getHeaderField("Retry-After")?.toLongOrNull() ?: 0L } catch (_: Throwable) { 0L }
                        val wait = maxOf(15000L * attempt, ra * 1000L).coerceAtMost(90_000L)
                        log("⏳ Groq ضغط/كوتا (كود " + code + ") — إعادة بعد " + wait / 1000 + " ثانية"); Thread.sleep(wait); continue }
                    if (code == 400 || code == 413 || code == 415 || code == 422) throw GroqBadRequest("Groq رفض الطلب (كود " + code + "): " + txt.take(400))
                    throw IOException(lastErr)
                } finally { c.disconnect() }
            } catch (e: GroqBadRequest) { throw e
            } catch (e: FatalEngineErr) { throw e
            } catch (e: IOException) { lastErr = e.message ?: lastErr
            } catch (e: Throwable) { lastErr = "فشل الاتصال: " + (e.message ?: e.javaClass.simpleName) }
            if (attempt < 3) Thread.sleep(8000L)
        }
        throw IOException(lastErr)
    }

    private fun post(url: String, key: String, body: String, readMs: Int): String {
        val c = java.net.URL(url).openConnection() as java.net.HttpURLConnection
        try {
            c.requestMethod = "POST"; c.connectTimeout = 15000; c.readTimeout = readMs; c.doOutput = true
            c.setRequestProperty("Authorization", "Bearer $key"); c.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = c.responseCode
            val txt = (if (code in 200..299) c.inputStream else c.errorStream)?.use { String(it.readBytes(), Charsets.UTF_8) } ?: ""
            if (code == 401 || code == 403) throw FatalEngineErr("مفتاح Groq غلط أو مرفوض — صحّحه من إعدادات المحرك")
            if (code !in 200..299) throw IOException("HTTP " + code + " — " + txt.take(120))
            try { NetUse.api(body.length.toLong(), txt) } catch (_: Throwable) {}
            return txt
        } finally { try { c.disconnect() } catch (_: Throwable) {} }
    }

    /** وصف الهدف: لهجة/أسلوب. dialect فاضي = فصحى */
    fun target(dialect: String): String {
        val style = Cfg.str("tone_style", "").ifBlank { "تلقائي" }
        val sb = StringBuilder()
        if (dialect.isBlank()) sb.append("Translate into Modern Standard Arabic (fusha). ")
        else {
            sb.append("Translate into the Arabic dialect: ").append(dialect).append(" — real colloquial speech as native speakers talk, NOT Modern Standard Arabic. ")
            if (dialect == "مصري") sb.append("Use pure Egyptian Arabic: ده/دي/دول, إيه, ليه, إزاي, فين, إمتى, مين, اللي, مش, مفيش, عايز, دلوقتي, كده, عشان, أوي; present tense with ب (بيقول), future with ه (هعمل), negation ما…ش; never use لقد/سوف/لماذا/ماذا/هذا/الآن/أريد/كيف/أين. ")
        }
        if (TrNorm.style(style) == TrNorm.FAMILY) sb.append("Style: family-friendly — soften profanity, insults and sexual innuendo into mild, polite wording suitable for all ages while keeping the meaning. ")
        else sb.append("Style: literal — translate exactly what was said with the same words and the same strength of swearing, no softening and no polishing. ")
        sb.append("Translate only what was actually said — do not add words or meanings that are not in the original, and do not remove what is there. ")
        return sb.toString()
    }

    /** ترجمة نصوص بموديل المحادثة؛ لو الموديل اتشال (404) بيجرّب البديل المعلن */
    fun translate(key: String, chatModel: String, texts: List<String>, sl: String, dialect: String, log: (String) -> Unit): List<String?> {
        val cands = (listOf(chatModel.ifBlank { CHAT_MODEL }) + CHAT_FALLBACKS).distinct()
        var last: Exception? = null
        for ((k, m) in cands.withIndex()) {
            try { return call(key, m, texts, sl, dialect) }
            catch (e: FatalEngineErr) { throw e }
            catch (e: IOException) {
                last = e
                val gone = (e.message ?: "").let { it.contains("404") || it.contains("does not exist") }
                if (!gone || k == cands.lastIndex) throw e
                log("⚠ موديل " + m + " مش موجود — بجرّب " + cands[k + 1])
            }
        }
        throw last ?: IOException("ترجمة Groq فشلت")
    }

    private fun call(key: String, model: String, texts: List<String>, sl0: String, dialect: String): List<String?> {
        val sys = "You are a professional subtitle translator. " + target(dialect) +
            "Keep the meaning, tone, names and numbers; never merge or split items; do not explain. " +
            "The input is a JSON array of objects {\"i\": index, \"t\": text}. Reply with ONLY a JSON array of objects {\"i\": index, \"t\": translation} using the same i values."
        val arrIn = JSONArray()
        for ((i, t) in texts.withIndex()) arrIn.put(JSONObject().put("i", i).put("t", t))
        val user = (if (sl0.isNotEmpty() && sl0 != "auto") "Source language: $sl0\n" else "") + arrIn.toString()
        val msgs = JSONArray().put(JSONObject().put("role", "system").put("content", sys)).put(JSONObject().put("role", "user").put("content", user))
        val body = JSONObject().put("model", model).put("messages", msgs).put("temperature", 0.2).put("stream", false)
        if (model.startsWith("openai/gpt-oss")) body.put("reasoning_effort", "low")
        val raw = post(CHAT_URL, key, body.toString(), 120000)
        val content = JSONObject(raw).optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")?.optString("content", "") ?: ""
        val a = content.indexOf('['); val b = content.lastIndexOf(']')
        if (a < 0 || b <= a) throw IOException("رد " + model + " مش JSON array")
        val arr = JSONArray(content.substring(a, b + 1))
        val out = arrayOfNulls<String>(texts.size)
        for (k in 0 until arr.length()) {
            val o = arr.opt(k)
            if (o is JSONObject) { val i = o.optInt("i", -1); val t = o.optString("t", "").trim(); if (i in out.indices && t.isNotEmpty()) out[i] = t }
            else if (o is String && arr.length() == texts.size) { val t = o.trim(); if (t.isNotEmpty()) out[k] = t }
        }
        if (out.all { it == null }) throw IOException("رد " + model + " مفيهوش ترجمة")
        return out.toList()
    }

    /** نص عام (للميزات الجانبية): رد واحد من موديل المحادثة */
    fun chat(key: String, model: String, prompt: String, system: String?, maxTokens: Int, temp: Double, json: Boolean): String {
        val msgs = JSONArray()
        if (!system.isNullOrBlank()) msgs.put(JSONObject().put("role", "system").put("content", system))
        msgs.put(JSONObject().put("role", "user").put("content", prompt))
        val body = JSONObject().put("model", model).put("messages", msgs).put("temperature", temp).put("max_tokens", maxTokens).put("stream", false)
        if (model.startsWith("openai/gpt-oss")) body.put("reasoning_effort", "low")
        if (json) body.put("response_format", JSONObject().put("type", "json_object"))
        val raw = post(CHAT_URL, key, body.toString(), 90000)
        return JSONObject(raw).optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")?.optString("content", "") ?: ""
    }
}
