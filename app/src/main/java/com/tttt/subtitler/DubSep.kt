package com.tttt.subtitler

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * (v2163) فصل الصوت الحقيقي: vocals / background — عقد DubSepPlugin في DubCore.kt (القسم ٦ من الخطة).
 * بيستخدم نفس جسر SepLib الموجود في KaraokeTool (UVR-MDX-NET-KARA، نفس مكتبة التشغيل) — مفيش مكتبة جديدة ولا موديل جديد.
 * لو الموديل مش منزّل أو الفصل ضعيف: بيرجّع false، وDubber بيفضل على خفض صوت الفيديو (Ducking) ويقول كده صريح.
 */
class DubSep(private val ctx: Context) : DubSepPlugin {
    companion object {
        const val BG = "background.wav"
        const val VOC = "vocals.wav"
        private const val CHUNK = 60.0
        private const val MAX_DUR = 40 * 60.0
    }

    override val id = "sep_mdx"
    override val label = "فصل الصوت (UVR-MDX-NET-KARA)"
    override val caps = DubCaps(offline = true, ramMb = 600)

    fun whyNot(): String = when {
        !KaraokeTool.libsReady() -> "مكتبة التشغيل مش منزّلة"
        !KaraokeTool.has() -> "موديل الفصل مش منزّل"
        else -> ""
    }

    override fun ready(): Boolean = whyNot().isEmpty()

    /** (v2194) للفيديو الأونلاين: رابط الصوت وهيدرزه · alive = الدبلجة لسه شغالة */
    var url: String? = null
    var hdr: Map<String, String> = emptyMap()
    var alive: () -> Boolean = { true }

    private fun uriOf(path: String): Uri =
        if (path.startsWith("content://") || path.startsWith("file://")) Uri.parse(path) else Uri.fromFile(File(path))

    /** background.wav + vocals.wav في outDir. true = فصل نافع، false = خفض بس.
     *  (v2194) دقيقة بدقيقة: الذاكرة ثابتة، وبيشتغل مع الرابط الأونلاين وحتى ٤٠ دقيقة */
    override fun separate(audioPath: String, outDir: File, report: (String) -> Unit): Boolean {
        val web = url?.takeIf { it.startsWith("http") && (audioPath.isBlank() || audioPath.startsWith("http")) }
        if (audioPath.isBlank() && web == null) { report("فصل الصوت: مفيش مسار للفيديو"); return false }
        val h = try { KaraokeTool.handle() } catch (_: Throwable) { 0L }
        if (h == 0L) { report("فصل الصوت: المحرك مش جاهز — " + KaraokeTool.lastErr().take(70)); return false }
        val rate = KaraokeTool.RATE
        val dur = duration(audioPath, web)
        if (dur < 2.0) { report("فصل الصوت: مش قادر أقرا مدة الصوت"); return false }
        if (dur > MAX_DUR) { report("فصل الصوت: الفيديو أطول من " + (MAX_DUR / 60).toInt() + " دقيقة"); return false }
        if (outDir.usableSpace < (dur * 44100 * 8).toLong() + 100_000_000L) { report("فصل الصوت: المساحة الفاضية مش كفاية"); return false }
        val tag = "." + System.nanoTime() + ".part"
        val bgTmp = File(outDir, BG + tag)
        val vocTmp = File(outDir, VOC + tag)
        val n = kotlin.math.ceil(dur / CHUNK).toInt()
        var outRate = 0
        var frames = 0L
        var mixAcc = 0.0; var bgAcc = 0.0; var parts = 0
        var bg: RandomAccessFile? = null
        var voc: RandomAccessFile? = null
        try {
            bg = RandomAccessFile(bgTmp, "rw"); voc = RandomAccessFile(vocTmp, "rw")
            bg.seek(44L); voc.seek(44L)
            for (i in 0 until n) {
                if (!alive()) { report("فصل الصوت: اتلغى"); return false }
                val from = i * CHUNK
                val to = minOf(dur, from + CHUNK)
                if (to - from < 1.0) break
                val got = KaraokeTool.decodeStereo(ctx, uriOf(audioPath), {}, { !alive() }, web, hdr, from, to)
                val pcm = got.copyOf(((to - from) * rate).toInt() * 2)   // طول مظبوط عشان التزامن
                val out = synchronized(KaraokeTool) { SepLib.nRun(h, pcm, rate) }
                val stems = SepLib.nStems(h)
                if (out == null || stems < 2) { report("فصل الصوت: الموديل ما فصلش"); return false }
                if (outRate == 0) outRate = SepLib.nRate(h).let { if (it > 0) it else rate }
                val len = out.size / (2 * stems)
                val want = ((to - from) * outRate).toInt()
                writePcm(bg, out, len * 2, len, want)
                writePcm(voc, out, 0, len, want)
                frames += want
                val m = rms(pcm, 0, pcm.size / 2); val b = rms(out, len * 2, len)
                mixAcc += m * m; bgAcc += b * b; parts++
                report("فصل الصوت: " + (i + 1) + "/" + n)
            }
            if (parts == 0 || mixAcc <= 0.0 || kotlin.math.sqrt(bgAcc / mixAcc) < 0.02) {
                report("فصل الصوت: الفصل ضعيف (الخلفية شبه فاضية) — هرجع للخفض")
                return false
            }
            header(bg, frames, outRate); header(voc, frames, outRate)
            bg.close(); voc.close()
            val vf = File(outDir, VOC); val bf = File(outDir, BG)
            vf.delete(); bf.delete()
            if (!vocTmp.renameTo(vf) || !bgTmp.renameTo(bf)) throw java.io.IOException("مش قادر أحفظ الملف")
            report("فصل الصوت: تم — خلفية " + (frames / outRate) + "ث")
            return true
        } catch (e: Throwable) {
            LogStore.err("DubSep:run", e)
            report("فصل الصوت: ما نفعش — " + (e.message ?: e.javaClass.simpleName).take(70))
            return false
        } finally {
            try { bg?.close() } catch (_: Throwable) {}
            try { voc?.close() } catch (_: Throwable) {}
            bgTmp.delete(); vocTmp.delete()
        }
    }

