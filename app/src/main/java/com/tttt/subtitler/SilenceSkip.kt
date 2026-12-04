package com.tttt.subtitler

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri

/** (v1610) ⏩ تخطّي الصمت أثناء التشغيل: تحليل VAD للفيديو المحلي في الخلفية (نوافذ ١٢٠ ثانية عشان الذاكرة)،
 *  وأثناء العرض أي فجوة صمت ≥ ٢ ثانية بتتخطّى تلقائيًا. المنطق النقي (gapEnd) من غير أندرويد عشان يتختبر على JVM.
 *  بيستخدم موديل «قص الصمت VAD» من مركز التحميلات (مفيش تنزيل صامت — لازم يكون نازل قبلها). ما اتجرّبش على جهاز. */
object SilenceSkip {
    private val cache = HashMap<String, DoubleArray>()
    @Volatile var busyKey: String? = null
        private set

    fun cached(key: String): DoubleArray? = synchronized(cache) { cache[key] }

    fun clearExcept(key: String?) {
        synchronized(cache) {
            val it = cache.keys.iterator()
            while (it.hasNext()) if (it.next() != key) it.remove()
        }
    }

    /** لو posSec جوه فجوة صمت طولها ≥ minGap (بين آخر كلام وأول كلام جاي): ثانية بداية الكلام الجاي (هدف التخطّي)، وإلا null.
     *  segs أزواج [بداية، نهاية] مرتبة. بنتجاهل أول 0.3ث من كل فجوة عشان منقفزش على وقفة طبيعية بين جملتين. */
    fun gapEnd(segs: DoubleArray, posSec: Double, minGap: Double): Double? {
        if (segs.size < 2) return null
        var prevEnd = segs[1]   // نهاية أول مقطع كلام
        if (posSec < segs[0]) {   // صمت قبل أول كلام خالص
            if (segs[0] >= minGap && posSec >= 0.3) return segs[0]
        }
        if (posSec < prevEnd) return null   // جوه أول كلام
        for (i in 2 until segs.size - 1 step 2) {
            val s = segs[i]; val e = segs[i + 1]
            if (posSec < prevEnd) return null   // جوه كلام
            if (posSec < s) {   // جوه الفجوة [prevEnd, s)
                return if (s - prevEnd >= minGap && posSec >= prevEnd + 0.3) s else null
            }
            prevEnd = e
        }
        return null
    }

    /** نسبة الصمت في الفيديو من المقاطع (للرسالة بعد التحليل) */
    fun silencePct(segs: DoubleArray, durSec: Double): Int {
        if (durSec <= 0.0) return 0
        var speech = 0.0
        for (i in segs.indices step 2) speech += (segs[i + 1] - segs[i]).coerceAtLeast(0.0)
        return ((durSec - speech) / durSec * 100.0).toInt().coerceIn(0, 99)
    }

    /** تحليل كامل في خيط خلفية: فك الصوت على نوافذ ١٢٠ث (تداخل ١ث) + VAD لكل نافذة + دمج المقاطع. done بيتنادى على خيط الخلفية — الواجهة تعمل runOnUiThread. */
    fun scan(ctx: Context, key: String, uri: Uri, log: (String) -> Unit, done: (DoubleArray?, Double) -> Unit) {
        cached(key)?.let { done(it, 0.0); return }
        if (busyKey != null) { log("⏳ فيه تحليل صمت شغال أصلًا"); done(null, 0.0); return }
        busyKey = key
        Thread {
            var ex: MediaExtractor? = null
            try {
                val e = MediaExtractor(); ex = e
                e.setDataSource(ctx, uri, null)
                val tr = try { Tracks.pick(e, 0) { } } catch (x: Throwable) { log("⏩ تخطّي الصمت: " + (x.message ?: "مفيش مسار صوت")); done(null, 0.0); return@Thread }
                val fmt = e.getTrackFormat(tr)
                e.selectTrack(tr)
                val durUs = try { fmt.getLong(MediaFormat.KEY_DURATION) } catch (_: Throwable) { 0L }
                val durSec = if (durUs > 0) durUs / 1_000_000.0 else 0.0
                if (durSec < 30.0) { log("⏩ الفيديو قصير — مفيش صمت يتخطّى"); done(null, durSec); return@Thread }
                val segs = ArrayList<Double>()
                val win = 120.0; val step = 119.0
                var pos = 0.0
                var fail = 0
                while (pos < durSec && fail < 3) {
                    val end = minOf(pos + win, durSec)
                    try {
                        e.seekTo(maxOf(0L, (pos * 1_000_000).toLong()), MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
                        val sink = PcmSink(end - pos + 2.0)
                        Decoder.decode(e, fmt, (pos * 1_000_000).toLong(), (end * 1_000_000).toLong(), sink)
                        if (!sink.isEmpty()) {
                            val pcm = AsrClean.pcm(sink.finish(pos).bytes)
                            val spans = if (pcm != null) ToolBox.vadSegs(pcm) else null
                            if (spans != null) {
                                var i = 0
                                while (i + 1 < spans.size) {
                                    val s = (pos + spans[i] - 0.15).coerceAtLeast(0.0)
                                    val en = pos + spans[i + 1] + 0.15
                                    if (segs.isNotEmpty() && s <= segs[segs.size - 1] + 0.3) segs[segs.size - 1] = maxOf(segs[segs.size - 1], en)
                                    else { segs.add(s); segs.add(en) }
                                    i += 2
                                }
                            }
                        }
                    } catch (x: Throwable) { fail++; log("⏩ نافذة تحليل فشلت (${x.message?.take(60)})") }
                    pos += step
                }
                if (segs.isEmpty()) { log("⏩ التحليل ملقاش كلام واضح"); done(null, durSec); return@Thread }
                val arr = segs.toDoubleArray()
                synchronized(cache) { cache[key] = arr }
                done(arr, durSec)
            } catch (x: Throwable) {
                log("⏩ تحليل الصمت وقف: " + (x.message ?: x.javaClass.simpleName).take(80))
                done(null, 0.0)
            } finally {
                try { ex?.release() } catch (_: Throwable) {}
                busyKey = null
            }
        }.start()
    }
}
