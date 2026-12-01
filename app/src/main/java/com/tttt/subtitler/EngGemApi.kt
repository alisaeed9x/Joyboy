package com.tttt.subtitler

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

// (v1497) S6: نداءات Gemini API وstream الرد (انتقلت من Core.kt)
class NoKey : Exception("مفيش مفتاح جيميناي — ضيف مفتاح من الإعدادات")
class ApiErr(val code: Int, val raw: String) : Exception("[$code] $raw")

/** (v1515) R5: سياق المحاولة لجلسة واحدة — تعلّم سقف التوكنز ومستوى التفكير والموديلات المتعطّلة. كل جلسة بتبني نسختها ومفيش مشاركة بين جلستين */
class GemTuning {
    val thinkVar = java.util.concurrent.ConcurrentHashMap<String, Int>()
    val tokenCap = java.util.concurrent.ConcurrentHashMap<String, Int>()
    val deadModels: java.util.concurrent.ConcurrentHashMap.KeySetView<String, Boolean> = java.util.concurrent.ConcurrentHashMap.newKeySet()
}

object Api {
    var base = "https://generativelanguage.googleapis.com/v1beta"
    class Result(val text: String, val finish: String)

    private val SAFETY = listOf("SEXUALLY_EXPLICIT", "HARASSMENT", "HATE_SPEECH", "DANGEROUS_CONTENT").joinToString(",") {
        "{\"category\":\"HARM_CATEGORY_$it\",\"threshold\":\"BLOCK_NONE\"}"
    }

    /**
     * طلب generateContent. الصوت (wav) بيتبعت stream على دفعات (من غير ما نبني نص base64 كبير في الرام).
     */
    /** طلب generateContent بصورة JPEG + نص (للوضع البصري) */
    fun generateImage(model: String, key: String, prompt: String, jpeg: ByteArray, maxTokens: Int = 6000, temp: Double = 0.0, system: String? = null, owner: CallOwner? = null): Result {
        Quota.hit(model); Stats.req(model, key)
        val b64 = java.util.Base64.getEncoder().encodeToString(jpeg)
        val sys = if (system.isNullOrBlank()) "" else "\"systemInstruction\":{\"parts\":[{\"text\":" + JSONObject.quote(system) + "}]},"
        val body = "{" + sys + "\"contents\":[{\"parts\":[{\"inline_data\":{\"mime_type\":\"image/jpeg\",\"data\":\"" + b64 + "\"}},{\"text\":" + JSONObject.quote(prompt) + "}]}]," +
            "\"generationConfig\":{\"maxOutputTokens\":$maxTokens,\"temperature\":$temp,\"responseMimeType\":\"application/json\"},\"safetySettings\":[$SAFETY]}"
        val bytes = body.toByteArray(Charsets.UTF_8)
        val c = URL("$base/models/$model:generateContent").openConnection() as HttpURLConnection
        owner?.track(c)   // (v1518) إلغاء المالك بيقطع الاتصال ده فورًا — اتصالات مالكين تانيين والصوت مش متتبعة هنا
        try {
            c.requestMethod = "POST"; c.doOutput = true; c.connectTimeout = 20000; c.readTimeout = 60000
            c.setRequestProperty("Content-Type", "application/json"); c.setRequestProperty("x-goog-api-key", key); c.setFixedLengthStreamingMode(bytes.size)
            c.outputStream.use { it.write(bytes) }
            val code = c.responseCode
            val txt = (if (code < 300) c.inputStream else c.errorStream)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            NetUse.api(bytes.size.toLong(), txt)
            if (code >= 300) throw ApiErr(code, try { JSONObject(txt).getJSONObject("error").getString("message") } catch (_: Exception) { "HTTP $code" })
            val cand = JSONObject(txt).optJSONArray("candidates")?.optJSONObject(0) ?: return Result("", "")
            val parts = cand.optJSONObject("content")?.optJSONArray("parts")
            val sb = StringBuilder()
            if (parts != null) for (i in 0 until parts.length()) sb.append(parts.optJSONObject(i)?.optString("text", "") ?: "")
            return Result(sb.toString(), cand.optString("finishReason", ""))
        } finally { owner?.untrack(c); c.disconnect() }
    }



