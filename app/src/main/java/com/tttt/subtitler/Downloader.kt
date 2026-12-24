package com.tttt.subtitler

import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer

/**
 * (v134) تحميل الفيديوهات اللي جاية من النت:
 *  - لينك مباشر (mp4 …) → تنزيل عادي
 *  - يوتيوب/مواقع بصورة + صوت منفصلين → تنزيل الاتنين ودمجهم في mp4 (MediaMuxer)
 *  - HLS (m3u8) غير مشفّر بمقاطع TS → ضم المقاطع في ملف .ts
 * كله بيشتغل على خيط خلفي (استدعيه من Thread).
 */
object Downloader {
    /** (v137) تحكم في التحميل: إيقاف مؤقت / إلغاء (ext = إلغاء جاي من مهمة المهام) */
    class Ctl {
        @Volatile var paused = false
        /** (v819) الاتصالات الجارية دلوقتي — الإلغاء بيقطعها فورًا بدل ما يستنى readTimeout (30 ث) */
        val live = java.util.concurrent.CopyOnWriteArraySet<HttpURLConnection>()
        @Volatile var cancelled = false
            set(v) { field = v; if (v) kill() }
        @Volatile var ext: () -> Boolean = { false }
        fun kill() { for (c in live) { try { c.disconnect() } catch (_: Throwable) {} } }
        fun stop(): Boolean = cancelled || ext()
    }
    class Job(val name: String, val url: String, val audio: String?, val hls: Boolean, val targetH: Int, val headers: Map<String, String>, val audioOnly: Boolean = false, val ctl: Ctl = Ctl()) {
        /** (v2227) رقم فيديو يوتيوب: لو موجود بنجيب الروابط من NewPipeExtractor */
        @Volatile var ytId: String = ""
        /** (v2228) صوت بس: حوّله MP3 بعد التحميل */
        @Volatile var mp3: Boolean = false
    }
    /** (v1935) محرك التحميل اتشال. */
    class Variant(val h: Int, val bw: Long, val url: String, val avg: Long = 0L)
    fun variants(url: String, headers: Map<String, String>): List<Variant> = emptyList()
    fun variantBytes(vs: List<Variant>, headers: Map<String, String>): List<Long> = emptyList()
    fun variantLabel(v: Variant, bytes: Long): String = ""
    fun sizeOf(url: String, headers: Map<String, String>): Long = -1L
    /** (v1941) التحميل بقى عن طريق مدير تحميل Clint (JoyDl) — بيتابع التقدم لحد ما يخلص أو يفشل */
    fun run(ctx: Context, job: Job, onPct: (String, Int) -> Unit): Pair<Boolean, String> {
        lastOut.set(null)
        return try {
            val app = ctx.applicationContext
            val np = if (job.ytId.length == 11 && !job.hls) YtNp.dlStreams(job.ytId, job.targetH, job.audioOnly) else null
            var r = if (np == null) JoyDl.run(app, job, onPct)
                    else JoyDl.run(app, Job(job.name, np.first, np.second, false, job.targetH, job.headers, job.audioOnly, job.ctl).also { it.mp3 = job.mp3 }, onPct)
            if (np != null && !r.ok && !job.ctl.stop() && r.msg.contains("403")) r = JoyDl.run(app, job, onPct)   // الرابط اترفض: المحرك القديم
            if (r.ok && r.uri != null) lastOut.set(Pair(r.uri, r.mime))
            r.ok to r.msg
        } catch (t: Throwable) { LogStore.err("Downloader.run", t); false to ("فشل: " + (t.message ?: t.javaClass.simpleName)) }
    }

    /** دمج ملف صورة وملف صوت (mp4 / m4a) في mp4 واحد */
    private fun mux(v: File, a: File, out: File) {
        val muxer = MediaMuxer(out.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        val exs = ArrayList<MediaExtractor>()
        try {
            val map = ArrayList<Pair<MediaExtractor, Int>>()
            for (f in listOf(v, a)) {
                val ex = MediaExtractor(); ex.setDataSource(f.absolutePath); exs.add(ex)
                for (i in 0 until ex.trackCount) {
                    val fmt = ex.getTrackFormat(i); val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                    val want = if (f === v) mime.startsWith("video/") else mime.startsWith("audio/")
                    if (!want) continue
                    ex.selectTrack(i); map.add(Pair(ex, muxer.addTrack(fmt))); break
                }
            }
            muxer.start()
            val buf = ByteBuffer.allocate(4 * 1024 * 1024); val info = MediaCodec.BufferInfo()
            for ((ex, ti) in map) {
                while (true) {
                    buf.clear(); val n = ex.readSampleData(buf, 0); if (n < 0) break
                    val flags = if ((ex.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0
                    info.set(0, n, ex.sampleTime, flags)
                    muxer.writeSampleData(ti, buf, info); ex.advance()
                }
            }
            muxer.stop()
        } finally {
            try { muxer.release() } catch (_: Throwable) {}
            for (e in exs) try { e.release() } catch (_: Throwable) {}
        }
    }






    /** ينقل الملف لمجلد التنزيلات (MediaStore على أندرويد 10+) وبيرجّع المسار/الوصف */
    /** (v472) آخر ملف اتحفظ على الخيط ده (uri + mime) — صفحة المهام بتفتحه بدوسة بعد ما التحميل يخلص */
    private val lastOut = ThreadLocal<Pair<android.net.Uri, String>?>()
    fun peekLastOut(): Pair<android.net.Uri, String>? = lastOut.get()
    fun takeLastOut(): Pair<android.net.Uri, String>? { val x = lastOut.get(); lastOut.set(null); return x }
    /** (v1912) حفظ ملف جاهز في التنزيلات (blob المتصفح) */
    fun publishFile(ctx: Context, f: File, display: String, mime: String): String = publish(ctx, f, safeName(display), mime)

    private fun publish(ctx: Context, f: File, display: String, mime: String): String {
        lastOut.set(null)
        if (Build.VERSION.SDK_INT >= 29) {
            val cv = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, display); put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Subtitler")
            }
            val uri = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv) ?: throw java.io.IOException("ما قدرتش أكتب في التنزيلات")
            ctx.contentResolver.openOutputStream(uri)?.use { os -> f.inputStream().use { it.copyTo(os) } }
            f.delete()
            lastOut.set(Pair(uri, mime)); NetLedger.fileRef(uri.toString(), mime)
            return "Download/Subtitler/$display"
        }
        val dir = ctx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: ctx.filesDir
        val dst = File(dir, display); f.copyTo(dst, true); f.delete()
        lastOut.set(Pair(android.net.Uri.fromFile(dst), mime)); NetLedger.fileRef(dst.absolutePath, mime)
        return dst.absolutePath
    }

    private fun safeName(s: String): String = s.replace(Regex("[\\\\/:*?\"<>|\\n\\r]"), " ").trim().take(80).ifBlank { "video" }


}
