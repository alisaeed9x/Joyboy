package com.tttt.subtitler

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * (v2172) تحديد المتكلمين الحقيقي للدبلجة — JOYBOY_DUB_SPEAKERS_PLAN.
 *
 * بيشتغل على الصوت على دفعات (الذاكرة ثابتة مهما طال الفيديو). وعشان رقم المتكلم يفضل ثابت بين الدفعات:
 * قدّام كل دفعة بنلزق «عيّنة» قصيرة من كل متكلم اتعرف قبل كده؛ اللي يتجمّع مع العيّنة ياخد نفس هويتها.
 * النتيجة والعيّنات بتتحفظ في مجلد دبلجة الفيديو (بيتمسح بالزرار الأحمر).
 */
class DubDiar(
    private val ctx: Context,
    private val dir: File,
    private val uri: Uri?,
    private val url: String?,
    private val hdr: Map<String, String>
) {
    private class Turn(val s: Double, val e: Double, val spk: String)

    private val lock = Any()
    private val turns = ArrayList<Turn>()
    private val done = HashSet<Int>()
    /** (v2209) دفعات فيها جمل مترجمة مستنية — بتتعمل الأول */
    @Volatile private var wanted: Set<Int> = emptySet()

    fun want(timesMs: List<Pair<Long, Long>>) { wanted = timesMs.map { ((it.first + it.second) / 2000.0 / WIN).toInt() }.toSet() }
    private val override_ = HashMap<String, String>()   // رقم الجملة ← متكلم (فصل يدوي)
    private val alias = HashMap<String, String>()       // متكلم ← متكلم (دمج يدوي)
    private var next = 1
    private val env = HashMap<Int, IntArray>()   // (v2194) دفعة ← علو الصوت كل ١٠٠ مللي (×10000)
    private var median = 0
    private val f0 = HashMap<String, ArrayList<Int>>()   // (v2194) متكلم ← طبقة صوت مقاطعه (هرتز)
    /** (v2194) العلو متقاس على الكلام المعزول (من غير موسيقى)؟ */
    @Volatile var isolated = false
        private set
    @Volatile private var total = 0                     // عدد الدفعات (0 = لسه ما اتحسبش)
    @Volatile var active = true
        private set
    @Volatile var note = "بيجهّز"
        private set

    init { load() }

    /** الدفعة اللي فيها الجملة دي خلصت؟ */
    fun covered(startMs: Long, endMs: Long): Boolean {
        val w = ((startMs + endMs) / 2000.0 / WIN).toInt()
        return synchronized(lock) { done.contains(w) || (total > 0 && w >= total) }
    }

    /** المتكلم الأكتر تقاطعًا مع الجملة، وإلا الأقرب في حدود ٣ ثواني (جملة قصيرة/واطية) */
    fun speakerFor(segId: String, startMs: Long, endMs: Long): String? = synchronized(lock) {
        override_[segId]?.let { return@synchronized resolveAlias(it) }
        val a = startMs / 1000.0
        val b = endMs / 1000.0
        val ov = HashMap<String, Double>()
        for (t in turns) {
            val o = minOf(b, t.e) - maxOf(a, t.s)
            if (o > 0.0) ov[t.spk] = (ov[t.spk] ?: 0.0) + o
        }
        val best = ov.entries.maxByOrNull { it.value }?.key
            ?: turns.minByOrNull { gap(a, b, it) }?.takeIf { gap(a, b, it) <= 3.0 }?.spk
        best?.let { resolveAlias(it) }
    }

    /** (v2194) علو الأصل في وقت الجملة مقارنة بمتوسط الكلام في الفيديو. 1 = عادي أو مش معروف */
    fun loudness(startMs: Long, endMs: Long): Float = synchronized(lock) {
        if (median <= 0) return@synchronized 1f
        var sum = 0.0; var n = 0
        for (i in (startMs / 100L).toInt()..(endMs / 100L).toInt()) {
            val v = env[i / PER_WIN]?.getOrNull(i % PER_WIN) ?: continue
            if (v > median / 4) { sum += v; n++ }   // السكوت ما يتحسبش
        }
        if (n == 0) 1f else (sum / n / median).toFloat()
    }

    private fun measure(w: Int, body: FloatArray) {
        val step = SR / 10
        val out = IntArray(body.size / step) { k ->
            var acc = 0.0
            for (i in k * step until (k + 1) * step) acc += body[i] * body[i]
            (kotlin.math.sqrt(acc / step) * 10000).toInt()
        }
        synchronized(lock) { env[w] = out; updateMedian() }
    }

    private fun updateMedian() {
        val all = env.values.flatMap { a -> a.filter { it > 50 } }.sorted()
        median = if (all.isEmpty()) 0 else all[all.size / 2]
    }

    /** (v2235) وسيط طبقة المتكلم (هرتز) — 0 لو العينات قليلة */
    fun pitchOf(spk: String): Int = synchronized(lock) {
        val all = f0.entries.filter { resolveAlias(it.key) == spk }.flatMap { it.value }.sorted()
        if (all.size < 5) 0 else all[all.size / 2]
    }

    /** (v2235) عيّنة صوت المتكلم (مونو 16k) — null لو لسه ما اتحفظتش */
    fun refOf(spk: String): FloatArray? = synchronized(lock) { readRef(resolveAlias(spk)) }

    /** (v2194) النوع من طبقة الصوت: "f" / "m"، وفاضي لو مش واضح (الحكم ساعتها للترجمة) */
    fun genderOf(spk: String): String = synchronized(lock) {
        val all = f0.entries.filter { resolveAlias(it.key) == spk }.flatMap { it.value }.sorted()
        if (all.size < 5) "" else all[all.size / 2].let { if (it > 175) "f" else if (it < 150) "m" else "" }
    }

    /** (v2241) طبقة واضحة جدًا بس (بعيدة عن منطقة اللخبطة) — بتكسب رأي المترجم */
    fun sureGenderOf(spk: String): String = synchronized(lock) {
        val all = f0.entries.filter { resolveAlias(it.key) == spk }.flatMap { it.value }.sorted()
        if (all.size < 10) "" else all[all.size / 2].let { if (it >= 200) "f" else if (it <= 130) "m" else "" }
    }

    /** طبقة الصوت بالارتباط الذاتي على شرايح ٦٤ مللي (٧٠–٤٠٠ هرتز). بنقيس لحد ٢٠ شريحة من المقطع */
    private fun pitches(x: FloatArray, a: Int, b: Int): List<Int> {
        val out = ArrayList<Int>()
        val size = 1024; val span = 768
        var at = a
        while (at + size <= b && out.size < 20) {
            var e0 = 0.0
            for (i in 0 until span) e0 += x[at + i] * x[at + i]
            if (e0 / span > 0.0001) {
                val c = DoubleArray(229)
                for (lag in 40..228) {
                    var num = 0.0; var el = 0.0
                    for (i in 0 until span) { num += x[at + i] * x[at + i + lag]; el += x[at + i + lag] * x[at + i + lag] }
                    c[lag] = if (el > 0.0) num / kotlin.math.sqrt(e0 * el) else 0.0
                }
                var best = 0.0
                for (lag in 41..227) if (c[lag] > best && c[lag] >= c[lag - 1] && c[lag] >= c[lag + 1]) best = c[lag]
                // أول قمة قريبة من الأعلى = الطبقة الأساسية (مش نصها)
                if (best > 0.5) (41..227).firstOrNull { c[it] >= best * 0.9 && c[it] >= c[it - 1] && c[it] >= c[it + 1] }?.let { out.add(SR / it) }
            }
            at += size
        }
        return out
    }

    private fun gap(a: Double, b: Double, t: Turn): Double = maxOf(t.s - b, a - t.e, 0.0)

    private fun resolveAlias(id: String): String {
        var x = id
        var n = 0
        while (n < 8) { x = alias[x] ?: break; n++ }
        return x
    }

    fun merge(from: String, into: String) {
        synchronized(lock) { if (from != into) { alias.remove(into); alias[from] = into; save() } }
    }

    fun override(segIds: List<String>, spk: String) {
        synchronized(lock) { for (s in segIds) override_[s] = spk; save() }
    }

    // ═══════════════════ التشغيل ═══════════════════
    /** خيط خلفي: بيمشي على الدفعات بادئًا من موضع التشغيل. vocals = الكلام المعزول لو الفصل نفع */
    fun run(alive: () -> Boolean, posMs: () -> Long, vocals: File?, log: (String) -> Unit) {
        try {
            val why = ToolBox.diaWhyNot()
            if (why.isNotEmpty()) { fail(why, log); return }
            val voc = vocals?.takeIf { it.isFile && it.length() > 1024L }
            isolated = voc != null
            val dur = if (voc != null) wavDuration(voc) else mediaDuration()
            if (dur <= 0.0) { fail("مش قادر أقرا صوت الفيديو", log); return }
            total = kotlin.math.ceil(dur / WIN).toInt().coerceAtLeast(1)
            log("تحديد المتكلمين: " + total + " دفعة · " + (if (voc != null) "على الكلام المعزول" else "على صوت الفيديو"))
            var errors = 0
            val began = System.currentTimeMillis()
            log("موديل البصمة: " + ToolBox.diaEmbActive())
            while (alive()) {
                val cur = (posMs() / 1000.0 / WIN).toInt().coerceIn(0, total - 1)
                val w = synchronized(lock) {
                    (cur until total).firstOrNull { it in wanted && !done.contains(it) }
                        ?: (cur until total).firstOrNull { !done.contains(it) } ?: (0 until cur).firstOrNull { !done.contains(it) }
                } ?: break
                val t0 = System.currentTimeMillis()
                log("تحديد المتكلمين: بدأ دفعة " + (w + 1) + "/" + total)
                try {
                    window(w, dur, voc, log)
                    errors = 0
                    log("تحديد المتكلمين: دفعة " + (w + 1) + "/" + total + " · " + (System.currentTimeMillis() - t0) / 1000 + "ث")
                } catch (e: Throwable) {
                    LogStore.err("Dub:diar", e)
                    errors++
                    log("تحديد المتكلمين: ✗ " + (e.message ?: e.javaClass.simpleName).take(90))
                    // مرتين ورا بعض = مش هينفع على الفيديو ده؛ مانعلّقش الدبلجة
                    if (errors >= 2) { fail("الموديل فشل على الصوت ده", log); return }
                }
                note = "متكلمين " + synchronized(lock) { done.size } + "/" + total
            }
            // للمقارنة بين الموديلات
            log("تحديد المتكلمين: " + ToolBox.diaEmbActive() + " · " + synchronized(lock) { turns.map { resolveAlias(it.spk) }.toSet().size } +
                " متكلم · " + (System.currentTimeMillis() - began) / 1000 + "ث")
        } catch (e: Throwable) {
            LogStore.err("Dub:diar", e)
            fail((e.message ?: e.javaClass.simpleName).take(90), log)
        }
    }

    private fun fail(why: String, log: (String) -> Unit) {
        active = false
        note = why
        log("تحديد المتكلمين مش متاح (" + why + ") — بكمّل بالاسم/راجل وست")
    }

    private fun window(w: Int, dur: Double, voc: File?, log: (String) -> Unit) {
        val from = w * WIN
        val to = minOf(dur, from + WIN)
        val body = if (to - from < 1.0) FloatArray(0) else if (voc != null) readWav(voc, from, to) else readMedia(from, to)
        if (body.size < SR) { synchronized(lock) { done.add(w); save() }; return }
        measure(w, body)

        // العيّنات المحفوظة قدّام الدفعة
        val refs = ArrayList<Pair<String, FloatArray>>()
        val ids = synchronized(lock) { turns.map { it.spk }.distinct() }
        for (id in ids.take(12)) readRef(id)?.let { refs.add(id to it) }
        val ranges = ArrayList<Triple<String, Double, Double>>()
        var head = 0
        for ((id, pcm) in refs) { ranges.add(Triple(id, head.toDouble() / SR, (head + pcm.size).toDouble() / SR)); head += pcm.size + SR }
        val all = FloatArray(head + body.size)
        var p = 0
        for ((_, pcm) in refs) { System.arraycopy(pcm, 0, all, p, pcm.size); p += pcm.size + SR }
        System.arraycopy(body, 0, all, head, body.size)

        val raw = ToolBox.diaRun(all) ?: throw IllegalStateException("محرك المتكلمين مااشتغلش")
        val rows = raw.split("\n").drop(1).mapNotNull { ln ->
            val c = ln.split("\t")
            if (c.size < 3) return@mapNotNull null
            val s = c[0].toDoubleOrNull() ?: return@mapNotNull null
            val e = c[1].toDoubleOrNull() ?: return@mapNotNull null
            Triple(s, e, c[2].trim().toIntOrNull() ?: return@mapNotNull null)
        }
        val headSec = head.toDouble() / SR

        // كل رقم محلي ← هوية العيّنة اللي متقاطع معاها أكتر
        val map = HashMap<Int, String>()
        for (local in rows.map { it.third }.distinct()) {
            var best = ""
            var bestOv = 0.8
            for ((id, a, b) in ranges) {
                var o = 0.0
                for (r in rows) if (r.third == local) o += maxOf(0.0, minOf(b, r.second) - maxOf(a, r.first))
                if (o > bestOv) { bestOv = o; best = id }
            }
            if (best.isNotEmpty()) map[local] = best
        }

        synchronized(lock) {
            val inBody = rows.filter { it.second > headSec + 0.1 }
                .map { Triple(maxOf(0.0, it.first - headSec) + from, it.second - headSec + from, it.third) }
            val talk = HashMap<Int, Double>()
            for (r in inBody) talk[r.third] = (talk[r.third] ?: 0.0) + (r.second - r.first)
            // الأطول كلامًا الأول عشان ياخد الأرقام الصغيرة
            for (local in talk.keys.sortedByDescending { talk[it] ?: 0.0 }) {
                if (map.containsKey(local)) continue
                if ((talk[local] ?: 0.0) >= MIN_NEW) { map[local] = "dia" + next; next++ }
            }
            for (r in inBody) {
                // كلام قصير جدًا من غير هوية: يروح لأقرب جار بدل ما يبقى شخصية جديدة
                val id = map[r.third]
                    ?: inBody.filter { map.containsKey(it.third) }.minByOrNull { kotlin.math.abs(it.first - r.first) }?.let { map[it.third] }
                    ?: continue
                turns.add(Turn(r.first, r.second, id))
                val list = f0.getOrPut(id) { ArrayList() }
                if (list.size < 80) {
                    val a = ((r.first - from) * SR).toInt().coerceIn(0, body.size)
                    list.addAll(pitches(body, a, ((r.second - from) * SR).toInt().coerceIn(a, body.size)))
                }
            }
            done.add(w)
            // عيّنة لكل متكلم جديد (أو عيّنته قصيرة): أطول مقاطعه لحد ٦ ثواني
            for ((local, id) in map) {
                val old = File(dir, refName(id))
                if (old.isFile && old.length() >= SR * 2L * 3L) continue
                val parts = inBody.filter { it.third == local }.sortedByDescending { it.second - it.first }
                val out = ArrayList<Float>()
                for (r in parts) {
                    val a = ((r.first - from) * SR).toInt().coerceIn(0, body.size)
                    val b = ((r.second - from) * SR).toInt().coerceIn(a, body.size)
                    var i = a
                    while (i < b && out.size < SR * 6) { out.add(body[i]); i++ }
                    if (out.size >= SR * 6) break
                }
                if (out.size >= SR) writeRef(id, out)
            }
            save()
        }
    }

    // ═══════════════════ قراءة الصوت (مونو 16k) ═══════════════════
    private fun openExtractor(): MediaExtractor {
        val ex = MediaExtractor()
        try {
            val u = uri
            if (u != null && !u.toString().startsWith("http")) ex.setDataSource(ctx, u, null)
            else ex.setDataSource(url ?: u?.toString() ?: throw IllegalStateException("مفيش مصدر للصوت"), hdr)
        } catch (e: Throwable) {
            try { ex.release() } catch (_: Throwable) {}
            throw e
        }
        return ex
    }

    private fun mediaDuration(): Double {
        val ex = openExtractor()
        return try {
            val f = ex.getTrackFormat(Tracks.pick(ex, 0) {})
            if (f.containsKey(MediaFormat.KEY_DURATION)) f.getLong(MediaFormat.KEY_DURATION) / 1_000_000.0 else 0.0
        } finally { try { ex.release() } catch (_: Throwable) {} }
    }

    private fun readMedia(from: Double, to: Double): FloatArray {
        val ex = openExtractor()
        return try {
            val ti = Tracks.pick(ex, 0) {}
            val fmt = ex.getTrackFormat(ti)
            ex.selectTrack(ti)
            val a = (from * 1_000_000).toLong()
            val b = (to * 1_000_000).toLong()
            ex.seekTo(a, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            val sink = PcmSink(to - from + 2.0, SR)
            Decoder.decode(ex, fmt, a, b, sink)
            floats(sink.finish(from).bytes)
        } finally { try { ex.release() } catch (_: Throwable) {} }
    }

    private fun wavRate(f: File): Int = RandomAccessFile(f, "r").use { r ->
        val h = ByteArray(44); r.readFully(h)
        ByteBuffer.wrap(h).order(ByteOrder.LITTLE_ENDIAN).getInt(24)
    }

    /** vocals.wav بتاع DubSep: PCM16 ستيريو بهيدر ٤٤ بايت */
    private fun wavDuration(f: File): Double {
        val rate = wavRate(f)
        return if (rate <= 0) 0.0 else (f.length() - 44L) / (rate * 4.0)
    }

    private fun readWav(f: File, from: Double, to: Double): FloatArray {
        val rate = wavRate(f)
        val sink = PcmSink(to - from + 2.0, SR)
        RandomAccessFile(f, "r").use { r ->
            var pos = 44L + (from * rate).toLong() * 4L
            val end = minOf(f.length(), 44L + (to * rate).toLong() * 4L)
            r.seek(pos)
            val buf = ByteArray(1 shl 16)
            var fed = 0L
            while (pos < end) {
                val n = minOf(buf.size.toLong(), end - pos).toInt() / 4 * 4
                if (n <= 0) break
                r.readFully(buf, 0, n)
                val sh = ShortArray(n / 2)
                ByteBuffer.wrap(buf, 0, n).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(sh)
                sink.addShorts(sh, 2, rate, fed * 1_000_000L / rate, 0L, Long.MAX_VALUE / 2)
                fed += n / 4
                pos += n
            }
        }
        return floats(sink.finish(from).bytes)
    }

    private fun floats(wav: ByteArray): FloatArray {
        if (wav.size <= 44) return FloatArray(0)
        val bb = ByteBuffer.wrap(wav, 44, wav.size - 44).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        return FloatArray(bb.remaining()) { bb.get(it) / 32768f }
    }

    // ═══════════════════ الحفظ ═══════════════════
    private fun refName(id: String) = "ref_" + id.filter { it.isLetterOrDigit() || it == '-' } + ".pcm"

    private fun readRef(id: String): FloatArray? = try {
        val f = File(dir, refName(id))
        if (!f.isFile) null else {
            val bb = ByteBuffer.wrap(f.readBytes()).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
            FloatArray(bb.remaining()) { bb.get(it) / 32768f }
        }
    } catch (_: Throwable) { null }

    private fun writeRef(id: String, pcm: List<Float>) {
        try {
            val bb = ByteBuffer.allocate(pcm.size * 2).order(ByteOrder.LITTLE_ENDIAN)
            for (v in pcm) bb.putShort((v.coerceIn(-1f, 1f) * 32767f).toInt().toShort())
            File(dir, refName(id)).writeBytes(bb.array())
        } catch (e: Throwable) { LogStore.err("Dub:ref", e) }
    }

    private fun load() {
        try {
            val f = File(dir, FILE)
            if (!f.isFile) return
            val o = JSONObject(f.readText())
            // (v2192) الموديل اتغيّر: نتيجة الموديل القديم ماتنفعش — نحلّل من الأول
            if (o.optString("emb", "wespeaker") != ToolBox.diaEmbActive()) {
                dir.listFiles()?.forEach { if (it.name.startsWith("ref_") && it.name.endsWith(".pcm")) it.delete() }
                return
            }
            next = o.optInt("next", 1)
            o.optJSONArray("done")?.let { a -> for (i in 0 until a.length()) done.add(a.getInt(i)) }
            o.optJSONArray("turns")?.let { a ->
                for (i in 0 until a.length()) { val t = a.getJSONArray(i); turns.add(Turn(t.getDouble(0), t.getDouble(1), t.getString(2))) }
            }
            o.optJSONObject("ov")?.let { m -> for (k in m.keys()) override_[k] = m.getString(k) }
            o.optJSONObject("env")?.let { m -> for (k in m.keys()) { val a = m.getJSONArray(k); env[k.toInt()] = IntArray(a.length()) { a.getInt(it) } } }
            updateMedian()
            o.optJSONObject("f0")?.let { m -> for (k in m.keys()) { val a = m.getJSONArray(k); f0[k] = ArrayList(List(a.length()) { a.getInt(it) }) } }
            o.optJSONObject("alias")?.let { m -> for (k in m.keys()) alias[k] = m.getString(k) }
        } catch (e: Throwable) { LogStore.err("Dub:diarLoad", e) }
    }

    private fun save() {
        try {
            val o = JSONObject().put("next", next).put("emb", ToolBox.diaEmbActive())
            o.put("done", JSONArray().apply { for (d in done) put(d) })
            o.put("turns", JSONArray().apply { for (t in turns) put(JSONArray().put(t.s).put(t.e).put(t.spk)) })
            o.put("ov", JSONObject().apply { for ((k, v) in override_) put(k, v) })
            o.put("env", JSONObject().apply { for ((k, v) in env) put(k.toString(), JSONArray().apply { for (x in v) put(x) }) })
            o.put("f0", JSONObject().apply { for ((k, v) in f0) put(k, JSONArray().apply { for (x in v) put(x) }) })
            o.put("alias", JSONObject().apply { for ((k, v) in alias) put(k, v) })
            File(dir, FILE).writeText(o.toString())
        } catch (e: Throwable) { LogStore.err("Dub:diarSave", e) }
    }

    companion object {
        private const val SR = 16000
        private const val WIN = 90.0
        private const val PER_WIN = 900   // ١٠٠ مللي × ٩٠ث
        private const val MIN_NEW = 3.0   // أقل كلام (ثانية) عشان نعتبره شخصية جديدة
        const val FILE = "diar.json"

        /** 🚨 الزرار الأحمر: أي مجلد دبلجة اتلمس في الجلسة دي بيتمسح (صوت مولّد + عيّنات أصوات + فهرس) */
        fun wipeSince(ctx: Context, since: Long) {
            val root = File(ctx.filesDir, "dub")
            for (d in root.listFiles() ?: return) {
                val touched = d.lastModified() >= since || (d.listFiles()?.any { it.lastModified() >= since } == true)
                if (touched) d.deleteRecursively()
            }
        }
    }
}
