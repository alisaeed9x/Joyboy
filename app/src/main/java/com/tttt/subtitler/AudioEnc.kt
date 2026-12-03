package com.tttt.subtitler

import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import java.util.Collections
import java.util.WeakHashMap

/**
 * (v166) ضغط الصوت قبل الإرسال: WAV 16kHz mono (≈32KB/ث) → AAC-LC ADTS (≈4KB/ث) = أصغر بحوالي 8 مرات.
 * بيتعمل بـ MediaCodec الموجود في أي أندرويد (من غير مكتبات). لو أي حاجة فشلت بنرجع للـ WAV زي ما كان (مفيش خسارة).
 * الـ WAV الأصلي فاضل في الذاكرة للمعالجات المحلية (قص الصمت / كشف الثغرات) — الضغط بس عند الرفع.
 */
object AudioEnc {
    class Packed(val bytes: ByteArray, val mime: String, val srcSize: Int)

    /**
     * (v167) بريسيت الصوت (من الإعدادات ← الترجمة والمحرك ← الصوت والتوقيت):
     *  • سريع (الافتراضي): AAC بمعدل 64kbps (v742: كان 32 — الكلام الضعيف في اللغات غير الإنجليزي كان بيتسمع غلط) — أصغر ~4 مرات من WAV. لو الجهاز رفض 64 بيجرّب 48 ثم 32.
     *  • نورمال: WAV خام 16kHz من غير ضغط (≈32KB/ث) — أعلى جودة، والرفع أبطأ.
     */
    const val PRESET_KEY = "audio_preset"
    const val FAST = "fast"
    const val NORMAL = "normal"
    /** (v1165) توفير داتا: AAC 32kbps (≈4KB/ث) — نص حجم السريع. الكلام الضعيف في اللغات الصعبة ممكن يتسمع أسوأ */
    const val LOW = "low"
    const val BITRATE = 64000
    private val LADDER = intArrayOf(64000, 48000, 32000)
    @Volatile private var goodBr = 0
    /** (v742) على الخيط ده بس: ابعت WAV خام مهما كان البريسيت (مقاطع التدقيق القصيرة — مفيش سبب نضغطها) */
    val lossless = ThreadLocal<Boolean>()
    fun preset(): String = when (Cfg.str(PRESET_KEY, FAST)) { NORMAL -> NORMAL; LOW -> LOW; else -> FAST }

    private val cache: MutableMap<ByteArray, Packed> = Collections.synchronizedMap(WeakHashMap<ByteArray, Packed>())
    @Volatile private var fails = 0
    @Volatile private var lastFailAt = 0L
    private val encGate = java.util.concurrent.Semaphore(1)   // (v1452) ضغطتين AAC مع فك الصوت على نفس الأنوية كانوا بيعدّوا مهلة الـ30ث ← WAV 9.5MB

    fun pack(wav: ByteArray): Packed {
        if (preset() == NORMAL || lossless.get() == true) return Packed(wav, "audio/wav", wav.size)   // نورمال: WAV خام
        cache[wav]?.let { return it }
        var p: Packed? = null
        if ((fails < 3 || System.currentTimeMillis() - lastFailAt > 60_000L) && isWav(wav)) {   // (v1453) بعد 3 فشل بنوقف دقيقة بس وبعدين نجرّب تاني
            val tries = if (preset() == LOW) intArrayOf(32000) else if (goodBr > 0) intArrayOf(goodBr) else LADDER   // (v1165)
            var threw = 0
            for (br in tries) {
                try { p = try { aac(wav, br, false) } catch (_: Throwable) { aac(wav, br, true) }; p = p?.takeIf { it.bytes.size < wav.size * 0.8 }; if (p != null) { fails = 0; if (preset() != LOW) goodBr = br; break } }   // (v1452) ضغط واحد في الوقت + العداد بيتصفّر بالنجاح
                catch (_: Throwable) { threw++ }
            }
            if (p == null && threw == tries.size) { fails++; lastFailAt = System.currentTimeMillis() }
        }
        val r = p ?: Packed(wav, "audio/wav", wav.size)
        if (p != null) cache[wav] = r   // (v1452) فشل الضغط مبيتخزّنش: المحاولة الجاية تجرّب تاني
        return r
    }


    private fun isWav(b: ByteArray) = b.size > 46 && b[0] == 'R'.code.toByte() && b[1] == 'I'.code.toByte() && b[2] == 'F'.code.toByte() && b[3] == 'F'.code.toByte()

