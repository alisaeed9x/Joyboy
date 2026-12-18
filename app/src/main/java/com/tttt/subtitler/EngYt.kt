package com.tttt.subtitler

import android.app.Activity
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

/**
 * (v2069) ▶ محرك اليوتيوب: بدل ما يسحب الصوت ويرفعه، بيبعت رابط الفيديو لجوجل (YouTube URL — فيديوهات عامة بس) والموديل بيسمع ويفرّغ ويترجم في طلب واحد.
 * مفاتيحه هي قايمة مفاتيح جيميناي نفسها (بالحقن من EngineList). بيظهر في اختيار المحرك لما فيديو يوتيوب يكون مفتوح بس. الترجمة بلهجة/أسلوب الإعدادات الحالية.
 * التوقيت من الموديل (دقته أقل من موديل التفريغ المخصوص). ما اتجرّبش على جهاز.
 */
object YtPlug : EnginePlug {
    override val id = "ytgem"
    override val nameAr = "محرك اليوتيوب"
    override val icon = "▶"
    override val color: Int get() = 0xFFE53935.toInt()
    override val modeWav = "yt_wav"
    override val modeAac = "yt_aac"
    override val modeTxOnly = "yt_only"
    override val caps = EngineCaps(dialect = true, tone = true, translates = true, transcribeOnly = true, audioIn = true, json = true)
    override val speedPresets = emptyList<SpeedPreset>()
    val cfg: EngineCfg = EngineCfg("ytgem")
    val kit: EngineKeys = object : EngineKeys {
        private fun src(): EngineKeys? = KeysSource.get(id)
        override fun all(): List<String> = src()?.all() ?: emptyList()
        override fun add(k: String): Boolean = src()?.add(k) ?: false
        override fun summary(): String = src()?.summary() ?: ""
        override fun roles(): Triple<List<String>, List<String>, List<String>> = src()?.roles() ?: Triple(all(), emptyList(), emptyList())
    }
    override val keys: EngineKeys = kit
    override val keyHint: String get() = "مفاتيح جيميناي نفسها (AIza… مجانية من aistudio.google.com)"
    override val keysHintTr: String get() = "بيستخدم قايمة مفاتيح جيميناي: كل مقطع بمفتاح"
    override val netHost: String get() = "generativelanguage.googleapis.com"
    override fun keysReady(): Boolean = kit.count() > 0
    override fun engineLabel(c: Conf): String = "محرك اليوتيوب"
    override fun needKey(act: Activity, onSaved: () -> Unit): Boolean = false
    override fun ensureKeys(act: Activity, onDone: () -> Unit) = onDone()
    override fun keyGuide(act: Activity, onKey: (String) -> Unit) {}

    /** بيظهر في اختيار المحرك لما فيديو يوتيوب يكون مفتوح بس */
    override fun pickable(): Boolean = YtNow.isYoutube()

    // (v2078 — عطل علي: 404 «models/gemini-3-flash is not found») الاسم الصح بتاع جيميناي 3 فلاش هو gemini-3-flash-preview. الافتراضي بقى الاسم المتحرك gemini-flash-latest (مابيتشالش)
    val models = listOf("gemini-flash-latest", "gemini-3-flash-preview", "gemini-3.1-flash-lite", "gemini-2.5-flash-lite")
    override val modelDefault: String get() = models[0]
    override fun modelName(): String = models.getOrNull(cfg.int("model", 0)) ?: models[0]
    override fun modelNote(): String = "🧠 " + modelName() + " · رابط اليوتيوب مباشرة (فيديوهات عامة بس)"
    fun windowSec(): Int = when (cfg.int("batch", 1)) { 0 -> 300; 1 -> 600; else -> 900 }
    fun lowRes(): Boolean = cfg.int("res", 0) == 0

