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
    class Job(val name: String, val url: String, val audio: String?, val hls: Boolean, val targetH: Int, val headers: Map<String, String>, val audioOnly: Boolean = false, val ctl: Ctl = Ctl())
    /** (v1935) محرك التحميل اتشال. */
    class Variant(val h: Int, val bw: Long, val url: String, val avg: Long = 0L)
    fun variants(url: String, headers: Map<String, String>): List<Variant> = emptyList()
    fun variantBytes(vs: List<Variant>, headers: Map<String, String>): List<Long> = emptyList()
    fun variantLabel(v: Variant, bytes: Long): String = ""
    fun sizeOf(url: String, headers: Map<String, String>): Long = -1L
    fun run(ctx: Context, job: Job, onPct: (String, Int) -> Unit): Pair<Boolean, String> = false to "التحميل اتشال من التطبيق"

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

    /** استخراج مسار الصوت من أي ملف (mp4 / m4a / ts / webm) لملف صوت لوحده */
    private fun extractAudio(src: File, out: File, outFmt: Int) {
        val ex = MediaExtractor()
        try {
            ex.setDataSource(src.absolutePath)
            var ti = -1; var fmt: MediaFormat? = null
            for (i in 0 until ex.trackCount) {
                val f = ex.getTrackFormat(i)
                if ((f.getString(MediaFormat.KEY_MIME) ?: "").startsWith("audio/")) { ti = i; fmt = f; break }
            }
            if (ti < 0 || fmt == null) throw java.io.IOException("مفيش مسار صوت في الفيديو ده")
            ex.selectTrack(ti)
            val muxer = MediaMuxer(out.absolutePath, outFmt)
            try {
                val mt = muxer.addTrack(fmt); muxer.start()
                val buf = ByteBuffer.allocate(1024 * 1024); val info = MediaCodec.BufferInfo()
                while (true) {
                    buf.clear(); val n = ex.readSampleData(buf, 0); if (n < 0) break
                    info.set(0, n, ex.sampleTime, MediaCodec.BUFFER_FLAG_KEY_FRAME)
                    muxer.writeSampleData(mt, buf, info); ex.advance()
                }
                muxer.stop()
            } finally { try { muxer.release() } catch (_: Throwable) {} }
        } finally { try { ex.release() } catch (_: Throwable) {} }
    }

    /** (v1607) قص فيديو من غير إعادة ترميز (نفس الجودة، سريع): نسخ العينات بين وقتين. البداية بتتثبّت على أقرب إطار مفتاحي قبلها. بيرجّع (نجح؟، رسالة/مسار) */
    fun trimPublic(ctx: Context, src: String, base: String, startMs: Long, endMs: Long): Pair<Boolean, String> {
        val tmpDir = File(File(ctx.cacheDir, "dl"), "tr" + java.util.UUID.randomUUID().toString().take(8)); tmpDir.mkdirs()
        try {
            val raw = File(tmpDir, "in.bin")
            if (src.startsWith("/")) File(src).inputStream().use { i -> raw.outputStream().use { o -> i.copyTo(o) } }
            else ctx.contentResolver.openInputStream(android.net.Uri.parse(src))?.use { i -> raw.outputStream().use { o -> i.copyTo(o) } } ?: throw java.io.IOException("مش قادر أفتح الفيديو")
            val out = File(tmpDir, "out.mp4")
            trimFile(raw, out, startMs * 1000L, endMs * 1000L)
            return Pair(true, publish(ctx, out, safeName(base) + ".mp4", "video/mp4"))
        } catch (e: Throwable) { LogStore.err("Dl:trim", e); return Pair(false, (e.message ?: "فشل القص").take(120)) }
        finally { try { tmpDir.deleteRecursively() } catch (_: Throwable) {} }
    }

    /** نسخ مساري الفيديو والصوت بين startUs وendUs من غير إعادة ترميز. الـ pts بتتصفّر من أول عينة */
    private fun trimFile(src: File, dst: File, startUs: Long, endUs: Long) {
        if (endUs - startUs < 200_000L) throw java.io.IOException("المقطع قصير أوي")
        val ex = MediaExtractor()
        try {
            ex.setDataSource(src.absolutePath)
            val sel = ArrayList<Int>()
            var hasVideo = false
            for (i in 0 until ex.trackCount) {
                val mime = ex.getTrackFormat(i).getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("video/")) { sel.add(i); hasVideo = true } else if (mime.startsWith("audio/")) sel.add(i)
            }
            if (!hasVideo) throw java.io.IOException("مفيش مسار فيديو في الملف ده")
            val muxer = MediaMuxer(dst.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val map = HashMap<Int, Int>()
            try {
                for (i in sel) { map[i] = muxer.addTrack(ex.getTrackFormat(i)); ex.selectTrack(i) }
                muxer.start()
                ex.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
                val buf = ByteBuffer.allocate(2 * 1024 * 1024); val info = MediaCodec.BufferInfo()
                val done = HashSet<Int>(); var pts0 = -1L
                while (done.size < sel.size) {
                    buf.clear(); val n = ex.readSampleData(buf, 0)
                    val ti = ex.sampleTrackIndex
                    if (n < 0 || ti < 0) { for (i in sel) done.add(i); break }
                    if (ti in done) { ex.advance(); continue }
                    val pts = ex.sampleTime
                    if (pts > endUs) { done.add(ti); ex.advance(); continue }
                    if (pts0 < 0) pts0 = pts
                    info.set(buf.position(), n, (pts - pts0).coerceAtLeast(0L), ex.sampleFlags)
                    map[ti]?.let { muxer.writeSampleData(it, buf, info) }
                    ex.advance()
                }
                muxer.stop()
            } finally { try { muxer.release() } catch (_: Throwable) {} }
            if (dst.length() < 10_000L) throw java.io.IOException("الناتج فاضي — جرّب وقتين مختلفين")
        } finally { try { ex.release() } catch (_: Throwable) {} }
    }

    /** (v1606) استخراج صوت فيديو من المكتبة (مسار ملف أو content uri) — M4A في التنزيلات/Subtitler. استدعيه من خيط خلفي */
    fun extractAudioPublic(ctx: Context, src: String, base: String): Pair<Boolean, String> {
        val tmpDir = File(File(ctx.cacheDir, "dl"), "ax" + java.util.UUID.randomUUID().toString().take(8)); tmpDir.mkdirs()
        try {
            val raw = File(tmpDir, "in.bin")
            if (src.startsWith("/")) File(src).inputStream().use { i -> raw.outputStream().use { o -> i.copyTo(o) } }
            else ctx.contentResolver.openInputStream(android.net.Uri.parse(src))?.use { i -> raw.outputStream().use { o -> i.copyTo(o) } } ?: throw java.io.IOException("مش قادر أفتح الفيديو")
            return finishAudio(ctx, raw, safeName(base), tmpDir)
        } catch (e: Throwable) { LogStore.err("Dl:extractPublic", e); return Pair(false, (e.message ?: "فشل الاستخراج").take(120)) }
        finally { try { tmpDir.deleteRecursively() } catch (_: Throwable) {} }
    }

    /** صوت فقط: M4A (AAC) — ولو الصيغة opus/vorbis بيطلع .webm صوت */
    private fun finishAudio(ctx: Context, raw: File, base: String, tmpDir: File): Pair<Boolean, String> {
        val o1 = File(tmpDir, "o.m4a")
        try { extractAudio(raw, o1, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4); raw.delete(); return Pair(true, publish(ctx, o1, "$base.m4a", "audio/mp4")) }
        catch (_: Throwable) { try { o1.delete() } catch (_: Throwable) {} }
        val o2 = File(tmpDir, "o.webm")
        try { extractAudio(raw, o2, MediaMuxer.OutputFormat.MUXER_OUTPUT_WEBM); raw.delete(); return Pair(true, publish(ctx, o2, "$base.webm", "audio/webm")) }
        catch (_: Throwable) { try { o2.delete() } catch (_: Throwable) {} }
        try { raw.delete() } catch (_: Throwable) {}
        return Pair(false, "ما قدرتش أستخرج الصوت من الصيغة دي")
    }

    /** ينقل الملف لمجلد التنزيلات (MediaStore على أندرويد 10+) وبيرجّع المسار/الوصف */
    /** (v472) آخر ملف اتحفظ على الخيط ده (uri + mime) — صفحة المهام بتفتحه بدوسة بعد ما التحميل يخلص */
    private val lastOut = ThreadLocal<Pair<android.net.Uri, String>?>()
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
