package com.tttt.subtitler

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

/** (v1904) طلبات G-Trans: رفع صوت (Files API) + تفريغ بموديل التفريغ المخصوص (Interactions API) + ترجمة نص بالسياق. مفاتيح وبرومبتات خاصة بالمحرك ده بس. ما اتجرّبش على جهاز. */
class GtransBadRequest(m: String) : IOException(m)
/** ضغط/خلل مؤقت (429/5xx): بيتعاد بعد انتظار */
class GtransRetry(m: String, val waitMs: Long) : IOException(m)
/** كوتة اليوم خلصت للمفتاح ده: مفيش فايدة من الانتظار — الطالب يجرّب مفتاح تاني */
class GtransNoRetry(m: String) : IOException(m)

object GtransApi {
    const val BASE = "https://generativelanguage.googleapis.com"
    const val ASR_MODEL = "gemini-3.5-transcribe"
    const val TR_MODEL = "gemini-flash-lite-latest"
    val ASR_MODELS = listOf(ASR_MODEL)
    val TR_MODELS = listOf(TR_MODEL, "gemini-3.1-flash-lite", "gemini-2.5-flash-lite", "gemini-3-flash-preview")

    /** كلمة مفرّغة بتوقيتها (ثواني نسبة لبداية الصوت المرفوع) والمتكلم لو متاح */
    class Word(val text: String, val start: Double, val end: Double, val spk: String)
    /** جملة مبنية من الكلمات */
    class Sent(val start: Double, val end: Double, val text: String, val spk: String)

    private class Resp(val code: Int, val text: String, val headers: Map<String, List<String>>)

    private fun http(method: String, url: String, key: String, body: ByteArray?, headers: Map<String, String>, readMs: Int): Resp {
        val c = java.net.URL(url).openConnection() as java.net.HttpURLConnection
        try {
            c.requestMethod = method; c.connectTimeout = 20000; c.readTimeout = readMs
            c.setRequestProperty("x-goog-api-key", key)
            for ((k, v) in headers) c.setRequestProperty(k, v)
            if (body != null) { c.doOutput = true; c.setFixedLengthStreamingMode(body.size); c.outputStream.use { it.write(body) } }
            val code = c.responseCode
            val txt = (if (code in 200..299) c.inputStream else c.errorStream)?.use { String(it.readBytes(), Charsets.UTF_8) } ?: ""
            val hd = HashMap<String, List<String>>()
            for ((k, v) in c.headerFields) if (k != null) hd[k.lowercase()] = v
            return Resp(code, txt, hd)
        } finally { try { c.disconnect() } catch (_: Throwable) {} }
    }

    /** 2xx = null، غير كده الاستثناء المناسب */
    private fun bad(r: Resp, what: String): Exception? {
        if (r.code in 200..299) return null
        val msg = what + " رفض (كود " + r.code + "): " + r.text.take(240)
        if (r.code == 401 || r.code == 403) return FatalEngineErr("مفتاح غلط أو مرفوض أو الـ API مش مفعّل على المشروع — صحّحه من إعدادات المحرك")
        if (r.code == 429) {
            val daily = r.text.contains("PerDay", ignoreCase = true) || r.text.contains("per day", ignoreCase = true)
            if (daily) return GtransNoRetry("كوتة اليوم خلصت للمفتاح ده")
            val ra = r.headers["retry-after"]?.firstOrNull()?.toLongOrNull() ?: 0L
            return GtransRetry(msg, ra * 1000L)
        }
        if (r.code >= 500) return GtransRetry(msg, 0L)
        if (r.code == 400 || r.code == 404 || r.code == 413 || r.code == 415 || r.code == 422) return GtransBadRequest(msg)
        return IOException(msg)
    }

    private fun <T> retry(what: String, log: (String) -> Unit, op: () -> T): T {
        var last: Exception = IOException(what + " فشل")
        for (attempt in 1..3) {
            try { return op() }
            catch (e: GtransRetry) {
                last = e
                val wait = maxOf(15000L * attempt, e.waitMs).coerceAtMost(90_000L)
                if (attempt < 3) { log("⏳ " + what + ": ضغط/كوتا — إعادة بعد " + wait / 1000 + " ثانية"); Thread.sleep(wait) }
            }
            catch (e: GtransBadRequest) { throw e }
            catch (e: GtransNoRetry) { throw e }
            catch (e: FatalEngineErr) { throw e }
            catch (e: IOException) { last = e; if (attempt < 3) Thread.sleep(6000L) }
        }
        throw last
    }