    private fun freqIdx(rate: Int): Int = when (rate) {
        96000 -> 0; 88200 -> 1; 64000 -> 2; 48000 -> 3; 44100 -> 4; 32000 -> 5; 24000 -> 6
        22050 -> 7; 16000 -> 8; 12000 -> 9; 11025 -> 10; 8000 -> 11; else -> -1
    }

    /**
     * (v1582) ترميز WAV ← AAC مباشرة جوه حاوية m4a في مسار واحد (MediaCodec + MediaMuxer) — بدل ترميز ADTS ثم تغليف يدوي بـtoM4a.
     * السبب: تغليف toM4a اليدوي (parse ADTS + csd-0 مركّب يدوي + ByteBuffer.wrap بأوفست) كان ممكن يطلّع m4a معيوب على بعض الأجهزة/المحاكيات ← جروك يفكّه ضوضاء ← هلوسة «you»/«أنت».
     * هنا الحاوية والـcsd والتوقيتات كلها من الـMediaMuxer الرسمي — مفيش تغليف يدوي خالص. null = فشل (الطالب بيرجع للمسار القديم/WAV).
     */
    /** (v1587) forceBr>0 = ترميز إجباري بالمعدل ده حتى في وضع NORMAL (٣٢kbps لباتشات جروك الطويلة) */
    fun packM4a(wav: ByteArray, forceBr: Int = 0): Packed? {
        if (!isWav(wav)) return null
        if (forceBr <= 0 && (preset() == NORMAL || lossless.get() == true)) return null
        val ctx = TrWizard.appCtx ?: return null
        val tries = if (forceBr > 0) intArrayOf(forceBr) else if (preset() == LOW) intArrayOf(32000) else if (goodBr > 0) intArrayOf(goodBr) else LADDER
        for (br in tries) {
            for (soft in listOf(false, true)) {
                try {
                    val f = java.io.File(ctx.cacheDir, "gq_" + System.nanoTime() + ".m4a")
                    val b = aacM4a(wav, br, soft, f)
                    if (b != null && b.size > 64 && keepAudio()) {   // (v1589) دليل CI: احتفظ بآخر m4a + wav الأصل في files/ عشان رنر Actions يفحصهم
                        try { f.copyTo(java.io.File(ctx.filesDir, "last_chunk.m4a"), true) } catch (_: Throwable) {}
                        try { java.io.File(ctx.filesDir, "last_chunk.wav").writeBytes(wav) } catch (_: Throwable) {}
                    }
                    try { f.delete() } catch (_: Throwable) {}
                    if (b != null && b.size > 64 && b.size < wav.size * 0.8) return Packed(b, "audio/mp4", wav.size)
                } catch (_: Throwable) {}
            }
        }
        return null
    }

    /** (v1589) وضع اختبار CI بس: الاحتفاظ بآخر مقطع مترمّز — مفعّل من prefs المحاكي (test_keep_audio)، مقفول تمامًا عند أي مستخدم */
    private fun keepAudio(): Boolean = try { Cfg.bool("test_keep_audio", false) } catch (_: Throwable) { false }