    /** (v1286) شات متعدد الأدوار مع systemInstruction ومرفق اختياري (صورة/PDF/صوت) — بيرمي ApiErr بكود HTTP عشان الشات يبدّل المفتاح */
    fun generateChat(model: String, key: String, system: String, turns: List<Pair<String, String>>, mime: String?, data: ByteArray?, maxTokens: Int = 2048, temp: Double = 0.7): Result {
        Quota.hit(model); Stats.req(model, key)
        val contents = org.json.JSONArray()
        for ((i, t) in turns.withIndex()) {
            val parts = org.json.JSONArray()
            if (data != null && mime != null && i == turns.size - 1 && t.first == "user")
                parts.put(JSONObject().put("inline_data", JSONObject().put("mime_type", mime).put("data", java.util.Base64.getEncoder().encodeToString(data))))
            parts.put(JSONObject().put("text", t.second))
            contents.put(JSONObject().put("role", t.first).put("parts", parts))
        }
        val root = JSONObject().put("contents", contents)
            .put("systemInstruction", JSONObject().put("parts", org.json.JSONArray().put(JSONObject().put("text", system))))
            .put("generationConfig", JSONObject().put("maxOutputTokens", maxTokens).put("temperature", temp))
            .put("safetySettings", org.json.JSONArray("[$SAFETY]"))
        val bytes = root.toString().toByteArray(Charsets.UTF_8)
        val c = URL("$base/models/$model:generateContent").openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"; c.doOutput = true; c.connectTimeout = 20000; c.readTimeout = 90000
            c.setRequestProperty("Content-Type", "application/json"); c.setRequestProperty("x-goog-api-key", key); c.setFixedLengthStreamingMode(bytes.size)
            c.outputStream.use { it.write(bytes) }
            val code = c.responseCode
            val txt = (if (code < 300) c.inputStream else c.errorStream)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            NetUse.api(bytes.size.toLong(), txt)
            if (code >= 300) throw ApiErr(code, errMsg(code, txt))
            val cand = try { JSONObject(txt).optJSONArray("candidates")?.optJSONObject(0) } catch (_: Exception) { null } ?: return Result("", "")
            val parts = cand.optJSONObject("content")?.optJSONArray("parts")
            val sb = StringBuilder()
            if (parts != null) for (i in 0 until parts.length()) sb.append(parts.optJSONObject(i)?.optString("text", "") ?: "")
            return Result(sb.toString(), cand.optString("finishReason", ""))
        } finally { try { c.disconnect() } catch (_: Throwable) {} }
    }

    class ModelRow(val id: String, val display: String)

    /** كل الموديلات اللي المفتاح ده يقدر يستخدمها في generateContent (بيعدّي على كل الصفحات) */
    fun listModels(key: String): List<ModelRow> {
        val out = ArrayList<ModelRow>()
        var token = ""
        var pages = 0
        while (pages++ < 10) {
            val u = "$base/models?pageSize=200" + (if (token.isNotEmpty()) "&pageToken=" + java.net.URLEncoder.encode(token, "UTF-8") else "")
            val c = URL(u).openConnection() as HttpURLConnection
            try {
                c.requestMethod = "GET"; c.connectTimeout = 20000; c.readTimeout = 30000
                c.setRequestProperty("x-goog-api-key", key)
                val code = c.responseCode
                val txt = (if (code < 300) c.inputStream else c.errorStream)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
                if (code >= 300) throw ApiErr(code, try { JSONObject(txt).getJSONObject("error").getString("message") } catch (_: Exception) { "HTTP $code" })
                val j = JSONObject(txt)
                val arr = j.optJSONArray("models")
                if (arr != null) for (i in 0 until arr.length()) {
                    val m = arr.optJSONObject(i) ?: continue
                    val id = m.optString("name").removePrefix("models/")
                    if (id.isEmpty()) continue
                    val methods = m.optJSONArray("supportedGenerationMethods")
                    var gen = false
                    if (methods != null) for (k in 0 until methods.length()) if (methods.optString(k) == "generateContent") gen = true
                    if (gen) out.add(ModelRow(id, m.optString("displayName")))
                }
                token = j.optString("nextPageToken", "")
            } finally { c.disconnect() }
            if (token.isEmpty()) break
        }
        return out.distinctBy { it.id }.sortedBy { it.id }
    }

    /**
     * (v149) أكبر سبب لبطء رد Gemini: «التفكير» (thinking) شغّال تلقائي في موديلات 2.5 و3.x، فكل باتش بيستنى ثواني تفكير قبل أول حرف.
     * الترجمة مش محتاجاه، فبنقفله (أو بنخليه في الحد الأدنى). لو الموديل رفض الصيغة (400 فيها thinking) بنجرّب الصيغة التانية وبعدين من غيرها،
     * وبنفتكر اللي نفع لكل موديل.
     */
    private fun thinkCfg(model: String, v: Int): String {
        val m = model.lowercase()
        val three = m.contains("gemini-3") || m.contains("latest")
        val pro = m.contains("pro")
        val level = ",\"thinkingConfig\":{\"thinkingLevel\":\"" + (if (pro) "low" else "minimal") + "\"}"
        val budget = ",\"thinkingConfig\":{\"thinkingBudget\":" + (if (pro) 128 else 0) + "}"
        return when (v) { 0 -> if (three) level else budget; 1 -> if (three) budget else level; else -> "" }
    }

    /** (v177) حد طول رد الباتش: 8192 توكن كان بيتقطع فيه الرد في المقاطع الطويلة/الكتيرة الكلام (كل جملة معاها حقول كتير) فيرجع ناقص من الآخر.
     *  بيزيد مع طول المقطع (حتى 24576). لو الموديل رفض الرقم الكبير (400) بنرجع لـ 8192 ونفتكر ده للموديل. */
    fun outTokens(durSec: Double): Int = (durSec * 190).toInt().coerceIn(8192, 24576)   // (v1164) 150→190: الرد بقى فيه transcript قبل subtitles
    /** (v180) مهلة قراءة أقصر للخيط الحالي (الترجمة الحية: طلب أبطأ من ~12ث ملوش لازمة). null = الافتراضي 90ث */
    val readTimeoutOverride = ThreadLocal<Int?>()

    /** (v413) إثبات إن جيميناي اتنده فعلًا: كل طلب حقيقي بيتسجّل (قبل + بعد). لو مفيش سطور 🌐 في اللوج يبقى جيميناي ماتندهش خالص. */
    /** (v468) خطاف «طلب بطيء»: بيتنادى مرة واحدة لو طلب عدى 20 ثانية وهو طاير (المحرك بيوصله بشريط الحالة) */
    @Volatile var onSlow: ((String) -> Unit)? = null
    /** (v1004) رد HTML بدل JSON (صفحة خطأ/بروكسي/VPN/DNS بيحجب Gemini) — رسالة مفهومة بدل «<!DOCTYPE html…» */
    fun looksHtml(t: String): Boolean { val x = t.trimStart().take(40).lowercase(); return x.startsWith("<!doctype") || x.startsWith("<html") || x.startsWith("<?xml") }
    fun htmlMsg(code: Int, txt: String): String {
        try { LogStore.eng(GemPlug.id, "⚠ [Api] رد HTML بدل JSON (HTTP " + code + "): " + txt.replace(Regex("\\s+"), " ").take(300)) } catch (_: Throwable) {}
        return "جوجل رجّع صفحة HTML بدل رد JSON (HTTP " + code + ") — غالبًا النت/VPN/DNS بيحجب Gemini أو المفتاح غلط. جرّب بدّل الشبكة أو المفتاح."
    }
    fun errMsg(code: Int, txt: String): String {
        if (looksHtml(txt)) return htmlMsg(code, txt)
        return try { JSONObject(txt).getJSONObject("error").getString("message") } catch (_: Exception) { "HTTP " + code }
    }

    fun generate(model: String, key: String, prompt: String, wav: ByteArray? = null,
                 maxTokens: Int = 8192, temp: Double = 0.1, json: Boolean = true, search: Boolean = false, tuning: GemTuning): Result {
        val n = GemPlug.nextReq()
        val kind = if (wav != null) "صوت" else "نص"
        val tail = "…" + key.takeLast(4)
        val t0 = System.currentTimeMillis()
        LogStore.eng(GemPlug.id, "🌐 #$n طلب فعلي ← ${model.removePrefix("gemini-")} · مفتاح $tail · $kind" + (if (wav != null) " ${wav.size / 1024}KB" else " ${prompt.length}حرف"))
        val slowDone = java.util.concurrent.atomic.AtomicBoolean(false)   // (v468) مؤشر «باتش بيحاول»: مرة واحدة لكل طلب
        try { Thread { try { Thread.sleep(20_000L); if (!slowDone.get()) { val m = "⏳ #$n الباتش لسه بيحاول من أكتر من 20 ثانية…"; LogStore.eng(GemPlug.id, m); try { onSlow?.invoke(m) } catch (_: Throwable) {} } } catch (_: Throwable) {} }.apply { isDaemon = true }.start() } catch (_: Throwable) {}
        try {
            val r = generateInner(model, key, prompt, wav, maxTokens, temp, json, search, tuning).also { slowDone.set(true) }
            LogStore.eng(GemPlug.id, "🌐 #$n ✅ رد ${r.text.length}حرف في ${System.currentTimeMillis() - t0}ms" + (if (r.finish.isNotEmpty() && r.finish != "STOP") " (${r.finish})" else ""))
            return r
        } catch (e: Throwable) {
            slowDone.set(true)
            val m = if (e is ApiErr) "HTTP ${e.code}: " + (e.message ?: "").take(90) else (e.javaClass.simpleName + ": " + (e.message ?: "").take(90))
            LogStore.eng(GemPlug.id, "🌐 #$n ❌ فشل في ${System.currentTimeMillis() - t0}ms — $m")
            throw e
        }
    }

    /** (v443) طلب على موديل بعينه بمفتاح حقيقي */
    fun generateModel(model: String, key: String, prompt: String, wav: ByteArray?, maxTokens: Int, temp: Double, json: Boolean, search: Boolean, tuning: GemTuning): Result =
        generateInner(model, key, prompt, wav, maxTokens, temp, json, search, tuning)
    private fun generateInner(model: String, key: String, prompt: String, wav: ByteArray?,
                 maxTokens: Int, temp: Double, json: Boolean, search: Boolean, tuning: GemTuning): Result {
        Quota.hit(model); Stats.req(model, key)
        val mt0 = minOf(maxTokens, tuning.tokenCap[model] ?: Int.MAX_VALUE)
        if (search) return generateOnce(model, key, prompt, wav, mt0, temp, json, search, "")
        var v = tuning.thinkVar[model] ?: 0
        var mt = mt0
        while (true) {
            try {
                return generateOnce(model, key, prompt, wav, mt, temp, json, search, thinkCfg(model, v))
            }
            catch (e: ApiErr) {
                val r = e.raw
                if (e.code == 400 && mt > 8192 && (r.contains("max_output_tokens", true) || r.contains("maxOutputTokens", true) || r.contains("output token", true))) {
                    mt = 8192; tuning.tokenCap[model] = 8192; continue
                }
                if (e.code != 400 || v >= 2 || !r.contains("think", ignoreCase = true)) throw e
                v++; tuning.thinkVar[model] = v
            }
        }
    }

    /**
     * (v1065 — وضع الترجمة السريعة ⚡) نفس generate بس بـ streamGenerateContent?alt=sse:
     * onText بيتنده بالنص المتجمّع كل ما يوصل جزء من الرد، فالجمل المترجمة تظهر قبل ما الباتش كله يخلص.
     * الحالات الخاصة (زي 400 بسبب التفكير/سقف التوكنز) بتروح لـ generate العادي.
     */
    fun generateStream(model: String, key: String, prompt: String, wav: ByteArray?,
                       maxTokens: Int, temp: Double, tuning: GemTuning, onText: (String) -> Unit): Result {
        val n = GemPlug.nextReq()
        val t0 = System.currentTimeMillis()
        LogStore.eng(GemPlug.id, "🌐 #$n طلب ⚡stream ← ${model.removePrefix("gemini-")} · مفتاح …${key.takeLast(4)} · " + (if (wav != null) "صوت ${wav.size / 1024}KB" else "نص ${prompt.length}حرف"))
        val first = LongArray(1) { -1L }
        try {
            Quota.hit(model); Stats.req(model, key)
            val mt = minOf(maxTokens, tuning.tokenCap[model] ?: Int.MAX_VALUE)
            val r = try { streamOnce(model, key, prompt, wav, mt, temp, thinkCfg(model, tuning.thinkVar[model] ?: 0), onText, t0, first) }
            catch (e: ApiErr) { if (e.code == 400) return generate(model, key, prompt, wav, maxTokens, temp, true, false, tuning) else throw e }
            LogStore.eng(GemPlug.id, "🌐 #$n ✅ ⚡ أول جزء بعد ${first[0]}ms · الرد كامل ${r.text.length}حرف في ${System.currentTimeMillis() - t0}ms" + (if (r.finish.isNotEmpty() && r.finish != "STOP") " (${r.finish})" else ""))
            return r
        } catch (e: Throwable) {
            val m = if (e is ApiErr) "HTTP ${e.code}: " + (e.message ?: "").take(90) else (e.javaClass.simpleName + ": " + (e.message ?: "").take(90))
            LogStore.eng(GemPlug.id, "🌐 #$n ❌ ⚡ فشل في ${System.currentTimeMillis() - t0}ms — $m")
            throw e
        }
    }

    private fun streamOnce(model: String, key: String, prompt: String, wav: ByteArray?, maxTokens: Int, temp: Double, think: String,
                           onText: (String) -> Unit, t0: Long, first: LongArray): Result {
        val enc = java.util.Base64.getEncoder()
        val pk = if (wav != null) AudioEnc.pack(wav) else null
        val aud: ByteArray? = pk?.bytes
        val head = "{\"contents\":[{\"parts\":[" + (if (pk != null) "{\"inline_data\":{\"mime_type\":\"" + pk.mime + "\",\"data\":\"" else "")
        val mid = if (aud != null) "\"}}," else ""
        val textPart = "{\"text\":" + JSONObject.quote(prompt) + "}"
        val tail = "]}],\"generationConfig\":{\"maxOutputTokens\":$maxTokens,\"temperature\":$temp,\"responseMimeType\":\"application/json\"" + think + "},\"safetySettings\":[$SAFETY]}"
        val hb = head.toByteArray(Charsets.UTF_8)
        val mb = (mid + textPart + tail).toByteArray(Charsets.UTF_8)
        val b64Len = if (aud != null) ((aud.size + 2) / 3).toLong() * 4 else 0L
        val total = hb.size + b64Len + mb.size
        val c = URL("$base/models/$model:streamGenerateContent?alt=sse").openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"; c.doOutput = true; c.connectTimeout = 20000; c.readTimeout = (readTimeoutOverride.get() ?: (if (GemPlug.overload.active()) 30000 else 90000))
            c.setRequestProperty("Content-Type", "application/json"); c.setRequestProperty("x-goog-api-key", key)
            c.setFixedLengthStreamingMode(total)
            c.outputStream.use { os ->
                os.write(hb)
                if (aud != null) {
                    val step = 3 * 16384
                    var i = 0
                    while (i < aud.size) {
                        val e = minOf(aud.size, i + step)
                        os.write(enc.encode(aud.copyOfRange(i, e)))
                        i = e
                    }
                }
                os.write(mb)
            }
            val code = c.responseCode
            if (code >= 300) {
                val errTxt = c.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
                NetUse.api(total, errTxt)
                throw ApiErr(code, errMsg(code, errTxt))
            }
            val sb = StringBuilder()
            var finish = ""
            var block = ""
            c.inputStream.bufferedReader(Charsets.UTF_8).use { rd ->
                while (true) {
                    val line = rd.readLine() ?: break
                    if (!line.startsWith("data:")) continue
                    val js = line.substring(5).trim()
                    if (js.isEmpty() || js == "[DONE]") continue
                    val root = try { JSONObject(js) } catch (_: Exception) { null }
                    if (root == null) continue
                    root.optJSONObject("error")?.let { er -> throw ApiErr(er.optInt("code", 500), er.optString("message", "stream error")) }   // (v1191) خطأ جاي جوه الـstream
                    val cand = root.optJSONArray("candidates")?.optJSONObject(0)
                    if (cand == null) {
                        val why = root.optJSONObject("promptFeedback")?.optString("blockReason", "") ?: ""
                        if (why.isNotEmpty()) block = "PROMPT_$why"
                        continue
                    }
                    val parts = cand.optJSONObject("content")?.optJSONArray("parts")
                    var added = false
                    if (parts != null) for (k in 0 until parts.length()) {
                        val t = parts.optJSONObject(k)?.optString("text", "") ?: ""
                        if (t.isNotEmpty()) { sb.append(t); added = true }
                    }
                    val fr = cand.optString("finishReason", "")
                    if (fr.isNotEmpty()) finish = fr
                    if (added) {
                        if (first[0] < 0) first[0] = System.currentTimeMillis() - t0
                        try { onText(sb.toString()) } catch (_: Throwable) {}
                    }
                }
            }
            val all = sb.toString()
            NetUse.api(total, all)
            if (looksHtml(all)) throw ApiErr(502, htmlMsg(code, all))
            if (all.isEmpty() && block.isNotEmpty()) return Result("", block)
            return Result(all, finish)
        } finally { try { c.disconnect() } catch (_: Throwable) {} }
    }

    private fun generateOnce(model: String, key: String, prompt: String, wav: ByteArray?,
                 maxTokens: Int, temp: Double, json: Boolean, search: Boolean, think: String): Result {
        val enc = java.util.Base64.getEncoder()
        // (v166) الصوت بيتضغط AAC قبل الرفع (أصغر ~8 مرات)؛ لو فشل الضغط بيتبعت WAV زي الأول
        val pk = if (wav != null) AudioEnc.pack(wav) else null
        val aud: ByteArray? = pk?.bytes
        val head = "{\"contents\":[{\"parts\":[" + (if (pk != null) "{\"inline_data\":{\"mime_type\":\"" + pk.mime + "\",\"data\":\"" else "")
        val mid = if (aud != null) "\"}},"  else ""
        val textPart = "{\"text\":" + JSONObject.quote(prompt) + "}"
        val tail = "]}],\"generationConfig\":{\"maxOutputTokens\":$maxTokens,\"temperature\":$temp" +
            (if (json && !search) ",\"responseMimeType\":\"application/json\"" else "") + think + "},\"safetySettings\":[$SAFETY]" + (if (search) ",\"tools\":[{\"google_search\":{}}]" else "") + "}"
        val hb = head.toByteArray(Charsets.UTF_8)
        val mb = (mid + textPart + tail).toByteArray(Charsets.UTF_8)
        val b64Len = if (aud != null) ((aud.size + 2) / 3).toLong() * 4 else 0L
        val total = hb.size + b64Len + mb.size

        val c = URL("$base/models/$model:generateContent").openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"; c.doOutput = true; c.connectTimeout = 20000; c.readTimeout = (readTimeoutOverride.get() ?: (if (GemPlug.overload.active()) 30000 else 90000))
            c.setRequestProperty("Content-Type", "application/json"); c.setRequestProperty("x-goog-api-key", key)
            c.setFixedLengthStreamingMode(total)
            c.outputStream.use { os ->
                os.write(hb)
                if (aud != null) {
                    val step = 3 * 16384
                    var i = 0
                    while (i < aud.size) {
                        val e = minOf(aud.size, i + step)
                        os.write(enc.encode(aud.copyOfRange(i, e)))
                        i = e
                    }
                }
                os.write(mb)
            }
            val code = c.responseCode
            val stream = if (code < 300) c.inputStream else c.errorStream
            val txt = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            NetUse.api(total, txt)
            if (code >= 300) throw ApiErr(code, errMsg(code, txt))
            if (looksHtml(txt)) throw ApiErr(502, htmlMsg(code, txt))
            val root = try { JSONObject(txt) } catch (e: org.json.JSONException) { throw java.io.IOException("رد جيميناي فاضي أو مكسور — إعادة المحاولة") }   // (v1191)
            val cand = root.optJSONArray("candidates")?.optJSONObject(0)
            if (cand == null) {
                val br = root.optJSONObject("promptFeedback")?.optString("blockReason", "") ?: ""
                return Result("", if (br.isNotEmpty()) "PROMPT_$br" else "")
            }
            val parts = cand.optJSONObject("content")?.optJSONArray("parts")
            val sb = StringBuilder()
            if (parts != null) for (i in 0 until parts.length()) sb.append(parts.optJSONObject(i)?.optString("text", "") ?: "")
            return Result(sb.toString(), cand.optString("finishReason", ""))
        } catch (e: Throwable) { try { c.disconnect() } catch (_: Throwable) {}; throw e }
    }
}

