package com.tttt.subtitler

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** جسر OpenVoice v2 (الكود الأصلي في ortbridge.cpp) */
object ToneLib {
    @JvmStatic external fun nEmbed(h: Long, spec: FloatArray, frames: Int): FloatArray?
    @JvmStatic external fun nConvert(h: Long, spec: FloatArray, frames: Int, src: FloatArray, tgt: FloatArray): FloatArray?
}

/**
 * (v2235) حاجتين على صوت الدبلجة بعد ما يتولّد:
 *  ١) طبقة الصوت: نقيس طبقة الجملة المولّدة ونقرّبها من طبقة المتكلم الأصلي.
 *  ٣) تلبيس صوت الأصل: «أدق» = محوّل OpenVoice v2 · «أسرع» = مطابقة متوسط الطيف (من غير موديل).
 *     الاتنين بياخدوا عيّنة المتكلم اللي بيحفظها تحديد المتكلمين.
 */
object DubMorph {
    const val ID = "dub_morph_tone"
    private const val RATE = 22050

    fun attach(group: String, sec: String) {
        val u = "https://huggingface.co/OpenVoiceOS-Model-Exports/openvoice-v2/resolve/main/"
        ModelDl.register(listOf(ModelDl.Entry(ID, group, "🎭 تلبيس صوت الأصل (OpenVoice v2)", 41,
            "بيقرّب صوت الدبلجة من صوت الممثل — محتاج تحديد المتكلمين", "MIT", "dub-openvoice",
            listOf(ModelDl.Part(u + "tone_converter_q8.onnx", "converter.onnx", 35_000_000L),
                ModelDl.Part(u + "tone_ref_encoder_q8.onnx", "encoder.onnx", 2_000_000L)),
            45, 0xFF6D4C41.toInt(), "", false, group, sec, "ar", "audio", "tts")))
    }

    fun ready(): Boolean = DubModels.libsDir() != null && ModelDl.isReady(ID)

    private var enc = 0L
    private var conv = 0L
    private val srcCache = HashMap<String, FloatArray>()
    private val tgtCache = HashMap<String, FloatArray>()

    private fun open(): Boolean {
        if (enc != 0L && conv != 0L) return true
        val libs = DubModels.libsDir() ?: return false
        val d = ModelDl.byId(ID)?.let { ModelDl.ready(it) } ?: return false
        if (!TvLib.ensure()) return false
        if (enc == 0L) enc = TvLib.nLoad(libs.absolutePath, File(d, "encoder.onnx").absolutePath, 2)
        if (conv == 0L) conv = TvLib.nLoad(libs.absolutePath, File(d, "converter.onnx").absolutePath, 4)
        return enc != 0L && conv != 0L
    }

    @Synchronized fun close() {
        for (x in longArrayOf(enc, conv)) if (x != 0L) try { TvLib.nFree(x) } catch (_: Throwable) {}
        enc = 0L; conv = 0L; srcCache.clear(); tgtCache.clear(); srcEnv.clear(); tgtEnv.clear()
    }