    /** (v1582) ترميز AAC ← m4a مباشرة: الـMediaMuxer بياخد الـcsd والفريمات من المشفّر نفسه (النمط الرسمي المعروف) */
    private fun aacM4a(wav: ByteArray, bitrate: Int, soft: Boolean, f: java.io.File): ByteArray? {
        val rate = (wav[24].toInt() and 255) or ((wav[25].toInt() and 255) shl 8) or ((wav[26].toInt() and 255) shl 16) or ((wav[27].toInt() and 255) shl 24)
        if (freqIdx(rate) < 0) return null
        val total = wav.size - 44
        if (total < rate / 5) return null
        val fmt = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, rate, 1)
        fmt.setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
        fmt.setInteger(MediaFormat.KEY_BIT_RATE, bitrate)
        fmt.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
        val codec = if (soft) MediaCodec.createByCodecName(softEncName() ?: throw IllegalStateException("no soft aac")) else MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        var mx: android.media.MediaMuxer? = null
        var track = -1; var started = false; var frames = 0
        try {
            codec.configure(fmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()
            mx = android.media.MediaMuxer(f.absolutePath, android.media.MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val info = MediaCodec.BufferInfo()
            var pos = 0; var fed = 0L; var eosSent = false; var done = false
            val deadline = System.currentTimeMillis() + (if (soft) 60_000L else 20_000L) + minOf(300_000L, (total / 2 / rate) * 1000L)   // (v1587) مهلة بتتمدد مع طول الصوت (باتش ١٠ دقايق)
            while (!done) {
                if (System.currentTimeMillis() > deadline) throw IllegalStateException("aacM4a timeout")
                if (!eosSent) {
                    val ii = codec.dequeueInputBuffer(5000)
                    if (ii >= 0) {
                        val ib = codec.getInputBuffer(ii)!!
                        ib.clear()
                        val n = minOf(ib.capacity() and 1.inv(), total - pos)
                        val pts = fed * 1_000_000L / rate
                        if (n <= 0) { codec.queueInputBuffer(ii, 0, 0, pts, MediaCodec.BUFFER_FLAG_END_OF_STREAM); eosSent = true }
                        else { ib.put(wav, 44 + pos, n); codec.queueInputBuffer(ii, 0, n, pts, 0); pos += n; fed += n / 2 }
                    }
                }
                val oi = codec.dequeueOutputBuffer(info, 5000)
                if (oi == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    if (started) throw IllegalStateException("format changed twice")
                    track = mx.addTrack(codec.outputFormat); mx.start(); started = true
                } else if (oi >= 0) {
                    if ((info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && info.size > 0 && started) {
                        val ob = codec.getOutputBuffer(oi)!!
                        ob.position(info.offset); ob.limit(info.offset + info.size)
                        mx.writeSampleData(track, ob, info); frames++
                    }
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) done = true
                    codec.releaseOutputBuffer(oi, false)
                }
            }
            if (frames > 0) { mx.stop(); mx.release(); mx = null }
            return if (frames > 0) f.readBytes() else null
        } catch (_: Throwable) { return null } finally {
            try { codec.stop() } catch (_: Throwable) {}
            try { codec.release() } catch (_: Throwable) {}
            try { mx?.release() } catch (_: Throwable) {}
        }
    }

    /** (v1454) تغليف AAC ADTS الخام في حاوية m4a (من غير إعادة ترميز) */
    fun toM4a(adtsBytes: ByteArray): ByteArray? {
        val ctx = TrWizard.appCtx ?: return null
        val f = java.io.File(ctx.cacheDir, "gq_" + System.nanoTime() + ".m4a")
        var mx: android.media.MediaMuxer? = null
        try {
            val rates = intArrayOf(96000, 88200, 64000, 48000, 44100, 32000, 24000, 22050, 16000, 12000, 11025, 8000)
            val fi = (adtsBytes[2].toInt() shr 2) and 15
            val rate = rates.getOrNull(fi) ?: return null
            val fmt = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, rate, 1)
            val cfg = (2 shl 11) or (fi shl 7) or (1 shl 3)
            fmt.setByteBuffer("csd-0", java.nio.ByteBuffer.wrap(byteArrayOf((cfg shr 8).toByte(), (cfg and 255).toByte())))
            mx = android.media.MediaMuxer(f.absolutePath, android.media.MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val tr = mx.addTrack(fmt); mx.start()
            var p = 0; var n = 0L
            val bi = MediaCodec.BufferInfo()
            while (p + 7 <= adtsBytes.size) {
                val fl = ((adtsBytes[p + 3].toInt() and 3) shl 11) or ((adtsBytes[p + 4].toInt() and 255) shl 3) or ((adtsBytes[p + 5].toInt() and 255) shr 5)
                if (fl < 8 || p + fl > adtsBytes.size) break
                bi.set(0, fl - 7, n * 1024L * 1_000_000L / rate, 0)
                mx.writeSampleData(tr, java.nio.ByteBuffer.wrap(adtsBytes, p + 7, fl - 7), bi)
                p += fl; n++
            }
            mx.stop(); mx.release(); mx = null
            return if (n > 0) f.readBytes() else null
        } catch (_: Throwable) { return null }
        finally { try { mx?.release() } catch (_: Throwable) {}; try { f.delete() } catch (_: Throwable) {} }
    }

    private fun adts(out: java.io.ByteArrayOutputStream, size: Int, fi: Int) {
        val fl = size + 7
        val h = ByteArray(7)
        h[0] = 0xFF.toByte(); h[1] = 0xF1.toByte()
        h[2] = ((1 shl 6) or (fi shl 2) or 0).toByte()          // LC (aot 2 → 1) ، قناة واحدة
        h[3] = ((1 shl 6) or (fl shr 11)).toByte()
        h[4] = ((fl shr 3) and 0xFF).toByte()
        h[5] = (((fl and 7) shl 5) or 0x1F).toByte()
        h[6] = 0xFC.toByte()
        out.write(h)
    }

    private fun softEncName(): String? = try { android.media.MediaCodecList(android.media.MediaCodecList.REGULAR_CODECS).codecInfos.firstOrNull { ci -> ci.isEncoder && ci.supportedTypes.any { it.equals(MediaFormat.MIMETYPE_AUDIO_AAC, true) } && (ci.name.startsWith("c2.android.") || ci.name.startsWith("OMX.google.")) }?.name } catch (_: Throwable) { null }
    /** (v1453) soft=true: مشفّر AAC برمجي (c2.android) بدل مشفّر هاردوير الـMediaTek اللي بيعلّق على باتشات معيّنة */
    private fun aac(wav: ByteArray, bitrate: Int, soft: Boolean): Packed? {
        val rate = (wav[24].toInt() and 255) or ((wav[25].toInt() and 255) shl 8) or ((wav[26].toInt() and 255) shl 16) or ((wav[27].toInt() and 255) shl 24)
        val fi = freqIdx(rate); if (fi < 0) return null
        val total = wav.size - 44
        if (total < rate / 5) return null    // أقل من 0.1ث مش مستاهل
        val fmt = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, rate, 1)
        fmt.setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
        fmt.setInteger(MediaFormat.KEY_BIT_RATE, bitrate)
        fmt.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
        val codec = if (soft) MediaCodec.createByCodecName(softEncName() ?: throw IllegalStateException("no soft aac")) else MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        val out = java.io.ByteArrayOutputStream(total / 6 + 1024)
        try {
            codec.configure(fmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()
            val info = MediaCodec.BufferInfo()
            var pos = 0; var fed = 0L; var eosSent = false; var done = false
            val deadline = System.currentTimeMillis() + (if (soft) 60_000L else 20_000L)   // (v1452) كانت 30ث: على المعالج المزحوم بتفشل وبتتحوّل لـ WAV
            while (!done) {
                if (System.currentTimeMillis() > deadline) throw IllegalStateException("aac timeout")
                if (!eosSent) {
                    val ii = codec.dequeueInputBuffer(5000)
                    if (ii >= 0) {
                        val ib = codec.getInputBuffer(ii)!!
                        ib.clear()
                        val n = minOf(ib.capacity() and 1.inv(), total - pos)
                        val pts = fed * 1_000_000L / rate
                        if (n <= 0) { codec.queueInputBuffer(ii, 0, 0, pts, MediaCodec.BUFFER_FLAG_END_OF_STREAM); eosSent = true }
                        else { ib.put(wav, 44 + pos, n); codec.queueInputBuffer(ii, 0, n, pts, 0); pos += n; fed += n / 2 }
                    }
                }
                val oi = codec.dequeueOutputBuffer(info, 5000)
                if (oi >= 0) {
                    if ((info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && info.size > 0) {
                        val ob = codec.getOutputBuffer(oi)!!
                        ob.position(info.offset); ob.limit(info.offset + info.size)
                        val chunk = ByteArray(info.size); ob.get(chunk)
                        adts(out, info.size, fi); out.write(chunk)
                    }
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) done = true
                    codec.releaseOutputBuffer(oi, false)
                }
            }
        } finally {
            try { codec.stop() } catch (_: Throwable) {}
            try { codec.release() } catch (_: Throwable) {}
        }
        val b = out.toByteArray()
        return if (b.size < 64) null else Packed(b, "audio/aac", wav.size)
    }
}


/**
 * (v1067) أدوات صوت صغيرة للوضع السريع (WAV 16kHz mono PCM16): تسريع من غير تغيير النغمة (WSOLA)، قص صمت الأطراف، وقص جزء.
 * كله منطق نقي من غير Android (متختبر في FastModeTest).
 */
object AudioTools {
    class Trim(val bytes: ByteArray, val leadSec: Double, val durSec: Double)

