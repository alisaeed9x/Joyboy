package com.tttt.subtitler

import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicInteger

/**
 * (v1415) ماسورة جيميناي: تنفيذ طلبات جيميناي جوه عقد المواسير.
 * بتملك آلية «سريع جيميناي» الحقيقية: تقسيم الباتش (FAST_SPLIT) وسباق المفتاحين —
 * إعدادات الصوت والسرعة دي خاصة بجيميناي بس ومابتتلاقش على ماسورة تانية.
 * المرحلة ج: نقل حرفي من Engine من غير أي تغيير في السلوك؛ المحرك بينادي الماسورة.
 */

/** مش ينفع نقسّم الباتش (مفيش مفتاح تاني/الطول مش مناسب) فنكمل بطلب واحد — اتنقلت من Engine للماسورة */
class NoSplit : Exception()

class GemPipe(
    private val host: Host,
    private val running: () -> Boolean,
    private val pool: () -> Pool,
    private val rr: AtomicInteger,
    private val noteQuota: () -> Unit,
    private val tuning: GemTuning,
    private val streamPrev: (Int, Engine.Prep, StreamSubs, String, Double, Double) -> Unit
) {

    /** (v1419) بلوكات السرعة الثابتة بتاعت ماسورة جيميناي — نسخة خاصة بالماسورة دي بس، مابتتخلطش مع بلوكات محرك تاني */
    val blocks: Map<Pipe.Speed, Set<String>> = mapOf(
        Pipe.Speed.FAST to setOf("light", "race", "tone", "holes", "listen", "ctx"),
        Pipe.Speed.BALANCED to setOf("light", "race", "tone", "holes", "listen", "ctx", "fewshot", "topic", "fidelity", "refine"),
        Pipe.Speed.ACCURATE to setOf("light", "race", "hedge", "cache", "tone", "holes", "listen", "ctx", "fewshot", "topic", "fidelity", "refine", "chars", "pron", "relisten", "cross")
    )

    companion object {
        /** (v1067) سريع جيميناي: طول خطوة التقسيم */
        const val FAST_SPLIT_SECS = 30.0
        /** أول قطعة من الباتش المقسّم */
        const val FAST_FIRST_SECS = 10.0
    }

    fun fastRace(i: Int, p: Engine.Prep, mdl: String, key: String, k2: String, prompt: String, bytes: ByteArray, durSec: Double, tmp: Double, scale: Double): Api.Result {
        val decided = java.util.concurrent.atomic.AtomicBoolean(false)
        val q = java.util.concurrent.LinkedBlockingQueue<Triple<Int, Api.Result?, Throwable?>>()
        val mt = Api.outTokens(durSec)
        host.log("⚡ باتش ${i + 1}: أول خطوات الوضع السريع على مفتاحين مع بعض — الأسرع يكسب")
        Thread {
            try {
                val sc = StreamSubs()
                q.add(Triple(1, Api.generateStream(mdl, key, prompt, bytes, mt, tmp, tuning) { acc -> if (!decided.get()) streamPrev(i, p, sc, acc, scale, 0.0) }, null))
            } catch (e: Throwable) { q.add(Triple(1, null, e)) }
        }.apply { isDaemon = true; name = "fast-race-a" }.start()
        Thread {
            val t0 = System.currentTimeMillis()
            pool().begin(k2)
            try {
                val r = Api.generate(mdl, k2, prompt, bytes, maxTokens = mt, temp = tmp, tuning = tuning)
                pool().end(k2, System.currentTimeMillis() - t0, true)
                q.add(Triple(2, r, null))
            } catch (e: Throwable) {
                pool().end(k2, 0, false)
                if (e is ApiErr && e.code == 429) { noteQuota(); pool().block(k2, 60_000) }
                q.add(Triple(2, null, e))
            }
        }.apply { isDaemon = true; name = "fast-race-b" }.start()
        var errA: Throwable? = null; var errB: Throwable? = null
        var got = 0
        while (got < 2 && running()) {
            val t = q.poll(500, java.util.concurrent.TimeUnit.MILLISECONDS) ?: continue
            got++
            val res = t.second
            if (res != null) {
                decided.set(true)
                if (t.first == 2) host.log("⚡ باتش ${i + 1}: المفتاح التاني رجع الأول")
                return res
            }
            if (t.first == 1) errA = t.third else errB = t.third
        }
        decided.set(true)
        throw (errA ?: errB ?: Exception("الوضع السريع: الطلب اتلغى"))
    }

    /**
     * (v1067) ⚡ الخطوة الأولى (30ث) بتتقسم لطلبين بالتوازي على مفتاحين: أول 10ث + الباقي (مع تداخل 0.5ث عند الحد).
     * كل طلب بالـ stream وبيعرض جمله فورًا في نافذته؛ الرد النهائي بيتدمج (أوقات نسبة لأول الباتش بعد إرجاع التسريع) وبيتطبّق مرة واحدة.
     * NoSplit = مش ينفع نقسّم (مفتاح تاني/طول) فنكمل بطلب واحد.
     */
    fun fastSplit(i: Int, p: Engine.Prep, mdl: String, key: String, promptFor: (Double) -> String, w: WavChunk, tmp: Double, spd: Double): Api.Result {
        val k2 = pool().pickFree(key, rr.getAndIncrement())?.takeIf { it != key } ?: throw NoSplit()
        val total = w.durSec
        val spAbs = maxOf(p.rawStart, w.startSec) + FAST_FIRST_SECS
        val sp = spAbs - w.startSec
        val ov = 0.5
        if (sp < 3.0 || sp > total - 4.0) throw NoSplit()
        val parts = listOf(
            doubleArrayOf(0.0, minOf(total, sp + ov)),
            doubleArrayOf(sp - ov, total))
        val pws = listOf(Engine.Prep(w, p.rawStart, spAbs), Engine.Prep(w, spAbs, p.rawEnd))
        val res = arrayOfNulls<Api.Result>(2); val err = arrayOfNulls<Throwable>(2)
        val latch = java.util.concurrent.CountDownLatch(2)
        host.log("⚡ باتش ${i + 1}: الخطوة الأولى طلبين بالتوازي (${"%.0f".format(sp)}ث + ${"%.0f".format(total - sp)}ث) على مفتاحين")
        for (ix in 0..1) {
            val k = if (ix == 0) key else k2
            Thread {
                val t0 = System.currentTimeMillis()
                if (ix == 1) pool().begin(k)
                try {
                    val a = parts[ix]; val dur = a[1] - a[0]
                    var bs = AudioTools.cut(w.bytes, a[0], a[1])
                    if (spd > 1.0) bs = try { AudioTools.speedUp(bs, spd) } catch (_: Throwable) { bs }
                    val sc = StreamSubs()
                    res[ix] = Api.generateStream(mdl, k, promptFor(dur / spd), bs, Api.outTokens(dur), tmp, tuning) { acc -> streamPrev(i, pws[ix], sc, acc, spd, a[0]) }
                    if (ix == 1) pool().end(k, System.currentTimeMillis() - t0, true)
                } catch (e: Throwable) {
                    if (ix == 1) { pool().end(k, 0, false); if (e is ApiErr && e.code == 429) { noteQuota(); pool().block(k, 60_000) } }
                    err[ix] = e
                } finally { latch.countDown() }
            }.apply { isDaemon = true; name = "fast-split-$ix" }.start()
        }
        while (running() && !latch.await(500, java.util.concurrent.TimeUnit.MILLISECONDS)) { }
        if (!running()) throw Exception("الوضع السريع: اتلغى")
        (err[0] ?: err[1])?.let { e -> throw (err.firstOrNull { it is ApiErr } ?: e) }
        val out = JSONArray(); var lang = ""; var trunc = false
        for (ix in 0..1) {
            val r = res[ix] ?: throw NoSplit()
            if (r.finish == "MAX_TOKENS") trunc = true
            if (r.text.isBlank()) continue
            val j = Parse.json(r.text) ?: throw BadReply("رد Gemini مش JSON صالح")
            if (lang.isEmpty()) lang = j.optString("detected_source_language")
            val arr = j.optJSONArray("subtitles") ?: continue
            for (x in 0 until arr.length()) {
                val o = arr.optJSONObject(x) ?: continue
                val s0 = Parse.sec(o, "start", 0.0) * spd + parts[ix][0]
                val e0 = if (o.has("end")) Parse.sec(o, "end", 0.0) * spd + parts[ix][0] else s0 + 1.0
                if (ix == 0 && s0 >= sp) continue
                if (ix == 1 && s0 < sp) continue
                out.put(JSONObject(o.toString()).put("start", s0).put("end", e0))
            }
        }
        val merged = JSONObject().put("subtitles", out)
        if (lang.isNotEmpty()) merged.put("detected_source_language", lang)
        return Api.Result(merged.toString(), if (trunc) "MAX_TOKENS" else "STOP")
    }
}