    /** يرفع ملف صوت ويرجّع (uri, name). الطريقة resumable الرسمية: طلب بدء ثم رفع البايتات وإنهاء */
    fun upload(key: String, mime: String, bytes: ByteArray, log: (String) -> Unit): Pair<String, String> = retry("رفع الصوت", log) {
        val meta = JSONObject().put("file", JSONObject().put("display_name", "joyboy_chunk")).toString().toByteArray(Charsets.UTF_8)
        val st = http("POST", BASE + "/upload/v1beta/files", key, meta, mapOf(
            "X-Goog-Upload-Protocol" to "resumable", "X-Goog-Upload-Command" to "start",
            "X-Goog-Upload-Header-Content-Length" to bytes.size.toString(), "X-Goog-Upload-Header-Content-Type" to mime,
            "Content-Type" to "application/json"), 30000)
        bad(st, "بدء الرفع")?.let { throw it }
        val upUrl = st.headers["x-goog-upload-url"]?.firstOrNull() ?: throw IOException("جوجل ما رجّعتش رابط الرفع")
        log("📤 رفع " + bytes.size / 1024 + "KB (" + mime + ")")
        val fin = http("POST", upUrl, key, bytes, mapOf("X-Goog-Upload-Offset" to "0", "X-Goog-Upload-Command" to "upload, finalize"), 300000)
        bad(fin, "رفع الصوت")?.let { throw it }
        try { NetUse.api(bytes.size.toLong(), fin.text) } catch (_: Throwable) {}
        val f = JSONObject(fin.text).optJSONObject("file") ?: throw IOException("رد الرفع مفيهوش بيانات الملف")
        val uri = f.optString("uri"); val name = f.optString("name")
        if (uri.isBlank()) throw IOException("رد الرفع مفيهوش رابط")
        var state = f.optString("state", "ACTIVE")
        var waited = 0
        while (state == "PROCESSING" && waited < 90) {
            Thread.sleep(2000L); waited += 2
            val g = http("GET", BASE + "/v1beta/" + name, key, null, emptyMap(), 20000)
            bad(g, "حالة الملف")?.let { throw it }
            state = JSONObject(g.text).optString("state", "ACTIVE")
        }
        if (state == "FAILED") throw IOException("جوجل فشلت في معالجة الصوت المرفوع")
        uri to name
    }

    /** مسح الملف بعد الاستخدام (محاولة واحدة، من غير تأثير لو فشلت — بيتمسح لوحده بعد ٤٨ ساعة) */
    fun deleteFile(key: String, name: String) {
        if (name.isBlank()) return
        try { http("DELETE", BASE + "/v1beta/" + name, key, null, emptyMap(), 15000) } catch (_: Throwable) {}
    }

    /** كود اللغة (ISO) ← BCP-47 اللي الموديل بيقبله (فاضي = اكتشاف تلقائي) */
    fun bcp(iso: String): String = when (iso.trim().lowercase()) {
        "en" -> "en-US"; "ar" -> "ar-EG"; "fr" -> "fr-FR"; "es" -> "es-419"; "de" -> "de-DE"; "tr" -> "tr-TR"; "ru" -> "ru-RU"
        "ja" -> "ja-JP"; "ko" -> "ko-KR"; "zh" -> "cmn-Hans-CN"; "it" -> "it-IT"; "pt" -> "pt-BR"; "hi" -> "hi-IN"; "fa" -> "fa-IR"
        "nl" -> "nl-NL"; "pl" -> "pl-PL"; "cs" -> "cs-CZ"; else -> ""
    }

    private fun offOf(v: Any?): Double = when (v) {
        is Number -> v.toDouble()
        is String -> v.trim().removeSuffix("s").toDoubleOrNull() ?: -1.0
        is JSONObject -> v.optDouble("seconds", 0.0) + v.optDouble("nanos", 0.0) / 1e9
        else -> -1.0
    }