    private fun rateOf(w: ByteArray): Int = (w[24].toInt() and 255) or ((w[25].toInt() and 255) shl 8) or ((w[26].toInt() and 255) shl 16) or ((w[27].toInt() and 255) shl 24)
    private fun isWav(w: ByteArray) = w.size > 44 && w[0] == 'R'.code.toByte() && w[1] == 'I'.code.toByte() && w[2] == 'F'.code.toByte() && w[3] == 'F'.code.toByte()
    private fun pcm(w: ByteArray, from: Int, count: Int): ByteArray {
        val out = ByteArray(44 + count * 2)
        System.arraycopy(Wav.header(count * 2, rateOf(w)), 0, out, 0, 44)
        System.arraycopy(w, 44 + from * 2, out, 44, count * 2)
        return out
    }

    /** جزء من الـ WAV من from لـ to (ثواني نسبة لأول الملف) */
    fun cut(wav: ByteArray, fromSec: Double, toSec: Double): ByteArray {
        if (!isWav(wav)) return wav
        val rate = rateOf(wav); if (rate <= 0) return wav
        val n = (wav.size - 44) / 2
        val a = (fromSec * rate).toInt().coerceIn(0, n)
        val b = (toSec * rate).toInt().coerceIn(a, n)
        return pcm(wav, a, b - a)
    }

