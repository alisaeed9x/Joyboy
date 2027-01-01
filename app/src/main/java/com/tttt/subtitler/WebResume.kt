package com.tttt.subtitler

import java.net.HttpURLConnection
import java.net.URL

/**
 * (v2091) كمّل المشاهدة من النت: بصمة الفيديو (الحجم / الطول) + مطابقة لينك جديد بيها.
 * لو لينك الفيديو القديم مات، التطبيق يصطاد من صفحة الفيديو في الخلفية ويختار اللينك اللي بنفس الحجم (MP4) أو نفس الطول (HLS).
 */
object WebResume {
    class Probe(val url: String, val size: Long, val durMs: Long)

    private fun open(u: String, hdr: Map<String, String>, range: Boolean): HttpURLConnection {
        val c = URL(u).openConnection() as HttpURLConnection
        c.connectTimeout = 8000; c.readTimeout = 8000; c.instanceFollowRedirects = true
        for ((k, v) in hdr) if (v.isNotEmpty()) c.setRequestProperty(k, v)
        if (range) c.setRequestProperty("Range", "bytes=0-0")
        return c
    }

    fun isHls(u: String): Boolean = u.substringBefore('?').substringBefore('#').lowercase().endsWith(".m3u8")

    /** حجم الملف بالبايت (Range 0-0 ثم Content-Range) أو -1 لو السيرفر مارضيش يقول */
    fun sizeOf(u: String, hdr: Map<String, String>): Long {
        var c: HttpURLConnection? = null
        return try {
            val cc = open(u, hdr, true); c = cc
            val code = cc.responseCode
            val cr = cc.getHeaderField("Content-Range")
            if (cr != null && cr.contains('/')) (cr.substringAfterLast('/').trim().toLongOrNull() ?: -1L)
            else if (code == 200) cc.contentLengthLong else -1L
        } catch (_: Throwable) { -1L } finally { try { c?.disconnect() } catch (_: Throwable) {} }
    }

    /** طول فيديو HLS (مجموع EXTINF) — بيدخل على أول جودة لو الرابط master. -1 لو بث مباشر أو مش مفهوم */
    fun hlsDurMs(u: String, hdr: Map<String, String>, depth: Int = 0): Long {
        var c: HttpURLConnection? = null
        return try {
            val cc = open(u, hdr, false); c = cc
            if (cc.responseCode !in 200..299) return -1L
            val txt = cc.inputStream.use { s ->
                val b = ByteArray(1_500_000); var n = 0
                while (n < b.size) { val r = s.read(b, n, b.size - n); if (r < 0) break; n += r }
                String(b, 0, n, Charsets.UTF_8)
            }
            if (!txt.startsWith("#EXTM3U")) return -1L
            if (txt.contains("#EXT-X-STREAM-INF")) {
                if (depth >= 1) return -1L
                val lines = txt.lines()
                val i = lines.indexOfFirst { it.startsWith("#EXT-X-STREAM-INF") }
                val sub = lines.drop(i + 1).firstOrNull { it.isNotBlank() && !it.startsWith("#") } ?: return -1L
                return hlsDurMs(URL(URL(u), sub.trim()).toString(), hdr, depth + 1)
            }
            if (!txt.contains("#EXT-X-ENDLIST")) return -1L
            var sum = 0.0
            for (l in txt.lineSequence()) if (l.startsWith("#EXTINF:")) sum += l.substring(8).substringBefore(',').trim().toDoubleOrNull() ?: 0.0
            (sum * 1000).toLong()
        } catch (_: Throwable) { -1L } finally { try { c?.disconnect() } catch (_: Throwable) {} }
    }

    fun probe(u: String, hdr: Map<String, String>): Probe =
        if (isHls(u)) Probe(u, -1L, hlsDurMs(u, hdr)) else Probe(u, sizeOf(u, hdr), -1L)

    /** نفس الفيديو؟ الطول الأول (±2ث أو 1%)، وإلا الحجم (±0.2%) */
    fun same(p: Probe, oldSize: Long, oldDurMs: Long): Boolean {
        if (p.durMs > 0 && oldDurMs > 0) return Math.abs(p.durMs - oldDurMs) <= maxOf(2000L, oldDurMs / 100)
        if (p.size > 0 && oldSize > 0) return Math.abs(p.size - oldSize) <= maxOf(1024L, oldSize / 500)
        return false
    }
}

// (v2093) سطر تعليق بس — عشان البيلد يتشغّل بعد فشل تحميل المكتبات (v2091)
