package com.tttt.subtitler

import android.content.Context
import android.net.Uri
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream

/**
 * (v2163) فصل الصوت الحقيقي: vocals / background — عقد DubSepPlugin في DubCore.kt (القسم ٦ من الخطة).
 * بيستخدم نفس جسر SepLib الموجود في KaraokeTool (UVR-MDX-NET-KARA، نفس مكتبة التشغيل) — مفيش مكتبة جديدة ولا موديل جديد.
 * لو الموديل مش منزّل أو الفصل ضعيف: بيرجّع false، وDubber بيفضل على خفض صوت الفيديو (Ducking) ويقول كده صريح.
 */
class DubSep(private val ctx: Context) : DubSepPlugin {
    companion object {
        const val BG = "background.wav"
        const val VOC = "vocals.wav"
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

    private fun uriOf(path: String): Uri =
        if (path.startsWith("content://") || path.startsWith("file://")) Uri.parse(path) else Uri.fromFile(File(path))

    /** background.wav + vocals.wav في outDir. true = فصل نافع، false = خفض بس */
    override fun separate(audioPath: String, outDir: File, report: (String) -> Unit): Boolean {
        if (audioPath.isBlank()) { report("فصل الصوت: مفيش مسار للفيديو"); return false }
        val h = try { KaraokeTool.handle() } catch (_: Throwable) { 0L }
        if (h == 0L) { report("فصل الصوت: المحرك مش جاهز — " + KaraokeTool.lastErr().take(70)); return false }
        val rate = KaraokeTool.RATE
        report("فصل الصوت: بفك صوت الفيديو")
        val pcm = try {
            KaraokeTool.decodeStereo(ctx, uriOf(audioPath), { p -> if (p % 25 == 0) report("فصل الصوت: فك الصوت " + p + "%") }, { false })
        } catch (e: Throwable) {
            report("فصل الصوت: فك الصوت ما نفعش — " + (e.message ?: e.javaClass.simpleName).take(70))
            return false
        }
        if (pcm.size < rate * 2) { report("فصل الصوت: الصوت قصير أوي"); return false }
        report("فصل الصوت: بشغّل الموديل (ممكن ياخد وقت)")
        val out = synchronized(KaraokeTool) { try { SepLib.nRun(h, pcm, rate) } catch (e: Throwable) { LogStore.err("DubSep:run", e); null } }
        if (out == null) { report("فصل الصوت: الموديل رجّع فاضي"); return false }
        val stems = try { SepLib.nStems(h) } catch (_: Throwable) { 1 }
        val outRate = (try { SepLib.nRate(h) } catch (_: Throwable) { 0 }).let { if (it > 0) it else rate }
        if (stems < 2) { report("فصل الصوت: الموديل رجّع مسار واحد — مفيش فصل"); return false }
        val frames = out.size / (2 * stems)
        if (frames < outRate) { report("فصل الصوت: الناتج قصير أوي"); return false }
        val mixRms = rms(pcm, 0, pcm.size / 2)
        val vocRms = rms(out, 0, frames)
        val bgRms = rms(out, frames * 2, frames)
        report("فصل الصوت: خلفية " + pctOf(bgRms, mixRms) + "% من الأصل · كلام " + pctOf(vocRms, mixRms) + "%")
        if (mixRms <= 0.0001f || bgRms < mixRms * 0.02f) {
            report("فصل الصوت: الفصل ضعيف (الخلفية شبه فاضية) — هرجع للخفض")
            return false
        }
        return try {
            writeWav(File(outDir, BG), out, frames * 2, frames, outRate)
            writeWav(File(outDir, VOC), out, 0, frames, outRate)
            report("فصل الصوت: تم — خلفية " + (frames / outRate) + "ث بجودة " + outRate + "هرتز")
            true
        } catch (e: Throwable) {
            LogStore.err("DubSep:write", e)
            report("فصل الصوت: كتابة الملفات فشلت — " + (e.message ?: "").take(60))
            false
        }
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

    private fun pctOf(v: Float, base: Float): Int = if (base <= 0.0001f) 0 else ((v / base) * 100f).toInt().coerceIn(0, 999)

    /** WAV 16-bit ستيريو — نفس شكل اللي المشغّل بيقراه */
    private fun writeWav(f: File, inter: FloatArray, off: Int, frames: Int, rate: Int) {
        val tmp = File(f.path + ".part")
        val dataLen = frames * 4
        BufferedOutputStream(FileOutputStream(tmp), 1 shl 16).use { bos ->
            fun le32(v: Int) { bos.write(v and 0xFF); bos.write((v shr 8) and 0xFF); bos.write((v shr 16) and 0xFF); bos.write((v shr 24) and 0xFF) }
            fun le16(v: Int) { bos.write(v and 0xFF); bos.write((v shr 8) and 0xFF) }
            bos.write("RIFF".toByteArray()); le32(36 + dataLen); bos.write("WAVE".toByteArray())
            bos.write("fmt ".toByteArray()); le32(16); le16(1); le16(2); le32(rate); le32(rate * 4); le16(4); le16(16)
            bos.write("data".toByteArray()); le32(dataLen)
            val buf = ByteArray(frames * 4)
            var j = 0
            for (i in 0 until frames) {
                val l = inter.getOrElse(off + i * 2) { 0f }
                val r = inter.getOrElse(off + i * 2 + 1) { 0f }
                val li = (l.coerceIn(-1f, 1f) * 32767f).toInt()
                val ri = (r.coerceIn(-1f, 1f) * 32767f).toInt()
                buf[j++] = (li and 0xFF).toByte(); buf[j++] = ((li shr 8) and 0xFF).toByte()
                buf[j++] = (ri and 0xFF).toByte(); buf[j++] = ((ri shr 8) and 0xFF).toByte()
            }
            bos.write(buf)
        }
        if (f.exists()) f.delete()
        if (!tmp.renameTo(f)) throw java.io.IOException("مش قادر أحفظ الملف")
    }
}