    private fun duration(path: String, web: String?): Double {
        val ex = MediaExtractor()
        return try {
            if (web != null) ex.setDataSource(web, hdr) else ex.setDataSource(ctx, uriOf(path), null)
            var d = 0.0
            for (i in 0 until ex.trackCount) {
                val f = ex.getTrackFormat(i)
                if ((f.getString(MediaFormat.KEY_MIME) ?: "").startsWith("audio/") && f.containsKey(MediaFormat.KEY_DURATION)) { d = f.getLong(MediaFormat.KEY_DURATION) / 1_000_000.0; break }
            }
            d
        } catch (e: Throwable) { LogStore.err("DubSep:dur", e); 0.0 } finally { try { ex.release() } catch (_: Throwable) {} }
    }

    private fun writePcm(r: RandomAccessFile, a: FloatArray, off: Int, len: Int, want: Int) {
        val buf = ByteArray(want * 4)
        var j = 0
        for (i in 0 until minOf(len, want)) for (c in 0..1) {
            val v = (a[off + i * 2 + c].coerceIn(-1f, 1f) * 32767f).toInt()
            buf[j++] = (v and 0xFF).toByte(); buf[j++] = ((v shr 8) and 0xFF).toByte()
        }
        r.write(buf)
    }

    /** هيدر WAV 16-bit ستيريو (بيتكتب في الآخر لما الطول يتعرف) */
    private fun header(r: RandomAccessFile, frames: Long, rate: Int) {
        val data = (frames * 4).toInt()
        val bb = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        bb.put("RIFF".toByteArray()).putInt(36 + data).put("WAVE".toByteArray())
        bb.put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(2).putInt(rate).putInt(rate * 4).putShort(4).putShort(16)
        bb.put("data".toByteArray()).putInt(data)
        r.seek(0L); r.write(bb.array())
    }

    private fun rms(a: FloatArray, off: Int, frames: Int): Float {
        if (frames <= 0) return 0f
        var acc = 0.0
        var n = 0
        var i = off
        val end = (off + frames * 2).coerceAtMost(a.size)
        while (i < end) { val v = a[i].toDouble(); acc += v * v; n++; i++ }
        return if (n == 0) 0f else kotlin.math.sqrt(acc / n).toFloat()
    }
}
