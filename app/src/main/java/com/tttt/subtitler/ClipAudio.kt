package com.tttt.subtitler

import android.media.MediaExtractor
import android.net.Uri
import java.io.File

/** (v1618) 🎧 حفظ صوت جملة من الفيديو كملف WAV (16k mono، بنفس خط فك الترميز المستخدم في المحرك):
 *  بيفك الصوت من بداية الجملة لنهايتها ويكتب الملف في التنزيلات/Subtitler/Clips — من غير أي مكتبة جديدة. */
object ClipAudio {
    /** حدود المقطع بعد التقصير: نوسّع 250ms قبل/بعد، نقصّ على [0,dur]، ونرفض المقاطع الأقصر من 400ms أو الأطول من 60ث (بيتقلّوا للحد). */
    fun clamp(startMs: Long, endMs: Long, durMs: Long): Pair<Long, Long>? {
        var s = (startMs - 250L).coerceIn(0L, if (durMs > 0) durMs else Long.MAX_VALUE)
        var e = (endMs + 250L).coerceIn(0L, if (durMs > 0) durMs else Long.MAX_VALUE)
        if (e - s > 60_000L) e = s + 60_000L   // سقف أمان: دقيقة كاملة كحد أقصى للمقطع الواحد
        if (e - s < 400L) return null
        return s to e
    }

    fun fileName(title: String, startMs: Long): String {
        val t = title.replace(Regex("[^A-Za-z0-9ء-ي]"), "").take(12)
        return "clip" + (if (t.isEmpty()) "" else "_" + t) + "_" + PlayerLogic.clock(startMs).replace(":", "-") + ".wav"
    }

    /** يفك صوت [startMs,endMs] من uri ويكتبه WAV في out. بيرجع رسالة الخطأ أو null عند النجاح. */
    fun clip(act: android.app.Activity, uri: Uri, startMs: Long, endMs: Long, out: File): String? {
        val ex = MediaExtractor()
        return try {
            ex.setDataSource(act, uri, null)
            val t = Tracks.pick(ex, 1) { }
            val fmt = ex.getTrackFormat(t)
            ex.selectTrack(t)
            val sink = PcmSink(((endMs - startMs) / 1000.0) + 1.0)
            Decoder.decode(ex, fmt, startMs * 1000L, endMs * 1000L, sink)
            val chunk = sink.finish(startMs / 1000.0)
            if (chunk.bytes.size < 100) "الصوت المستخرج فاضي" else {
                out.parentFile?.mkdirs()
                out.writeBytes(chunk.bytes)
                null
            }
        } catch (e: Throwable) { e.message ?: e.javaClass.simpleName } finally { try { ex.release() } catch (_: Throwable) {} }
    }
}