    /** WAV 16-bit → (مونو, معدل) */
    private fun read(f: File): Pair<FloatArray, Int>? = try {
        val b = f.readBytes()
        val bb = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN)
        var pos = 12; var rate = 0; var ch = 1; var out: Pair<FloatArray, Int>? = null
        while (pos + 8 <= b.size && out == null) {
            val id = String(b, pos, 4)
            val sz = bb.getInt(pos + 4)
            if (id == "fmt ") { ch = bb.getShort(pos + 10).toInt().coerceAtLeast(1); rate = bb.getInt(pos + 12) }
            else if (id == "data" && rate > 0) {
                val len = if (sz <= 0 || pos + 8 + sz > b.size) b.size - pos - 8 else sz
                val n = len / (2 * ch)
                out = FloatArray(n) { bb.getShort(pos + 8 + it * 2 * ch) / 32768f } to rate
            }
            pos += 8 + sz.coerceAtLeast(0) + (sz and 1)
        }
        out
    } catch (_: Throwable) { null }

    private fun resample(x: FloatArray, from: Int, to: Int): FloatArray {
        if (from == to || x.isEmpty()) return x
        val n = (x.size.toLong() * to / from).toInt()
        return FloatArray(n) {
            val p = it.toDouble() * from / to
            val i = p.toInt().coerceAtMost(x.size - 1)
            val j = (i + 1).coerceAtMost(x.size - 1)
            (x[i] + (x[j] - x[i]) * (p - i)).toFloat()
        }
    }

    /** طيف خطي زي spectrogram_torch: Hann 1024 · hop 256 · حشو انعكاسي 384. الناتج [frames][513] */
    private fun spec(x: FloatArray): Array<FloatArray>? {
        val n = 1024; val hop = 256; val pad = 384
        if (x.size <= n) return null
        val y = FloatArray(x.size + 2 * pad) {
            val k = it - pad
            x[if (k < 0) -k else if (k >= x.size) 2 * x.size - 2 - k else k]
        }
        val win = DoubleArray(n) { 0.5 - 0.5 * Math.cos(2 * Math.PI * it / n) }
        val cosT = DoubleArray(n / 2) { Math.cos(2 * Math.PI * it / n) }
        val sinT = DoubleArray(n / 2) { -Math.sin(2 * Math.PI * it / n) }
        val re = DoubleArray(n); val im = DoubleArray(n)
        return Array((y.size - n) / hop + 1) { f ->
            for (i in 0 until n) { re[i] = y[f * hop + i] * win[i]; im[i] = 0.0 }
            fft(re, im, cosT, sinT)
            FloatArray(513) { Math.sqrt(re[it] * re[it] + im[it] * im[it] + 1e-6).toFloat() }
        }
    }

    private fun fft(re: DoubleArray, im: DoubleArray, cosT: DoubleArray, sinT: DoubleArray) {
        val n = re.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) { j = j xor bit; bit = bit shr 1 }
            j = j or bit
            if (i < j) {
                val t = re[i]; re[i] = re[j]; re[j] = t
                val u = im[i]; im[i] = im[j]; im[j] = u
            }
        }
        var len = 2
        while (len <= n) {
            val step = n / len
            var s = 0
            while (s < n) {
                for (k in 0 until len / 2) {
                    val a = s + k; val b = a + len / 2
                    val wr = cosT[k * step]; val wi = sinT[k * step]
                    val tr = re[b] * wr - im[b] * wi; val ti = re[b] * wi + im[b] * wr
                    re[b] = re[a] - tr; im[b] = im[a] - ti; re[a] += tr; im[a] += ti
                }
                s += len
            }
            len = len shl 1
        }
    }

    private val srcEnv = HashMap<String, DoubleArray>()
    private val tgtEnv = HashMap<String, DoubleArray>()
    private val hann = DoubleArray(1024) { 0.5 - 0.5 * Math.cos(2 * Math.PI * it / 1024) }
    private val cosN = DoubleArray(512) { Math.cos(2 * Math.PI * it / 1024) }
    private val sinN = DoubleArray(512) { -Math.sin(2 * Math.PI * it / 1024) }

    /** متوسط طيف الكلام (من غير السكتات) منعّم، باللوغاريتم — null لو العيّنة قصيرة */
    private fun envelope(x: FloatArray): DoubleArray? {
        if (x.size < 1024 * 4) return null
        var all = 0.0
        for (v in x) all += v * v
        val floor = 0.1 * all / x.size
        val sum = DoubleArray(513)
        val re = DoubleArray(1024); val im = DoubleArray(1024)
        var got = 0; var at = 0
        while (at + 1024 <= x.size) {
            var e = 0.0
            for (i in 0 until 1024) { val v = x[at + i].toDouble(); e += v * v; re[i] = v * hann[i]; im[i] = 0.0 }
            if (e / 1024 > floor) {
                fft(re, im, cosN, sinN)
                for (k in 0 until 513) sum[k] += Math.sqrt(re[k] * re[k] + im[k] * im[k])
                got++
            }
            at += 512
        }
        if (got < 8) return null
        val lg = DoubleArray(513) { Math.log(sum[it] / got + 1e-6) }
        return DoubleArray(513) { k ->
            var t = 0.0; var n = 0
            for (i in maxOf(0, k - 8)..minOf(512, k + 8)) { t += lg[i]; n++ }
            t / n
        }
    }

    /** «أسرع»: بيقرّب لون الصوت (توزيع الترددات) من صوت المتكلم — بيبدّل ملف الجملة. false = اتساب زي ما هو */
    @Synchronized fun morphFast(file: File, ref: FloatArray, voiceKey: String, spkKey: String): Boolean {
        return try {
            val (pcm, rate) = read(file) ?: return false
            val src = srcEnv[voiceKey] ?: envelope(pcm)?.also { if (pcm.size > rate * 2) srcEnv[voiceKey] = it } ?: return false
            val tk = spkKey + ":" + ref.size + ":" + rate
            val tgt = tgtEnv[tk] ?: envelope(resample(ref, 16000, rate))?.also { tgtEnv[tk] = it } ?: return false
            // العيّنة 16k: فوق 7000 هرتز مفيش معلومة، فبنسيبها زي ما هي
            val hz = DoubleArray(513) { it * rate / 1024.0 }
            val d = DoubleArray(513) { (tgt[it] - src[it]) * 0.7 }
            var mean = 0.0; var n = 0
            for (k in 0 until 513) if (hz[k] >= 100 && hz[k] <= 7000) { mean += d[k]; n++ }
            if (n == 0) return false
            mean /= n
            val gain = DoubleArray(513) { if (hz[it] < 80 || hz[it] > 7000) 1.0 else Math.exp((d[it] - mean).coerceIn(-1.0, 1.0)) }
            val y = FloatArray(pcm.size + 2048)
            pcm.copyInto(y, 1024)
            val out = DoubleArray(y.size); val norm = DoubleArray(y.size)
            val re = DoubleArray(1024); val im = DoubleArray(1024)
            var at = 0
            while (at + 1024 <= y.size) {
                for (i in 0 until 1024) { re[i] = y[at + i] * hann[i]; im[i] = 0.0 }
                fft(re, im, cosN, sinN)
                for (k in 0 until 1024) { val g = gain[if (k <= 512) k else 1024 - k]; re[k] *= g; im[k] *= -g }
                fft(re, im, cosN, sinN)   // عكسي بالمرافق
                for (i in 0 until 1024) { out[at + i] += re[i] / 1024 * hann[i]; norm[at + i] += hann[i] * hann[i] }
                at += 256
            }
            val res = FloatArray(pcm.size) { val i = it + 1024; (if (norm[i] > 1e-6) out[i] / norm[i] else 0.0).toFloat() }
            var a = 0.0; var b = 0.0; var peak = 0f
            for (i in res.indices) { a += pcm[i] * pcm[i]; b += res[i] * res[i]; peak = maxOf(peak, Math.abs(res[i])) }
            if (b <= 0.0 || peak <= 0f) return false
            val k = minOf(Math.sqrt(a / b).toFloat(), 0.98f / peak)
            for (i in res.indices) res[i] *= k
            DubWav.write(file, res, rate)
        } catch (e: Throwable) { LogStore.err("Dub:morphFast", e); false }
    }

    /** الاتنين شغالين من نفسهم: الموديلات الناقصة بتنزل لوحدها على الواي فاي بس */
    fun autoFetch(c: android.content.Context) {
        try {
            if (!DubSet.diar()) return
            val cm = c.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
            if (cm.isActiveNetworkMetered) return
            val ids = LinkedHashSet<String>()
            if (ToolBox.diaWhyNot().isNotEmpty()) { ids.add(SensePlug.LIBS_ID); ids.add(ToolBox.DIA_ID) }
            if (DubSet.morphMode() == DubSet.MORPH_ACC && !ready()) { ids.add(DubModels.LIBS_ID); ids.add(ID) }
            if (!DubGender.ready()) { ids.add(DubModels.LIBS_ID); ids.add(DubGender.ID) }   // (v2241)
            for (id in ids) {
                val e = ModelDl.byId(id) ?: continue
                if (ModelDl.isReady(id) || ModelDl.state(id).paused) continue
                LogStore.add("🎭 دبلجة: بينزّل لمطابقة الصوت · " + id)
                ModelDl.start(e)
            }
        } catch (e: Throwable) { LogStore.err("Dub:fetch", e) }
    }

    private fun embed(s: Array<FloatArray>): FloatArray? {
        val flat = FloatArray(s.size * 513)
        for (t in s.indices) s[t].copyInto(flat, t * 513)
        return ToneLib.nEmbed(enc, flat, s.size)
    }

    /** بيبدّل ملف الجملة بنفس الكلام بلون صوت [ref] (مونو 16k). false = الملف اتساب زي ما هو */
    @Synchronized fun morph(file: File, ref: FloatArray, voiceKey: String, spkKey: String): Boolean {
        return try {
            if (!open()) return false
            val (pcm, rate) = read(file) ?: return false
            val s = spec(resample(pcm, rate, RATE)) ?: return false
            val src = srcCache[voiceKey] ?: embed(s)?.also { if (s.size > 150) srcCache[voiceKey] = it } ?: return false
            val tk = spkKey + ":" + ref.size
            val tgt = tgtCache[tk] ?: spec(resample(ref, 16000, RATE))?.let { embed(it) }?.also { tgtCache[tk] = it } ?: return false
            val flat = FloatArray(513 * s.size)
            for (t in s.indices) for (k in 0 until 513) flat[k * s.size + t] = s[t][k]
            val out = ToneLib.nConvert(conv, flat, s.size, src, tgt)
            if (out == null || out.isEmpty()) { LogStore.add("🎭 دبلجة: ✗ " + TvLib.nLastErr().take(120)); return false }
            DubWav.write(file, out, RATE)
        } catch (e: Throwable) { LogStore.err("Dub:morph", e); false }
    }

    /** وسيط طبقة الصوت (هرتز) لملف مولّد — 0 لو مش واضح */
    fun pitchOf(file: File): Int {
        val (pcm, rate) = read(file) ?: return 0
        val x = resample(pcm, rate, 16000)
        val got = ArrayList<Int>()
        val span = 768
        var at = 0
        while (at + 1024 <= x.size && got.size < 40) {
            var e0 = 0.0
            for (i in 0 until span) e0 += x[at + i] * x[at + i]
            if (e0 / span > 0.0001) {
                val c = DoubleArray(229)
                for (lag in 40..228) {
                    var num = 0.0; var el = 0.0
                    for (i in 0 until span) { num += x[at + i] * x[at + i + lag]; el += x[at + i + lag] * x[at + i + lag] }
                    c[lag] = if (el > 0.0) num / Math.sqrt(e0 * el) else 0.0
                }
                var best = 0.0
                for (lag in 41..227) if (c[lag] > best && c[lag] >= c[lag - 1] && c[lag] >= c[lag + 1]) best = c[lag]
                if (best > 0.5) (41..227).firstOrNull { c[it] >= best * 0.9 && c[it] >= c[it - 1] && c[it] >= c[it + 1] }?.let { got.add(16000 / it) }
            }
            at += 1024
        }
        if (got.size < 4) return 0
        got.sort()
        return got[got.size / 2]
    }

    /** معامل تشغيل الطبقة: بحدود ضيقة عشان الصوت ما يبقاش كرتوني */
    fun ratio(target: Int, own: Int): Float {
        if (target <= 0 || own <= 0) return 1f
        val r = target.toFloat() / own
        return if (r < 0.6f || r > 1.6f) 1f else r.coerceIn(0.88f, 1.14f)
    }
}