    override val choices = listOf(
        EngineChoice("model", "🧠 الموديل", "الموديل اللي بيسمع الفيديو ويفرّغ ويترجم", "الأخف أسرع وأرخص لكنه أقل دقة في الكلام الصعب", 0,
            models, models, models.map { "🧠 موديل اليوتيوب: $it" }),
        EngineChoice("batch", "⏱ طول المقطع", "كل طلب بيغطي المدة دي من الفيديو", "كل طلب بيعالج الفيديو من أوله (حسب حد جوجل)، فالمقاطع الأطول = طلبات أقل وتوكنز أقل", 1,
            listOf("٥ دقايق", "١٠ دقايق", "١٥ دقيقة"), listOf("٥د", "١٠د", "١٥د"), listOf("⏱ مقطع اليوتيوب: ٥ دقايق", "⏱ مقطع اليوتيوب: ١٠ دقايق", "⏱ مقطع اليوتيوب: ١٥ دقيقة")),
        EngineChoice("res", "🎞 جودة الصورة للمعالجة", "الصوت هو المهم: الصورة المنخفضة بتوفّر توكنز كتير", "منخفضة تكفي للتفريغ والترجمة", 0,
            listOf("منخفضة (أرخص)", "عادية"), listOf("منخفضة", "عادية"), listOf("🎞 جودة المعالجة: منخفضة", "🎞 جودة المعالجة: عادية")))

    override fun settingsSection(act: Activity, ui: Ui, th: Theme): EngineSettingsUi =
        KitLocalSettings(act, ui, th, this, "▶ محرك اليوتيوب", "بيبعت رابط فيديو اليوتيوب لجوجل والموديل بيفرّغ ويترجم من الفيديو نفسه (من غير تنزيل صوت). للفيديوهات العامة بس، والميزة تجريبية من جوجل. بيستخدم مفاتيح جيميناي. لغة/لهجة الترجمة من إعدادات الترجمة.")

    override fun createSession(a: EngineSessionArgs): EngineBackend = YtEngine(a.conf, a.openSource, a.store, a.host)
}

/** مصدر صوت وهمي: المحرك مابيسحبش صوت، بس بيحتاج المدة والمقاطع */
private class YtStub(private val durFn: () -> Double) : AudioSource {
    override fun durationSec(): Double = durFn()
    override fun wav(startSec: Double, endSec: Double): WavChunk? = WavChunk(Wav.header(0, 16000), startSec, maxOf(0.0, endSec - startSec), false, 1.0, maxOf(0.0, endSec - startSec))
    override fun close() {}
}

class YtEngine(conf: Conf, openSource: () -> AudioSource, store: Store?, host: Host) : SimpleEngine(conf, { YtStub { host.playerDuration() } }, store, host, "ytgem") {
    private val cfg = YtPlug.cfg
    private val url0 = YtNow.url()
    private val trMap = java.util.concurrent.ConcurrentHashMap<String, String>()

    override fun chunkSec(): Int = YtPlug.windowSec()
    override fun audioTools(): Boolean = false
    override fun notReady(): String? {
        if (url0.isEmpty()) return "محرك اليوتيوب: الفيديو الحالي مش يوتيوب — اختار محرك تاني"
        if (YtPlug.kit.count() == 0) return "محرك اليوتيوب: مفيش مفاتيح جيميناي — ضيفها من إعدادات محرك جيميناي"
        return null
    }

