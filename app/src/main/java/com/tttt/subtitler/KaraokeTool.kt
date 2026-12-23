package com.tttt.subtitler

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder

object SepLib { fun ensure(): Boolean = SvLib.ensure(); @JvmStatic external fun nLoad(libDir: String, model: String, threads: Int): Long; @JvmStatic external fun nFree(h: Long); @JvmStatic external fun nStems(h: Long): Int; @JvmStatic external fun nRate(h: Long): Int; @JvmStatic external fun nRun(h: Long, pcm: FloatArray, rate: Int): FloatArray? }

/** (v1599 — أداة ١ من التلاتة المعتمدة) 🎤 كاريوكي: فصل صوت المطرب عن الموسيقى بموديل UVR-MDX-NET-KARA (٢٨.٣ ميجا، MIT — بنسب لـ UVR وفريقه).
 *  بيفك الصوت ستيريو ٤٤.١k ويشغّل الموديل مرة واحدة على الملف كله (حد أقصى ١٢ دقيقة — المعالجة في الرام على الجهاز)
 *  ويحفظ WAV «كاريوكي» (الموسيقى بس) + WAV «صوت بس» في كاش التطبيق، والمشغّل بيشغّلهم متزامنين زي فصل الكلام.
 *  بيحتاج «مكتبات التشغيل» (نفس libonnxruntime/sherpa بتاعة سينس فويس — مفيش تنزيل مكتبات إضافي). ما اتجرّبش على جهاز. */
object KaraokeTool {
    const val KARA_ID = "tool-kara"
    const val MODEL_FILE = "UVR_MDXNET_KARA.onnx"
    const val MODEL_URL = "https://github.com/k2-fsa/sherpa-onnx/releases/download/source-separation-models/UVR_MDXNET_KARA.onnx"
    const val RATE = 44100
    private const val MAX_SEC = 12 * 60

    @Volatile private var hSep = 0L
    @Volatile var busy = false
        private set
    @Volatile private var cancel = false
    fun cancel() { cancel = true }

    private fun modelDir(): File? = try { ModelDl.byId(KARA_ID)?.let { ModelDl.ready(it) } } catch (_: Throwable) { null }
    fun has(): Boolean {
        val f = modelDir()?.let { File(it, MODEL_FILE) } ?: return false
        return f.isFile && f.length() > 29_000_000L
    }
    fun libsReady(): Boolean = try { SensePlug.libsDir() != null } catch (_: Throwable) { false }
    fun lastErr(): String = try { SvLib.nLastErr() } catch (_: Throwable) { "" }

    /** بدء تنزيل الموديل من مركز التحميلات (بيكمّل في الخلفية ويظهر تقدمه هناك) */
    fun startDownload(): Boolean {
        val e = try { ModelDl.byId(KARA_ID) } catch (_: Throwable) { null } ?: return false
        return try { ModelDl.start(e); true } catch (_: Throwable) { false }
    }

    @Synchronized fun handle(): Long {
        if (hSep != 0L) return hSep
        val ld = try { SensePlug.libsDir()?.absolutePath } catch (_: Throwable) { null } ?: return 0L
        val md = modelDir() ?: return 0L
        if (!SepLib.ensure()) return 0L
        hSep = try { SepLib.nLoad(ld, File(md, MODEL_FILE).absolutePath, 2) } catch (_: Throwable) { 0L }
        return hSep
    }
    @Synchronized fun resetHandle() { val v = hSep; hSep = 0L; if (v != 0L) try { SepLib.nFree(v) } catch (_: Throwable) {} }

    private fun dir(ctx: Context) = File(ctx.filesDir, "karaoke").apply { mkdirs() }
    fun instFile(ctx: Context, uri: Uri): File = File(dir(ctx), "k_" + Integer.toHexString(uri.toString().hashCode()) + "_inst.wav")
    fun vocFile(ctx: Context, uri: Uri): File = File(dir(ctx), "k_" + Integer.toHexString(uri.toString().hashCode()) + "_voc.wav")
    fun ready(ctx: Context, uri: Uri): File? = instFile(ctx, uri).takeIf { it.isFile && it.length() > 1000 }
    fun deleteAll(ctx: Context) { try { dir(ctx).listFiles()?.forEach { it.delete() } } catch (_: Throwable) {} }

