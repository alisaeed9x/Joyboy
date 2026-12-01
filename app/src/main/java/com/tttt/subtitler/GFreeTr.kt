package com.tttt.subtitler

import org.json.JSONArray
import java.io.IOException

/**
 * (v1532) ترجمة جوجل المجانية (بدون مفتاح): خطوة الترجمة للمحركات اللي بتفرّغ بس (على الجهاز).
 * مشتركة ومحايدة: مابتعرفش اسم أي محرك. بتترجم قايمة نصوص وترجّع قايمة بنفس الترتيب (null = الجملة فشلت).
 * ما اتجرّبش على جهاز.
 */
object GFreeTr {
    private fun nap(ms: Long) { try { Thread.sleep(ms) } catch (_: InterruptedException) {} }

    private fun call(texts: List<String>, tl: String, sl: String): List<String>? {
        val body = "client=gtx&sl=" + sl + "&tl=" + tl + "&dt=t&q=" + java.net.URLEncoder.encode(texts.joinToString("\n"), "UTF-8")
        var last: Exception? = null
        for (t in 1..4) {
            try {
                val c = java.net.URL("https://translate.googleapis.com/translate_a/single").openConnection() as java.net.HttpURLConnection
                c.requestMethod = "POST"; c.doOutput = true; c.connectTimeout = 15000; c.readTimeout = 25000
                c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36")
                c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                val code = c.responseCode
                if (code == 429 || code >= 500) { c.disconnect(); nap(3000L * t); continue }
                if (code != 200) { c.disconnect(); throw IOException("HTTP $code") }
                val txt = c.inputStream.use { String(it.readBytes(), Charsets.UTF_8) }; c.disconnect()
                try { NetUse.api(body.length.toLong() + 200, txt) } catch (_: Throwable) {}
                val segs = JSONArray(txt).optJSONArray(0) ?: return null
                val sb = StringBuilder()
                for (k in 0 until segs.length()) sb.append(segs.optJSONArray(k)?.optString(0, "") ?: "")
                val parts = sb.toString().split("\n")
                return if (parts.size == texts.size) parts.map { it.trim() } else null
            } catch (e: Exception) { last = e; nap(1500L * t) }
        }
        if (last != null) throw last
        return null
    }

    /** يترجم [texts] لـ [tl] (افتراضي العربية). عند عدم تطابق عدد الأسطر بيرجع لجملة جملة. يرمي IOException لو الشبكة واقفة */
    fun translate(texts: List<String>, tl: String = "ar", sl: String = "auto", stop: () -> Boolean = { false }): List<String?> {
        val out = arrayOfNulls<String>(texts.size)
        val clean = texts.map { it.replace(Regex("\\s*\n\\s*"), " ").trim() }
        var i = 0
        while (i < texts.size) {
            if (stop()) break
            val end = minOf(i + 25, texts.size)
            val idx = (i until end).filter { clean[it].isNotEmpty() }
            if (idx.isNotEmpty()) {
                val src = idx.map { clean[it] }
                val r = call(src, tl, sl)
                if (r != null) { for ((q, k) in idx.withIndex()) out[k] = r[q].ifBlank { null } }
                else for ((q, k) in idx.withIndex()) { if (stop()) break; out[k] = call(listOf(src[q]), tl, sl)?.firstOrNull()?.ifBlank { null } }
            }
            i = end
        }
        return out.toList()
    }
}