    override fun transcribe(wav: ByteArray, durSec: Double, lang: String, log: (String) -> Unit): Pair<String, List<Seg>> {
        val i = curChunk.coerceAtLeast(0)
        val a = i * chunkSec().toDouble()
        val b = a + durSec
        val keys = YtPlug.kit.all()
        if (keys.isEmpty()) throw FatalEngineErr("محرك اليوتيوب: مفيش مفاتيح جيميناي")
        val d = try { TrWizard.dialectWanted() } catch (_: Throwable) { "" }
        var last: Exception? = null
        for (k in keys.indices) {
            val key = keys[(i + k) % keys.size]
            try {
                log("🔑 مقطع " + (i + 1) + " ← مفتاح …" + key.takeLast(4) + " · من " + YtApi.mmss(a) + " إلى " + YtApi.mmss(b))
                val items = YtApi.subtitles(key, YtPlug.modelName(), url0, a, b, lang, d, !transOnly, YtPlug.lowRes(), log)
                val out = ArrayList<Seg>()
                for (x in items) {
                    val o = x.o.trim()
                    if (o.isEmpty() || AsrClean.isHallucination(o)) continue
                    out.add(Seg(x.s - a, x.e - a, o))
                    if (x.t.isNotBlank()) trMap[o] = x.t.trim()
                }
                log("▶ محرك اليوتيوب: " + out.size + " جملة" + (if (out.isEmpty()) " (مفيش كلام واضح في المقطع)" else ""))
                return lang.ifBlank { "" } to out
            }
            catch (e: YtApi.Bad) { throw FatalEngineErr(e.message ?: "الفيديو مش متاح للمعالجة") }
            catch (e: FatalEngineErr) { last = e; log("⚠ مفتاح مرفوض — بجرّب اللي بعده") }
            catch (e: YtApi.NoRetry) { last = e; log("⚠ كوتة المفتاح خلصت — بجرّب اللي بعده") }
            catch (e: IOException) { last = e; log("⚠ مقطع " + (i + 1) + " فشل بمفتاح (" + (e.message ?: "").take(60) + ") — بجرّب اللي بعده") }
        }
        throw last ?: IOException("محرك اليوتيوب فشل")
    }

    /** الترجمة جت مع التفريغ؛ اللي ناقص بيترجم بطلب نصي عادي */
    override fun translate(texts: List<String>, srcLang: String, dialect: String, log: (String) -> Unit): List<String?> {
        val out = arrayOfNulls<String>(texts.size)
        for (k in texts.indices) out[k] = trMap[texts[k].trim()]
        val miss = texts.indices.filter { out[it] == null }
        if (miss.isNotEmpty()) {
            val keys = YtPlug.kit.all()
            val d = dialect.ifBlank { try { TrWizard.dialectWanted() } catch (_: Throwable) { "" } }
            var last: Exception? = null
            for (k in keys.indices) {
                try {
                    val r = YtApi.translateText(keys[k], YtPlug.modelName(), miss.map { texts[it] }, srcLang, d, log)
                    for ((q, idx) in miss.withIndex()) out[idx] = r.getOrNull(q)
                    last = null; break
                } catch (e: IOException) { last = e }
            }
            if (last != null) log("⚠ ترجمة الجمل الناقصة فشلت: " + (last.message ?: "").take(80))
        }
        return out.toList()
    }
}

private object YtApi {
    const val BASE = "https://generativelanguage.googleapis.com"
    class Retry(m: String, val waitMs: Long) : IOException(m)
    class NoRetry(m: String) : IOException(m)
    class Bad(m: String) : IOException(m)
    class Item(val s: Double, val e: Double, val o: String, val t: String)
    private class Resp(val code: Int, val text: String, val headers: Map<String, List<String>>)

    fun mmss(sec: Double): String {
        val t = sec.toInt().coerceAtLeast(0); val h = t / 3600; val m = (t % 3600) / 60; val s = t % 60
        return if (h > 0) String.format(java.util.Locale.US, "%d:%02d:%02d", h, m, s) else String.format(java.util.Locale.US, "%d:%02d", m, s)
    }

    private fun post(url: String, key: String, body: ByteArray, readMs: Int): Resp {
        val c = java.net.URL(url).openConnection() as java.net.HttpURLConnection
        try {
            c.requestMethod = "POST"; c.connectTimeout = 20000; c.readTimeout = readMs
            c.setRequestProperty("x-goog-api-key", key); c.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            c.doOutput = true; c.setFixedLengthStreamingMode(body.size); c.outputStream.use { it.write(body) }
            val code = c.responseCode
            val txt = (if (code in 200..299) c.inputStream else c.errorStream)?.use { String(it.readBytes(), Charsets.UTF_8) } ?: ""
            val hd = HashMap<String, List<String>>()
            for ((k, v) in c.headerFields) if (k != null) hd[k.lowercase()] = v
            return Resp(code, txt, hd)
        } finally { try { c.disconnect() } catch (_: Throwable) {} }
    }