    /** قص الصمت من أول وآخر المقطع (بهامش 0.4ث). null = مفيش حاجة تستاهل القص (أقل من 1.5ث) أو المقطع كله هادي */
    fun trimSilence(wav: ByteArray): Trim? {
        if (!isWav(wav)) return null
        val rate = rateOf(wav); if (rate <= 0) return null
        val n = (wav.size - 44) / 2
        val fr = rate / 10
        val nf = n / fr
        if (nf < 20) return null
        val lv = DoubleArray(nf)
        for (f in 0 until nf) {
            var sq = 0.0
            for (k in f * fr until (f + 1) * fr) { val o = 44 + 2 * k; val v = ((wav[o + 1].toInt() shl 8) or (wav[o].toInt() and 0xFF)).toShort() / 32768.0; sq += v * v }
            lv[f] = Math.sqrt(sq / fr)
        }
        val speech = lv.sortedArray()[(nf * 0.90).toInt().coerceIn(0, nf - 1)]
        if (speech < 0.01) return null
        val thr = maxOf(0.005, speech * 0.12)
        var first = 0; while (first < nf && lv[first] <= thr) first++
        var last = nf - 1; while (last > first && lv[last] <= thr) last--
        if (first >= nf) return null
        val total = n.toDouble() / rate
        val lead = maxOf(0.0, first * 0.1 - 0.4)
        val end = minOf(total, (last + 1) * 0.1 + 0.4)
        if (end - lead < 1.5 || lead + (total - end) < 1.5) return null
        return Trim(cut(wav, lead, end), lead, end - lead)
    }

    /** تسريع k× (k>1) بالحفاظ على النغمة (WSOLA: إطار 40ms، نص تداخل، بحث ±10ms عن أحسن تطابق). الناتج أقصر بحوالي k مرة */
    fun speedUp(wav: ByteArray, k: Double): ByteArray {
        if (k <= 1.01 || !isWav(wav)) return wav
        val rate = rateOf(wav); if (rate < 8000) return wav
        val n = (wav.size - 44) / 2
        val fl = rate / 25
        if (n < fl * 4) return wav
        val hs = fl / 2
        val ha = (hs * k).toInt().coerceAtLeast(hs + 1)
        val delta = rate / 100
        val x = ShortArray(n) { val o = 44 + 2 * it; ((wav[o + 1].toInt() shl 8) or (wav[o].toInt() and 0xFF)).toShort() }
        val cap = (n / k).toInt() + fl * 3
        val y = FloatArray(cap); val ws = FloatArray(cap)
        val win = FloatArray(fl) { (0.5 - 0.5 * Math.cos(2.0 * Math.PI * it / (fl - 1))).toFloat() }
        var m = 0; var prev = 0; var outPos = 0
        while (true) {
            val target = m * ha
            var pos = 0
            if (m > 0) {
                val nat = prev + hs
                val lo = maxOf(0, target - delta); val hi = minOf(n - fl, target + delta)
                if (hi < lo) break
                var best = Double.NEGATIVE_INFINITY; pos = lo
                var cand = lo
                while (cand <= hi) {
                    var c = 0.0; var j = 0
                    while (j < hs) { c += x[cand + j].toDouble() * x[nat + j]; j += 2 }
                    if (c > best) { best = c; pos = cand }
                    cand++
                }
            }
            if (pos + fl > n || outPos + fl > cap) break
            for (j in 0 until fl) { y[outPos + j] += x[pos + j] * win[j]; ws[outPos + j] += win[j] }
            prev = pos; m++; outPos += hs
        }
        val len = minOf(outPos + hs, cap)
        if (len < rate / 2) return wav
        val out = ByteArray(44 + len * 2)
        System.arraycopy(Wav.header(len * 2, rate), 0, out, 0, 44)
        for (i in 0 until len) {
            val v = if (ws[i] > 0.05f) Math.round(y[i] / ws[i]).coerceIn(-32768, 32767) else 0
            out[44 + 2 * i] = (v and 0xFF).toByte(); out[45 + 2 * i] = ((v shr 8) and 0xFF).toByte()
        }
        return out
    }
}