    /** يفرّغ ملف مرفوع. بيرجّع (النص الكامل، الكلمات بتوقيتها). التوقيت بالكلمة مفعّل دايمًا، والمتكلمين اختياري */
    fun transcribe(key: String, model: String, uri: String, mime: String, lang: String, speakers: Boolean, log: (String) -> Unit): Pair<String, List<Word>> = retry("التفريغ", log) {
        val m = JSONObject().put("type", "verbatim").put("timestamp_granularities", JSONArray().put("word"))
        if (speakers) m.put("diarization_mode", "speaker")
        val tc = JSONObject().put("mode", m)
        val code = bcp(lang)
        if (code.isNotEmpty()) tc.put("language_codes", JSONArray().put(code))
        val body = JSONObject().put("model", model)
            .put("input", JSONArray().put(JSONObject().put("type", "audio").put("uri", uri).put("mime_type", mime)))
            .put("generation_config", JSONObject().put("transcription_config", tc))
        val bytes = body.toString().toByteArray(Charsets.UTF_8)
        val r = http("POST", BASE + "/v1beta/interactions", key, bytes, mapOf("Content-Type" to "application/json"), 900000)
        bad(r, "التفريغ")?.let { throw it }
        try { NetUse.api(bytes.size.toLong(), r.text) } catch (_: Throwable) {}
        parse(r.text)
    }

    /** يقرا رد Interactions: النص + word_info من الـannotations */
    fun parse(txt: String): Pair<String, List<Word>> {
        val j = JSONObject(txt)
        val status = j.optString("status", "completed")
        val steps = j.optJSONArray("steps") ?: JSONArray()
        val sb = StringBuilder(); val words = ArrayList<Word>()
        for (si in 0 until steps.length()) {
            val st = steps.optJSONObject(si) ?: continue
            val content = st.optJSONArray("content") ?: continue
            for (ci in 0 until content.length()) {
                val c = content.optJSONObject(ci) ?: continue
                val t = c.optString("text", "")
                if (t.isNotEmpty()) { if (sb.isNotEmpty()) sb.append(' '); sb.append(t) }
                val ann = c.optJSONArray("annotations") ?: continue
                for (ai in 0 until ann.length()) {
                    val a = ann.optJSONObject(ai) ?: continue
                    if (a.optString("type") != "word_info") continue
                    val wt = a.optString("text", "").trim(); if (wt.isEmpty()) continue
                    val s = offOf(a.opt("start_offset")); val e = offOf(a.opt("end_offset"))
                    if (s < 0) continue
                    words.add(Word(wt, s, if (e >= s) e else s + 0.3, a.optString("speaker", "")))
                }
            }
        }
        if (sb.isEmpty() && words.isEmpty() && status != "completed") throw IOException("رد التفريغ مش مكتمل (الحالة: " + status + ")")
        val text = if (sb.isNotEmpty()) sb.toString().trim() else words.joinToString(" ") { it.text }
        return text to words
    }

    private fun isCjk(s: String): Boolean = s.any { val c = it.code; (c in 0x3040..0x30FF) || (c in 0x4E00..0x9FFF) || (c in 0xAC00..0xD7AF) }
    private fun endsSentence(t: String): Boolean {
        val x = t.trimEnd('"', '\'', ')', ']', '»', '”', '’', ' ')
        return x.isNotEmpty() && (x.last() in ".!?؟…。！？" )
    }

    /** كلمات ← جمل: بنقطع عند علامة نهاية جملة، أو وقفة طويلة، أو تغيّر المتكلم، أو جملة طويلة زيادة */
    fun sentences(words: List<Word>): List<Sent> {
        val out = ArrayList<Sent>()
        val cur = ArrayList<Word>()
        fun flush() {
            if (cur.isEmpty()) return
            val joiner = if (isCjk(cur.first().text)) "" else " "
            val t = cur.joinToString(joiner) { it.text }.trim()
            if (t.isNotEmpty()) out.add(Sent(cur.first().start, maxOf(cur.last().end, cur.first().start + 0.5), t, cur.first().spk))
            cur.clear()
        }
        for (w in words) {
            if (cur.isNotEmpty()) {
                val prev = cur.last()
                val gap = w.start - prev.end
                val spkChange = w.spk.isNotEmpty() && prev.spk.isNotEmpty() && w.spk != prev.spk
                val len = w.end - cur.first().start
                val brk = endsSentence(prev.text) || gap > 0.9 || spkChange || (len > 11.0 && (gap > 0.35 || prev.text.trimEnd().endsWith(",") || prev.text.trimEnd().endsWith("،"))) || cur.size >= 30
                if (brk) flush()
            }
            cur.add(w)
        }
        flush()
        return out
    }