    private fun bad(r: Resp, what: String): Exception? {
        if (r.code in 200..299) return null
        val low = r.text.lowercase()
        val msg = what + " رفض (كود " + r.code + "): " + r.text.take(240)
        if ((r.code == 400 || r.code == 403 || r.code == 404) && (low.contains("youtube") || low.contains("video"))) return Bad("الفيديو مش متاح للمعالجة — لازم يكون عام (مش خاص/مقيّد بالعمر/مباشر) والخاصية تجريبية من جوجل: " + r.text.take(160))
        if (r.code == 401 || r.code == 403) return FatalEngineErr("مفتاح غلط أو مرفوض أو الـ API مش مفعّل على المشروع — صحّحه من إعدادات محرك جيميناي")
        if (r.code == 429) {
            if (low.contains("perday") || low.contains("per day")) return NoRetry("كوتة اليوم خلصت للمفتاح ده")
            return Retry(msg, (r.headers["retry-after"]?.firstOrNull()?.toLongOrNull() ?: 0L) * 1000L)
        }
        if (r.code >= 500) return Retry(msg, 0L)
        if (r.code == 400 || r.code == 404 || r.code == 413 || r.code == 415 || r.code == 422) return Bad(msg)
        return IOException(msg)
    }

    private fun <T> retry(what: String, log: (String) -> Unit, op: () -> T): T {
        var last: Exception = IOException(what + " فشل")
        for (attempt in 1..3) {
            try { return op() }
            catch (e: Retry) { last = e; val wait = maxOf(15000L * attempt, e.waitMs).coerceAtMost(90_000L); if (attempt < 3) { log("⏳ " + what + ": ضغط/كوتا — إعادة بعد " + wait / 1000 + " ثانية"); Thread.sleep(wait) } }
            catch (e: Bad) { throw e }
            catch (e: NoRetry) { throw e }
            catch (e: FatalEngineErr) { throw e }
            catch (e: IOException) { last = e; if (attempt < 3) Thread.sleep(6000L) }
        }
        throw last
    }

    private fun textOf(resp: String, model: String): String {
        val j = JSONObject(resp)
        j.optJSONObject("promptFeedback")?.optString("blockReason", "")?.takeIf { it.isNotBlank() }?.let { throw IOException("جوجل رفضت المحتوى ($it)") }
        val parts = j.optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts") ?: JSONArray()
        val sb = StringBuilder()
        for (k in 0 until parts.length()) sb.append(parts.optJSONObject(k)?.optString("text", "") ?: "")
        if (sb.isBlank()) throw IOException("رد " + model + " فاضي")
        return sb.toString()
    }

    /** "83.5" / "83.5s" / "1:23" / "1:23.5" / "0:01:23" ← ثواني */
    private fun secOf(v: Any?): Double {
        if (v is Number) return v.toDouble()
        val s = (v as? String)?.trim()?.removeSuffix("s") ?: return -1.0
        if (s.isEmpty()) return -1.0
        val p = s.split(":")
        var t = 0.0
        for (x in p) t = t * 60 + (x.trim().toDoubleOrNull() ?: return -1.0)
        return t
    }

