package com.tttt.subtitler

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** (v1614) 📊 إحصائيات المشاهدة: وقت المشاهدة الفعلي (التشغيل شغال بس) بيتجمع لكل يوم ولكل فيديو على الجهاز.
 *  المنطق النقي (التجميع/الأسبوع/التنسيق) بيختبره vidstatstest على JVM. ما اتجرّبش على جهاز. */
object VidStats {
    class Store {
        val days = HashMap<String, Long>()   // yyyy-MM-dd ← ثواني
        val vids = HashMap<String, Long>()   // مفتاح الفيديو ← ثواني
        val titles = HashMap<String, String>()
        val seen = HashMap<String, Long>()   // (v2086) مفتاح الفيديو ← آخر مرة اتشاف (عشان 🚨 تمسح فيديوهات الجلسة)
    }

    private var loaded = false
    private val st = Store()
    private fun file(ctx: Context) = File(ctx.filesDir, "watch_stats.json")

    fun dayKey(cal: Calendar): String = String.format(Locale.US, "%04d-%02d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))

    /** مجموع آخر days يوم منتهي بـ endDay (yyyy-MM-dd) */
    fun spanSec(st: Store, endDay: String, days: Int): Long {
        val cal = Calendar.getInstance()
        try { val p = endDay.split("-"); cal.set(p[0].toInt(), p[1].toInt() - 1, p[2].toInt()) } catch (_: Throwable) { return st.days[endDay] ?: 0L }
        var sum = 0L
        for (i in 0 until days) { sum += st.days[dayKey(cal)] ?: 0L; cal.add(Calendar.DAY_OF_MONTH, -1) }
        return sum
    }

    fun addSec(st: Store, day: String, key: String, title: String, sec: Long) {
        if (sec <= 0) return
        st.days[day] = (st.days[day] ?: 0L) + sec
        st.vids[key] = (st.vids[key] ?: 0L) + sec
        if (title.isNotBlank()) st.titles[key] = title
    }

    /** (v1619) سلسلة آخر days يوم منتهية بـ endDay (الأقدم أولًا): (yyyy-MM-dd، ثواني) */
    fun series(st: Store, endDay: String, days: Int): List<Pair<String, Long>> {
        val cal = Calendar.getInstance()
        try { val p = endDay.split("-"); cal.set(p[0].toInt(), p[1].toInt() - 1, p[2].toInt()) } catch (_: Throwable) { return listOf(endDay to (st.days[endDay] ?: 0L)) }
        val out = ArrayList<Pair<String, Long>>()
        for (i in 0 until days) { val k = dayKey(cal); out.add(0, k to (st.days[k] ?: 0L)); cal.add(Calendar.DAY_OF_MONTH, -1) }
        return out
    }

    /** (v1636) أيام المشاهدة المتتالية المنتهية بـ endDay (لو endDay نفسه صفر بيبدأ العد من اللي قبله — اليوم لسه ماخلصش) */
    fun streak(st: Store, endDay: String): Int {
        val cal = Calendar.getInstance()
        try { val p = endDay.split("-"); cal.set(p[0].toInt(), p[1].toInt() - 1, p[2].toInt()) } catch (_: Throwable) { return 0 }
        if ((st.days[dayKey(cal)] ?: 0L) <= 0L) cal.add(Calendar.DAY_OF_MONTH, -1)
        var n = 0
        while (true) { val k = dayKey(cal); if ((st.days[k] ?: 0L) > 0L) { n++; cal.add(Calendar.DAY_OF_MONTH, -1) } else break }
        return n
    }

    /** أكثر الفيديوهات مشاهدة: (العنوان/المفتاح، الثواني) تنازلي */
    fun topVids(st: Store, n: Int): List<Pair<String, Long>> = st.vids.entries.sortedByDescending { it.value }.take(n).map { (st.titles[it.key]?.takeIf { t -> t.isNotBlank() } ?: it.key.substringAfterLast('/').take(40)) to it.value }

    /** تنسيق مدة: «٢ س ١٥ د» / «٤٥ د» / «٥ د» — أقل من دقيقة «أقل من دقيقة» */
    fun fmtDur(sec: Long): String {
        if (sec < 60) return "أقل من دقيقة"
        val h = sec / 3600; val m = (sec % 3600) / 60
        return if (h > 0) "$h س" + (if (m > 0) " $m د" else "") else "$m د"
    }

    fun toJson(st: Store): String {
        val o = JSONObject()
        val d = JSONObject(); for ((k, v) in st.days) d.put(k, v)
        val v = JSONObject(); for ((k, s) in st.vids) v.put(k, s)
        val t = JSONObject(); for ((k, s) in st.titles) t.put(k, s)
        o.put("days", d).put("vids", v).put("titles", t)
        if (st.seen.isNotEmpty()) { val sn = JSONObject(); for ((k, s) in st.seen) sn.put(k, s); o.put("seen", sn) }
        return o.toString()
    }

    fun fromJson(txt: String, st: Store) {
        val o = JSONObject(txt)
        val d = o.optJSONObject("days"); if (d != null) for (k in d.keys()) st.days[k] = d.optLong(k)
        val v = o.optJSONObject("vids"); if (v != null) for (k in v.keys()) st.vids[k] = v.optLong(k)
        val t = o.optJSONObject("titles"); if (t != null) for (k in t.keys()) st.titles[k] = t.optString(k)
        val sn = o.optJSONObject("seen"); if (sn != null) for (k in sn.keys()) st.seen[k] = sn.optLong(k)
    }

    @Synchronized private fun load(ctx: Context) {
        if (loaded) return
        loaded = true
        try { val f = file(ctx); if (f.isFile) fromJson(f.readText(Charsets.UTF_8), st) } catch (e: Throwable) { LogStore.err("VidStats:load", e) }
    }

    @Synchronized fun add(ctx: Context, key: String, title: String, sec: Long) {
        if (sec <= 0) return
        load(ctx)
        addSec(st, dayKey(Calendar.getInstance()), key, title, sec)
        st.seen[key] = System.currentTimeMillis()
        try { file(ctx).writeText(toJson(st), Charsets.UTF_8) } catch (e: Throwable) { LogStore.err("VidStats:save", e) }
    }

    /** (v2086) 🚨: امسح فيديوهات الجلسة (من since) من الإحصائيات — العنوان والمفتاح؛ مجاميع الأيام بتفضل أرقام بس */
    @Synchronized fun wipeSince(ctx: Context, since: Long) {
        load(ctx)
        val ks = st.seen.filter { it.value >= since }.keys.toList()
        if (ks.isEmpty()) return
        for (k in ks) { st.vids.remove(k); st.titles.remove(k); st.seen.remove(k) }
        try { file(ctx).writeText(toJson(st), Charsets.UTF_8) } catch (e: Throwable) { LogStore.err("VidStats:save", e) }
    }

    /** (v1632) مسح إحصائيات المشاهدة كلها */
    @Synchronized fun clear(ctx: Context) {
        load(ctx)
        st.days.clear(); st.vids.clear(); st.titles.clear()
        try { file(ctx).writeText(toJson(st), Charsets.UTF_8) } catch (e: Throwable) { LogStore.err("VidStats:save", e) }
    }

    @Synchronized fun today(ctx: Context): Long { load(ctx); return spanSec(st, dayKey(Calendar.getInstance()), 1) }
    @Synchronized fun week(ctx: Context): Long { load(ctx); return spanSec(st, dayKey(Calendar.getInstance()), 7) }
    @Synchronized fun total(ctx: Context): Long { load(ctx); return st.days.values.sum() }
    @Synchronized fun top(ctx: Context, n: Int): List<Pair<String, Long>> { load(ctx); return topVids(st, n) }
    @Synchronized fun series14(ctx: Context): List<Pair<String, Long>> { load(ctx); return series(st, dayKey(Calendar.getInstance()), 14) }
    @Synchronized fun streakDays(ctx: Context): Int { load(ctx); return streak(st, dayKey(Calendar.getInstance())) }
    @Synchronized fun vidSec(ctx: Context, key: String): Long { load(ctx); return st.vids[key] ?: 0L }
}