    /** احتياطي لو الرد من غير كلمات بتوقيت: تقسيم النص على علامات الجمل وتوزيع الزمن بالتناسب مع الطول */
    fun sentencesFromText(text: String, durSec: Double): List<Sent> {
        val parts = Regex("(?<=[.!?؟…。！？])\\s+").split(text.trim()).map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.isEmpty() || durSec <= 0) return emptyList()
        val total = parts.sumOf { it.length }.coerceAtLeast(1)
        var t = 0.0
        val out = ArrayList<Sent>()
        for (p in parts) { val d = durSec * p.length / total; out.add(Sent(t, t + d, p, "")); t += d }
        return out
    }

    /** وصف الهدف: لهجة/أسلوب. dialect فاضي = فصحى */
    fun target(dialect: String): String {
        val style = Cfg.str("tone_style", "").ifBlank { "تلقائي" }
        val sb = StringBuilder()
        if (dialect.isBlank()) sb.append("Translate into Modern Standard Arabic (fusha). ")
        else {
            sb.append("Translate into the Arabic dialect: ").append(dialect).append(" — real colloquial speech as native speakers talk, NOT Modern Standard Arabic. ")
            if (dialect == "مصري") sb.append("Use pure Egyptian Arabic: ده/دي/دول, إيه, ليه, إزاي, فين, إمتى, مين, اللي, مش, مفيش, عايز, دلوقتي, كده, عشان, أوي; present tense with ب (بيقول), future with ه (هعمل), negation ما…ش. ")
        }
        if (TrNorm.style(style) == TrNorm.FAMILY) sb.append("Style: family-friendly — soften profanity, insults and sexual innuendo into mild, polite wording suitable for all ages while keeping the meaning. ")
        else sb.append("Style: literal — translate exactly what was said with the same words and the same strength of swearing, no softening and no polishing. ")
        sb.append("Translate only what was actually said — do not add words or meanings that are not in the original, and do not remove what is there. ")
        return sb.toString()
    }

    /** ترجمة جمل بسياق: ctx = (الأصل، ترجمته لو موجودة) لكل اللي فات — للاتساق في الأسماء والضمائر والمصطلحات بس */
    fun translate(key: String, model: String, ctx: List<Pair<String, String?>>, texts: List<String>, sl: String, dialect: String, log: (String) -> Unit): List<String?> = retry("الترجمة", log) {
        val sys = "You are a professional subtitle translator. " + target(dialect) +
            "Keep the meaning, tone, names and numbers; never merge or split items; do not explain. " +
            "The input is a JSON object {\"context\": [...], \"items\": [{\"i\": index, \"t\": text}]}. " +
            "\"context\" is everything said earlier in the same video, in order (each entry has the original \"o\" and, when already translated, \"t\"). Use it ONLY to keep names, pronouns, gender, terminology and tone consistent with what was already translated — never output context entries. " +
            "Reply with ONLY a JSON array of objects {\"i\": index, \"t\": translation} for every item in \"items\", using the same i values." + DubSet.promptBlock()
        val c = JSONArray()
        for ((o, t) in ctx) { val e = JSONObject().put("o", o); if (!t.isNullOrBlank()) e.put("t", t); c.put(e) }
        val items = JSONArray()
        for ((i, t) in texts.withIndex()) items.put(JSONObject().put("i", i).put("t", t))
        val user = (if (sl.isNotEmpty() && sl != "auto") "Source language: $sl\n" else "") + JSONObject().put("context", c).put("items", items).toString()
        val body = JSONObject()
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", sys))))
            .put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", user)))))
            .put("generationConfig", JSONObject().put("temperature", 0.2).put("maxOutputTokens", 8192).put("responseMimeType", "application/json"))
        val bytes = body.toString().toByteArray(Charsets.UTF_8)
        val r = http("POST", BASE + "/v1beta/models/" + model + ":generateContent", key, bytes, mapOf("Content-Type" to "application/json; charset=UTF-8"), 180000)
        bad(r, "الترجمة")?.let { throw it }
        try { NetUse.api(bytes.size.toLong(), r.text) } catch (_: Throwable) {}
        val parts = JSONObject(r.text).optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts") ?: JSONArray()
        val sb = StringBuilder()
        for (k in 0 until parts.length()) sb.append(parts.optJSONObject(k)?.optString("text", "") ?: "")
        val content = sb.toString()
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
        out.toList()
    }
}