    /** بيشتغل في خيط لوحده. onPct 0..100 · done(ملف الكاريوكي، ملف الصوت-بس أو null، سبب الفشل أو null) */
    fun run(ctx: Context, uri: Uri, onPct: (Int) -> Unit, done: (File?, File?, String?) -> Unit) {
        if (busy) return
        busy = true; cancel = false
        val app = ctx.applicationContext
        Thread {
            var inst: File? = null; var voc: File? = null; var err: String? = null
            try {
                val h = handle(); if (h == 0L) throw IOException("فشل التهيئة: " + lastErr().take(100))
                onPct(2)
                val pcm = decodeStereo(app, uri, { p -> onPct(2 + p * 33 / 100) }, { cancel })
                if (pcm.size / 2 < RATE * 2) throw IOException("الصوت قصير أوي")
                onPct(40)
                val out = SepLib.nRun(h, pcm, RATE) ?: throw IOException("الفصل رجّع فاضي")
                val stems = SepLib.nStems(h).coerceIn(1, 2)
                val outRate = SepLib.nRate(h).let { if (it > 0) it else RATE }
                val frames = out.size / (2 * stems)
                if (frames < outRate) throw IOException("الناتج قصير أوي")
                onPct(92)
                val instF = instFile(app, uri)
                writeWav(instF, out, 0, frames, outRate)
                var vocF: File? = null
                if (stems > 1) { vocF = vocFile(app, uri); writeWav(vocF, out, frames * 2, frames, outRate) }
                inst = instF; voc = vocF
                onPct(100)
            } catch (t: Throwable) {
                err = if (t is OutOfMemoryError) "الذاكرة مش مكفيّا للأغنية دي — جرّب مقطع أقصر" else (t.message ?: t.javaClass.simpleName).take(160)
                if (err != "اتلغى") LogStore.err("karaoke", t)
            }
            busy = false
            try { done(inst, voc, err) } catch (_: Throwable) {}
        }.also { it.isDaemon = true; it.start() }
    }

    private fun writeWav(f: File, inter: FloatArray, off: Int, frames: Int, rate: Int) {
        val tmp = File(f.path + ".part")
        BufferedOutputStream(FileOutputStream(tmp), 1 shl 16).use { bos ->
            val dataBytes = frames * 4L
            val hdr = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
            hdr.put("RIFF".toByteArray()); hdr.putInt((36 + dataBytes).toInt()); hdr.put("WAVE".toByteArray())
            hdr.put("fmt ".toByteArray()); hdr.putInt(16); hdr.putShort(1); hdr.putShort(2); hdr.putInt(rate); hdr.putInt(rate * 4); hdr.putShort(4); hdr.putShort(16)
            hdr.put("data".toByteArray()); hdr.putInt(dataBytes.toInt())
            bos.write(hdr.array())
            val bytes = ByteArray(1 shl 16); var bp = 0
            for (i in 0 until frames * 2) {
                val x = (inter[off + i].coerceIn(-1f, 1f) * 32767f).toInt()
                bytes[bp] = (x and 255).toByte(); bytes[bp + 1] = ((x shr 8) and 255).toByte(); bp += 2
                if (bp >= bytes.size) { bos.write(bytes, 0, bp); bp = 0 }
            }
            if (bp > 0) bos.write(bytes, 0, bp)
        }
        if (f.exists()) f.delete()
        if (!tmp.renameTo(f)) throw IOException("مقدرتش أحفظ الناتج")
    }

