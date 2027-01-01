package com.tttt.subtitler

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

// (v1497) S6: حوض مفاتيح جيميناي (انتقل من Core.kt)
/** (v2217 — بطلب علي) وقت دبلجة جيميناي: نص المفاتيح للصوت والنص التاني للترجمة. القسمة بتتلغي لوحدها بعد دقيقتين من آخر جملة */
object DubKeySplit {
    @Volatile private var keys: Set<String> = emptySet()
    @Volatile private var until = 0L
    fun use(voiceKeys: Set<String>) { keys = voiceKeys; until = System.currentTimeMillis() + 120_000L }
    fun voice(): Set<String> = if (System.currentTimeMillis() < until) keys else emptySet()
}

// ===== مفاتيح Gemini: أساسية + احتياطية، وتعطيل مؤقت عند 429/403 =====
class Pool(private val c: Conf) {
    private val until = HashMap<String, Long>()
    var streak = 0
    /** 25% من المفاتيح الأساسية (لو 3 أو أكتر) "مراقبين": لسدّ الفجوات وكاحتياط كوتة (زي الأصل) */
    private val watchN = 0   // كل المفاتيح أساسية: كل مفتاح بيترجم باتش في نفس الوقت
    val mains: List<String> = c.keys.dropLast(watchN)
    val watchers: List<String> = c.keys.takeLast(watchN)
    /** أقصى عدد طلبات ترجمة متوازية */
    /** (v158) الاحتياطي = المفاتيح الاحتياطية + المنقّحين — (v1530) مفيش مفاتيح بصري منفصلة بعد توحيد المفاتيح */
    private fun bk(): List<String> = (c.backup + c.refine).distinct()
    /** (v158) مفتاح التنقيح بيترجم زي الأساسي، ولما التنقيح يجي دوره بيتشال من الترجمة لحد ما يخلص وبعدين يرجع يترجم */
    private val refBusy = HashSet<String>()
    @Synchronized fun loadOf(k: String): Int = load[k] ?: 0
    @Synchronized fun refineBegin(k: String) { refBusy.add(k) }
    @Synchronized fun refineEnd(k: String) { refBusy.remove(k) }
    fun capacity(perKey: Int): Int = maxOf(1, (if (mains.isNotEmpty()) (mains + c.refine + bk()).distinct().size else bk().size) * perKey.coerceIn(1, 4))   // (v459) الاحتياطي بيتحسب في التوازي: كل مفتاح متاح ليه باتش
    @Synchronized fun ok(k: String) = (until[k] ?: 0L) < System.currentTimeMillis()
    @Synchronized fun block(k: String, ms: Long) { until[k] = System.currentTimeMillis() + ms }
    @Synchronized fun good(k: String) {
        until.remove(k)
        streak = 0
        lastOk[k] = true
    }
    @Synchronized fun clear() { until.clear() }
    fun count() = all().size
    fun all(): List<String> = (c.keys + bk()).distinct()
    /** (v2217) مفاتيح الترجمة: من غير مفاتيح الصوت، إلا لو مفاتيح الترجمة كلها متعطلة */
    private fun trMains(): List<String> {
        val v = DubKeySplit.voice()
        val t = mains.filter { it !in v }
        return if (t.any { ok(it) }) t else mains
    }
    @Synchronized fun pick(avoid: String?, rr: Int): String? {
        val act = trMains().filter { it != avoid && ok(it) }
        if (act.isNotEmpty()) {
            // (v469) ترتيب بوعي بالزمن داخل نفس مجموعة الأساسيين بس (الأدوار والـ 75/25 ما بتتغيّرش): الاختيار من الأسرع، والتدوير بين المتقاربين في الزمن
            val known = lat.values
            val avg = if (known.isEmpty()) 0.0 else known.average()
            fun latOf(k: String) = lat[k] ?: avg
            val minLat = act.minOf { latOf(it) }
            val near = act.filter { latOf(it) <= minLat * 1.25 + 500.0 }
            return near[Math.floorMod(rr, near.size)]
        }
        watchers.firstOrNull { it != avoid && ok(it) }?.let { return it }
        return bk().firstOrNull { it != avoid && ok(it) }
    }
    /** (v469) آخر زمن استجابة معروف للمفتاح (المتوسط المتحرك من end) — ‎-1 لو لسه ما اتقاسش */
    @Synchronized fun latencyOf(k: String): Double = lat[k] ?: -1.0
    /** طلبات شغالة دلوقتي على كل مفتاح + متوسط زمن الرد (ms): بنوزّع الباتشات على المفتاح الفاضي/الأسرع بدل التبادل الأعمى (التبادل كان بيحبس الباتشات الزوجية على المفتاح البطيء) */
    private val load = HashMap<String, Int>()
    private val lat = HashMap<String, Double>()
    /** (v1114) FIX 5: آخر نتيجة لكل مفتاح — true = آخر رد صالح، false = آخر رد فاشل/فاضي/فاسد، null = لسه ما اتستخدمش */
    private val lastOk = HashMap<String, Boolean>()
    /** (v151) حجز مفتاح لباتش قبل ما يبدأ فعلًا (فك الصوت بياخد وقت): من غير الحجز باتشين ممكن يشوفوا نفس المفتاح فاضي ويتحطوا عليه سوا */
    private val rsv = HashMap<Int, String>()
    private fun used(k: String): Int = (load[k] ?: 0) + rsv.values.count { it == k }
    @Synchronized fun unreserve(i: Int) { rsv.remove(i) }
    /** أقرب مفتاح فاضي فعلًا (مفيش عليه باتش شغال ولا محجوز لحد perKey) — بيحجزه للباتش i. null = كل المفاتيح مشغولة أو معطلة. مفتاح avoid مستبعد. */
    @Synchronized fun pickIdle(i: Int, avoid: String?, perKey: Int): String? {
        rsv.remove(i)
        fun free(l: List<String>) = l.filter { it != avoid && ok(it) && it !in refBusy && used(it) < perKey }
        val g = free(trMains()).ifEmpty { free(watchers) }.ifEmpty { free(bk()) }
        if (g.isEmpty()) return null
        val k = g.sortedWith(compareBy<String>({ used(it) }, { lat[it] ?: 0.0 })).first()
        rsv[i] = k; return k
    }
    @Synchronized fun begin(k: String, i: Int = -1) { if (i >= 0) rsv.remove(i); load[k] = (load[k] ?: 0) + 1 }
    @Synchronized fun end(k: String, ms: Long, okReply: Boolean) {
        load[k] = maxOf(0, (load[k] ?: 1) - 1)
        lastOk[k] = okReply
        val v = if (okReply) ms.toDouble() else 45_000.0   // الفشل/الانتهاء بتايم أوت بيأخّر المفتاح في الترتيب
        lat[k] = lat[k]?.let { it * 0.6 + v * 0.4 } ?: v
    }
    /** (v1529) انهاء طلب وقف بسبب فصل نت: بننزّل الحمل بس من غير ما نسجّل فشل ولا عقوبة زمن — النقطة متتحولش حمرا والمفتاح ميتظلمش بعطل مش فيه */
    @Synchronized fun endQuiet(k: String) { load[k] = maxOf(0, (load[k] ?: 1) - 1) }
    /** (v1114) FIX 5: رد فاسد/فاضي بعد ما الـ end سجّل نجاح HTTP — بيصحّح آخر نتيجة للفشل */
    @Synchronized fun markBad(k: String) {
        lastOk[k] = false
    }
    /** (v1114) FIX 5: حالة المفتاح للنقطة — 0 أزرق (فاضي/لسه ما اشتغلش) · 1 أخضر (شغّال أو آخر رد صالح) · 2 أحمر (آخر رد فاشل) · 3 برتقالي (إعادة بعد فشل) */
    private val overAt = HashMap<String, Long>()
    /** (v1304) المفتاح خد 5xx (ضغط على الموديل): النقطة 🟡 بدل الأحمر/البرتقالي لحد أول رد ناجح أو دقيقة */
    @Synchronized fun markOver(k: String) { overAt[k] = System.currentTimeMillis() }
    @Synchronized fun dotState(k: String): Int {
        val busy = (load[k] ?: 0) > 0
        val last = lastOk[k]
        if (last == false && (overAt[k] ?: 0L) > System.currentTimeMillis() - 60_000L) return 4
        if (busy && last == false) return 3
        if (busy) return 1
        if (last == true) return 1
        if (last == false) return 2
        return 0
    }
    /** الأساسي الأقل شغلًا، ولو متساويين الأسرع؛ وبعدين الاحتياطي (نفس ترتيب pick) */
    @Synchronized fun pickFree(avoid: String?, rr: Int): String? {
        val act = trMains().filter { it != avoid && ok(it) }
        if (act.isNotEmpty()) {
            val minLoad = act.minOf { load[it] ?: 0 }
            val free = act.filter { (load[it] ?: 0) == minLoad }
            return free.sortedWith(compareBy<String>({ lat[it] ?: 0.0 }, { Math.floorMod(act.indexOf(it) - rr, act.size) })).first()
        }
        watchers.firstOrNull { it != avoid && ok(it) }?.let { return it }
        return bk().firstOrNull { it != avoid && ok(it) && it !in refBusy } ?: bk().firstOrNull { it != avoid && ok(it) }
    }
    /** كام مفتاح صالح دلوقتي (عشان نعرف نبعت نسخة تانية من باتش اتأخر على مفتاح مختلف) */
    @Synchronized fun usableCount(): Int = all().count { ok(it) }
    @Synchronized fun pickBackup(avoid: String?): String? = bk().firstOrNull { it != avoid && ok(it) }
    /** مفتاح لسدّ فجوة: المراقبين، بعدين الاحتياطي، بعدين الأساسي — من غير المفاتيح المشغولة */
    @Synchronized fun gapKey(busy: Set<String>, rr: Int): String? {
        val pref = (watchers + bk() + mains).distinct().filter { it !in busy && ok(it) }
        return if (pref.isEmpty()) null else pref[Math.floorMod(rr, minOf(pref.size, maxOf(1, watchers.size + bk().size)))]
    }
    /** مفتاح للمهام الجانبية (تحليل/مراجعة): الاحتياطي الأول، وإلا أول أساسي. */
    @Synchronized fun helper(): String? =
        (c.refine + bk()).distinct().firstOrNull { ok(it) } ?: c.keys.firstOrNull { ok(it) } ?: all().firstOrNull()
    @Synchronized fun streakUp(): Int { streak++; return streak }
    fun tail(k: String) = "…" + k.takeLast(4)
}