    private fun target(dialect: String): String {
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

    /** ترجمة وتفريغ مقطع من فيديو يوتيوب في طلب واحد. التوقيت مطلق (ثواني من بداية الفيديو) */
    fun subtitles(key: String, model: String, url: String, a: Double, b: Double, lang: String, dialect: String, withTr: Boolean, lowRes: Boolean, log: (String) -> Unit): List<Item> = retry("تفريغ اليوتيوب", log) {
        val sys = "You are a professional subtitle transcriber" + (if (withTr) " and translator" else "") + ". You are given a YouTube video. " +
            "Listen to its audio and write subtitles ONLY for the part of the video from " + mmss(a) + " to " + mmss(b) + " — ignore everything outside this range. " +
            "Transcribe exactly what is said in the original language, split into short subtitle-sized sentences (at most about 10 seconds each), never invent speech, skip music, sound effects and silence, no [music] tags. " +
            (if (lang.isNotBlank()) "The spoken language is: $lang. " else "") +
            "\"s\" and \"e\" are ABSOLUTE positions in the whole video in seconds with one decimal (for example 83.5) — NOT relative to the range. " +
            (if (withTr) target(dialect) + "Each item has \"o\" (original) and \"t\" (translation). " else "Each item has \"o\" (original text) only. ") +
            "Reply with ONLY a JSON array of objects " + (if (withTr) "{\"s\":12.3,\"e\":15.8,\"o\":\"...\",\"t\":\"...\"}" else "{\"s\":12.3,\"e\":15.8,\"o\":\"...\"}") + " in time order."
        val gen = JSONObject().put("temperature", 0.2).put("maxOutputTokens", 32768).put("responseMimeType", "application/json")
        if (lowRes) gen.put("mediaResolution", "MEDIA_RESOLUTION_LOW")
        val body = JSONObject()
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", sys))))
            .put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", JSONArray()
                .put(JSONObject().put("fileData", JSONObject().put("fileUri", url)))
                .put(JSONObject().put("text", "Subtitle this video from " + mmss(a) + " to " + mmss(b) + ".")))))
            .put("generationConfig", gen)
        val bytes = body.toString().toByteArray(Charsets.UTF_8)
        val r = post(BASE + "/v1beta/models/" + model + ":generateContent", key, bytes, 600000)
        bad(r, "تفريغ اليوتيوب")?.let { throw it }
        try { NetUse.api(bytes.size.toLong(), r.text) } catch (_: Throwable) {}
        val content = textOf(r.text, model)
        val i0 = content.indexOf('['); val i1 = content.lastIndexOf(']')
        if (i0 < 0 || i1 <= i0) throw IOException("رد " + model + " مش JSON array")
        val arr = JSONArray(content.substring(i0, i1 + 1))
        val out = ArrayList<Item>()
        for (k in 0 until arr.length()) {
            val o = arr.optJSONObject(k) ?: continue
            val s = secOf(o.opt("s")); var e = secOf(o.opt("e"))
            val txt = o.optString("o", "").trim()
            if (s < 0 || txt.isEmpty()) continue
            if (s < a - 1.0 || s > b + 1.0) continue
            if (e <= s) e = s + 2.0
            out.add(Item(maxOf(s, a), minOf(maxOf(e, s + 0.5), b + 1.0), txt, o.optString("t", "").trim()))
        }
        out.sortBy { it.s }
        out
    }

    /** ترجمة جمل ناقصة (نص ← نص) */
    fun translateText(key: String, model: String, texts: List<String>, sl: String, dialect: String, log: (String) -> Unit): List<String?> = retry("الترجمة", log) {
        val sys = "You are a professional subtitle translator. " + target(dialect) + "Keep the meaning, tone, names and numbers; never merge or split items; do not explain. Reply with ONLY a JSON array of strings, one translation per input item, same order and same count."
        val user = (if (sl.isNotEmpty() && sl != "auto") "Source language: $sl\n" else "") + JSONArray(texts).toString()
        val body = JSONObject()
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", sys))))
            .put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", user)))))
            .put("generationConfig", JSONObject().put("temperature", 0.2).put("maxOutputTokens", 8192).put("responseMimeType", "application/json"))
        val bytes = body.toString().toByteArray(Charsets.UTF_8)
        val r = post(BASE + "/v1beta/models/" + model + ":generateContent", key, bytes, 180000)
        bad(r, "الترجمة")?.let { throw it }
        try { NetUse.api(bytes.size.toLong(), r.text) } catch (_: Throwable) {}
        val content = textOf(r.text, model)
        val i0 = content.indexOf('['); val i1 = content.lastIndexOf(']')
        if (i0 < 0 || i1 <= i0) throw IOException("رد " + model + " مش JSON array")
        val arr = JSONArray(content.substring(i0, i1 + 1))
        val out = arrayOfNulls<String>(texts.size)
        for (k in 0 until minOf(arr.length(), texts.size)) { val t = arr.optString(k, "").trim(); if (t.isNotEmpty()) out[k] = t }
        out.toList()
    }
}