/** (v1065) بيطلّع كل جملة JSON كاملة من رد جيميناي وهو لسه بيوصل (stream): {"subtitles":[{..},{..} — الجملة بتتحسب جاهزة أول ما قوسها يتقفل */
class StreamSubs {
    private var pos = 0
    private var depth = 0
    private var inStr = false
    private var esc = false
    private var objStart = -1
    /** كل الجمل اللي اكتملت لحد دلوقتي بالترتيب */
    val all = ArrayList<JSONObject>()
    /** بيدّيه النص المتجمّع كله؛ بيرجّع عدد الجمل الجديدة اللي اكتملت */
    fun feed(acc: String): Int {
        var found = 0
        var i = pos
        while (i < acc.length) {
            val ch = acc[i]
            if (inStr) {
                if (esc) esc = false else if (ch == '\\') esc = true else if (ch == '"') inStr = false
            } else {
                when (ch) {
                    '"' -> inStr = true
                    '{' -> { depth++; if (depth == 2) objStart = i }
                    '}' -> {
                        if (depth == 2 && objStart >= 0) {
                            try {
                                val o = JSONObject(acc.substring(objStart, i + 1))
                                if (o.has("start") && (o.has("original") || o.has("text"))) { all.add(o); found++ }
                            } catch (_: Exception) {}
                            objStart = -1
                        }
                        if (depth > 0) depth--
                    }
                }
            }
            i++
        }
        pos = i
        return found
    }
}
