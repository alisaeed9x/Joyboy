package com.tttt.subtitler

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.provider.OpenableColumns
import java.util.Locale

/** (v1616) 🎬 معلومات الفيديو: مقاس/ترميز/حجم/مسارات صوت وترجمة — قراءة بس، من غير أي تعديل على الملف.
 *  المنسّقات النقية (fmtSize/fmtRate/fmtClock) بتتختبر على JVM في vidinfotest. ما اتجرّبش على جهاز. */
object VidInfo {
    data class Row(val label: String, val value: String)

    fun fmtSize(bytes: Long): String = when {
        bytes < 0 -> "؟"
        bytes < 1024 -> "$bytes بايت"
        bytes < 1024 * 1024 -> "%.1f كيلو".format(Locale.US, bytes / 1024.0)
        bytes < 1024L * 1024 * 1024 -> "%.1f ميجا".format(Locale.US, bytes / 1048576.0)
        else -> "%.2f جيجا".format(Locale.US, bytes / 1073741824.0)
    }

    fun fmtRate(bps: Long): String = when {
        bps <= 0 -> "؟"
        bps < 1_000_000 -> "${bps / 1000} كيلوبت/ث"
        else -> "%.1f ميجابت/ث".format(Locale.US, bps / 1_000_000.0)
    }

    fun fmtClock(ms: Long): String {
        val s = ms / 1000
        return if (s >= 3600) "%d:%02d:%02d".format(Locale.US, s / 3600, (s % 3600) / 60, s % 60) else "%d:%02d".format(Locale.US, s / 60, s % 60)
    }

    private fun codecName(mime: String?): String = when (mime) {
        "video/avc" -> "H.264/AVC"; "video/hevc" -> "H.265/HEVC"; "video/av01" -> "AV1"; "video/x-vnd.on2.vp9" -> "VP9"; "video/x-vnd.on2.vp8" -> "VP8"; "video/mp4v-es" -> "MPEG-4"; "video/3gpp" -> "H.263"
        "audio/mp4a-latm" -> "AAC"; "audio/mpeg" -> "MP3"; "audio/opus" -> "Opus"; "audio/vorbis" -> "Vorbis"; "audio/flac" -> "FLAC"; "audio/ac3" -> "AC-3"; "audio/eac3" -> "E-AC-3"; "audio/truehd" -> "TrueHD"; "audio/raw" -> "PCM"
        else -> mime?.substringAfter('/') ?: "؟"
    }

    /** حجم الملف: من نظام الملفات للمحلي، ومن مزوّد المحتوى لـcontent:// */
    fun sizeOf(ctx: Context, u: Uri): Long {
        try {
            if (u.scheme == "file") { val f = java.io.File(u.path ?: return -1); if (f.isFile) return f.length() }
            ctx.contentResolver.query(u, null, null, null, null)?.use { c ->
                val i = c.getColumnIndex(OpenableColumns.SIZE)
                if (i >= 0 && c.moveToFirst()) return c.getLong(i)
            }
        } catch (_: Throwable) {}
        return -1
    }

    /** تجميع كل الصفوف — بيرمي لو مفيش مسارات. خيط خلفية فقط. */
    fun gather(ctx: Context, u: Uri, title: String): List<Row> {
        val out = ArrayList<Row>()
        if (title.isNotBlank()) out.add(Row("الاسم", title))
        val sz = sizeOf(ctx, u)
        if (sz >= 0) out.add(Row("حجم الملف", fmtSize(sz)))
        val ex = MediaExtractor()
        try {
            ex.setDataSource(ctx, u, null)
            var vSeen = false
            for (i in 0 until ex.trackCount) {
                val f = ex.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
                when {
                    mime.startsWith("video/") && !vSeen -> {
                        vSeen = true
                        val w = try { f.getInteger(MediaFormat.KEY_WIDTH) } catch (_: Throwable) { 0 }
                        val h = try { f.getInteger(MediaFormat.KEY_HEIGHT) } catch (_: Throwable) { 0 }
                        if (w > 0 && h > 0) out.add(Row("المقاس", "$w × $h"))
                        out.add(Row("ترميز الفيديو", codecName(mime)))
                        try { out.add(Row("معدل البت", fmtRate(f.getInteger(MediaFormat.KEY_BIT_RATE).toLong()))) } catch (_: Throwable) {}
                        try { val fps = f.getInteger(MediaFormat.KEY_FRAME_RATE); if (fps in 1..240) out.add(Row("الإطارات/ث", "$fps")) } catch (_: Throwable) {}
                        try { val d = f.getLong(MediaFormat.KEY_DURATION); if (d > 0) out.add(Row("المدة", fmtClock(d / 1000))) } catch (_: Throwable) {}
                    }
                    mime.startsWith("audio/") -> {
                        val ch = try { f.getInteger(MediaFormat.KEY_CHANNEL_COUNT) } catch (_: Throwable) { 0 }
                        val sr = try { f.getInteger(MediaFormat.KEY_SAMPLE_RATE) } catch (_: Throwable) { 0 }
                        val lang = try { f.getString(MediaFormat.KEY_LANGUAGE)?.takeIf { it.isNotBlank() && it != "und" } } catch (_: Throwable) { null }
                        out.add(Row("صوت " + (out.count { it.label.startsWith("صوت ") } + 1), codecName(mime) + (if (sr > 0) " · " + sr / 1000 + "kHz" else "") + (if (ch > 0) " · " + ch + "ch" else "") + (if (lang != null) " · " + lang else "")))
                    }
                    mime.startsWith("text/") || mime.contains("subtitle") -> {
                        val lang = try { f.getString(MediaFormat.KEY_LANGUAGE)?.takeIf { it.isNotBlank() && it != "und" } } catch (_: Throwable) { null }
                        out.add(Row("ترجمة مدمجة " + (out.count { it.label.startsWith("ترجمة مدمجة") } + 1), codecName(mime) + (if (lang != null) " · " + lang else "")))
                    }
                }
            }
        } finally { try { ex.release() } catch (_: Throwable) {} }
        if (out.isEmpty()) throw java.io.IOException("ماقدرتش أقرا معلومات الملف")
        return out
    }
}
