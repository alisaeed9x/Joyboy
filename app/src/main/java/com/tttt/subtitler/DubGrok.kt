package com.tttt.subtitler

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * (v2172) مزوّد ترجمة الدبلجة Grok بتاع xAI — بديل جيميناي (خطة الدبلجة القسم ٣.٢).
 * ملحوظة: «جروك» اللي في قايمة محركات التطبيق هو Groq — خدمة تانية بمفتاح تاني.
 * لو فشل: الجمل اللي ليها ترجمة عربي من المشغّل بتفضل بيها، واللوج بيقول كده. ما اتجرّبش بمفتاح حقيقي.
 */
class XaiDubTrans : DubTransPlugin {
    override val id: String = ID
    override val label: String = NAME
    override val caps = DubCaps(languages = listOf("ar"), offline = false, streaming = false, overlap = true, ramMb = 0)

    override fun translate(segs: List<DubSeg>, target: String, report: (String) -> Unit): Boolean {
        val todo = segs.filter { it.sourceText.isNotBlank() }
        if (todo.isEmpty()) return true
        val key = DubSet.xaiKey()
        if (key.isBlank()) { report("$NAME: مفيش مفتاح — ضيفه من إعدادات الدبلجة"); return false }
        val tashk = DubSet.tashkeel() == DubSet.TASHK_CLOUD
        var ok = 0
        for (batch in todo.chunked(16)) {
            try {
                val got = request(key, batch, tashk)
                for ((i, s) in batch.withIndex()) {
                    val t = got[i]?.trim().orEmpty()
                    if (t.isEmpty()) continue
                    s.translatedText = t.filterNot { it in '\u064B'..'\u0652' }
                    s.diacritizedText = if (tashk) t else null
                    s.status = DubSegStatus.TRANSLATED
                    ok++
                }
            } catch (e: Throwable) {
                report("⚠ " + NAME + ": " + (e.message ?: e.javaClass.simpleName).take(160))
                break
            }
        }
        for (s in todo) if (s.translatedText.isNullOrBlank()) { s.status = DubSegStatus.FAILED; s.error = "الترجمة فشلت" }
        report("🌐 " + NAME + ": " + ok + "/" + todo.size)
        return ok > 0
    }

    private fun request(key: String, batch: List<DubSeg>, tashk: Boolean): Map<Int, String> {
        val style = if (DubSet.style() == "مصري") "Egyptian Arabic dialect" else "natural Modern Standard Arabic"
        val sys = "You translate subtitle lines for voice dubbing into " + style + ". Keep meaning, names and numbers. " +
            "Keep each line short enough to be spoken in its time window (seconds given). No explanations. " +
            (if (tashk) "Write every Arabic word with FULL tashkeel. " else "") +
            "Reply with JSON only: {\"lines\":[{\"i\":0,\"t\":\"...\"}]} with one entry per input line, same i."
        val input = JSONArray()
        for ((i, s) in batch.withIndex()) {
            input.put(JSONObject().put("i", i).put("seconds", (s.endMs - s.startMs) / 1000.0).put("speaker", s.speakerId ?: "").put("text", s.sourceText))
        }
        val body = JSONObject()
            .put("model", DubSet.xaiModel())
            .put("messages", JSONArray()
                .put(JSONObject().put("role", "system").put("content", sys))
                .put(JSONObject().put("role", "user").put("content", input.toString())))
            .put("response_format", JSONObject().put("type", "json_object"))
        var lastErr = "فشل الطلب"
        for (attempt in 0..2) {
            val c = URL(URL_CHAT).openConnection() as HttpURLConnection
            try {
                c.requestMethod = "POST"
                c.connectTimeout = 30_000
                c.readTimeout = 180_000
                c.doOutput = true
                c.setRequestProperty("Authorization", "Bearer $key")
                c.setRequestProperty("Content-Type", "application/json")
                c.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                val code = c.responseCode
                val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (code in 200..299) return parse(text)
                if (code == 401 || code == 403) throw IllegalStateException("المفتاح مرفوض (كود $code)")
                if (code != 429 && code < 500) throw IllegalStateException("الطلب اترفض (كود $code) — راجع اسم الموديل: " + text.take(100))
                lastErr = "ضغط على الخدمة (كود $code)"
            } finally { c.disconnect() }
            if (attempt < 2) Thread.sleep(2000L * (attempt + 1))
        }
        throw IllegalStateException(lastErr)
    }

    private fun parse(resp: String): Map<Int, String> {
        var content = JSONObject(resp).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content").trim()
        val a = content.indexOf('{')
        val b = content.lastIndexOf('}')
        if (a >= 0 && b > a) content = content.substring(a, b + 1)
        val arr = JSONObject(content).getJSONArray("lines")
        val out = HashMap<Int, String>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            out[o.getInt("i")] = o.optString("t")
        }
        return out
    }

    companion object {
        const val ID = "xai"
        const val NAME = "Grok (xAI)"
        const val MODEL = "grok-4.7"
        private const val URL_CHAT = "https://api.x.ai/v1/chat/completions"
    }
}