    /** فك الصوت ستيريو float متداخل [L R L R …] بريت ٤٤.١k. بيرمي IOException برسالة مفهومة للمستخدم */
    fun decodeStereo(ctx: Context, uri: Uri, onPct: (Int) -> Unit, cancelled: () -> Boolean,
                     url: String? = null, hdr: Map<String, String> = emptyMap(), fromSec: Double = 0.0, toSec: Double = -1.0): FloatArray {
        var ex: MediaExtractor? = null; var codec: MediaCodec? = null
        try {
            ex = MediaExtractor(); if (url != null) ex.setDataSource(url, hdr) else ex.setDataSource(ctx, uri, null)
            var ti = -1; var fmt: MediaFormat? = null
            for (i in 0 until ex.trackCount) { val f = ex.getTrackFormat(i); if ((f.getString(MediaFormat.KEY_MIME) ?: "").startsWith("audio/")) { ti = i; fmt = f; break } }
            if (ti < 0 || fmt == null) throw IOException("ملقيتش مسار صوت في الملف")
            ex.selectTrack(ti)
            if (fromSec > 0.0) ex.seekTo((fromSec * 1_000_000).toLong(), MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            codec = MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME)!!)
            codec.configure(fmt, null, null, 0); codec.start()
            var sr = if (fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE) else RATE
            var ch = if (fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT) else 2
            var enc = 2
            val durUs = if (fmt.containsKey(MediaFormat.KEY_DURATION)) fmt.getLong(MediaFormat.KEY_DURATION) else 0L
            if (toSec < 0 && durUs > MAX_SEC * 1_000_000L) throw IOException("الأغنية أطول من " + (MAX_SEC / 60) + " دقيقة — المعالجة على الجهاز محدودة")
            val chunks = ArrayList<FloatArray>(); var total = 0
            var rs: StemResampler? = null
            var started = false
            val wr: (FloatArray, FloatArray, Int) -> Unit = { l, r, n ->
                val a = FloatArray(n * 2)
                for (i in 0 until n) { a[2 * i] = l[i]; a[2 * i + 1] = r[i] }
                chunks.add(a); total += n * 2
            }
            val info = MediaCodec.BufferInfo()
            var inDone = false; var outDone = false
            while (!outDone) {
                if (cancelled()) throw IOException("اتلغى")
                if (!inDone) {
                    val ib = codec.dequeueInputBuffer(10000)
                    if (ib >= 0) {
                        val buf = codec.getInputBuffer(ib)!!
                        val n = ex.readSampleData(buf, 0)
                        if (n < 0 || (toSec > 0.0 && ex.sampleTime >= (toSec * 1_000_000).toLong())) { codec.queueInputBuffer(ib, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); inDone = true }
                        else { codec.queueInputBuffer(ib, 0, n, ex.sampleTime, 0); ex.advance() }
                    }
                }
                val ob = codec.dequeueOutputBuffer(info, 10000)
                if (ob == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    val of = codec.outputFormat
                    if (!started) {
                        if (of.containsKey(MediaFormat.KEY_SAMPLE_RATE)) sr = of.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        if (of.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) ch = of.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    }
                    enc = if (of.containsKey("pcm-encoding")) of.getInteger("pcm-encoding") else 2
                } else if (ob >= 0) {
                    val b = codec.getOutputBuffer(ob)
                    if (b != null && info.size > 0) {
                        if (!started) { started = true; if (sr != RATE) rs = StemResampler(sr, RATE) }
                        b.position(info.offset); b.limit(info.offset + info.size); b.order(ByteOrder.LITTLE_ENDIAN)
                        val bps = if (enc == 4) 4 else 2
                        val cc = Math.max(ch, 1)
                        val frames = info.size / (bps * cc)
                        if (frames > 0) {
                            val l = FloatArray(frames); val r = FloatArray(frames)
                            for (i in 0 until frames) {
                                l[i] = if (enc == 4) b.float else b.short / 32768f
                                r[i] = if (cc > 1) (if (enc == 4) b.float else b.short / 32768f) else l[i]
                                for (k in 2 until cc) { if (enc == 4) b.float else b.short }
                            }
                            val rr = rs
                            if (rr == null) wr(l, r, frames) else rr.push(l, r, frames, wr)
                        }
                        if (durUs > 0) onPct(((info.presentationTimeUs * 100L) / durUs).toInt().coerceIn(0, 99))
                    }
                    codec.releaseOutputBuffer(ob, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outDone = true
                }
            }
            rs?.finish(wr)
            val all = FloatArray(total)
            var p = 0
            for (a in chunks) { System.arraycopy(a, 0, all, p, a.size); p += a.size }
            return all
        } finally {
            try { codec?.stop() } catch (_: Throwable) {}
            try { codec?.release() } catch (_: Throwable) {}
            try { ex?.release() } catch (_: Throwable) {}
        }
    }
}
