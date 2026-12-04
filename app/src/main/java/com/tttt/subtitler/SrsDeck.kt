package com.tttt.subtitler

import android.content.Context
import org.json.JSONObject
import java.io.File

/** (v1653) 🔁 التكرار المتباعد: كل كلمة في دفتر الكلمات ليها مستوى (0-5) وموعد مراجعة —
 *  «عارفها» بيرفع المستوى ويبعّد الموعد (10د ← يوم ← 3 أيام ← أسبوع ← أسبوعين ← شهر)،
 *  «لسه» بيرجعها للمستوى 0 (بعد 10 دقايق). التخزين JSON (srs_deck.json) من غير ما يلمس دفتر الكلمات.
 *  المنطق النقي بيختبره srstest. */
object SrsDeck {
    /** فترات المستويات بالمللي ثانية: بعد «عارفها» على مستوى i ← الموعد بعد INTERVALS[i] */
    val INTERVALS = longArrayOf(10L * 60_000L, 86_400_000L, 3L * 86_400_000L, 7L * 86_400_000L, 14L * 86_400_000L, 30L * 86_400_000L)

    data class State(val level: Int, val due: Long)

    /** الخطوة النقية: عارفها ← مستوى أعلى (حد أقصى 5) وموعد أبعد؛ لسه ← مستوى 0 بعد 10 دقايق */
    fun step(st: State?, known: Boolean, now: Long): State {
        val lvl = if (known) ((st?.level ?: -1) + 1).coerceAtMost(INTERVALS.size - 1) else 0
        return State(lvl, now + INTERVALS[lvl])
    }

    /** الكلمات المستحقة الآن، مرتبة بالأقدم استحقاقًا */
    fun dueWords(m: Map<String, State>, now: Long): List<String> =
        m.filter { it.value.due <= now }.entries.sortedBy { it.value.due }.map { it.key }

    fun dueCount(m: Map<String, State>, now: Long): Int = m.count { it.value.due <= now }

    /** وصف الموعد للعرض: «مستحقة دلوقتي» / «بعد 3 أيام» */
    fun dueLabel(st: State, now: Long): String {
        val d = st.due - now
        if (d <= 0L) return "مستحقة دلوقتي"
        if (d < 3_600_000L) return "بعد " + ((d + 59_999L) / 60_000L) + " دقيقة"
        if (d < 86_400_000L) return "بعد " + ((d + 3_599_999L) / 3_600_000L) + " ساعة"
        return "بعد " + ((d + 86_399_999L) / 86_400_000L) + " يوم"
    }

    fun toJson(m: Map<String, State>): String {
        val root = JSONObject()
        for ((w, st) in m) root.put(w, JSONObject().put("level", st.level).put("due", st.due))
        return root.toString()
    }

    fun fromJson(txt: String): Map<String, State> {
        val out = HashMap<String, State>()
        val root = JSONObject(txt)
        for (k in root.keys()) {
            val o = root.optJSONObject(k) ?: continue
            out[k] = State(o.optInt("level").coerceIn(0, INTERVALS.size - 1), o.optLong("due"))
        }
        return out
    }

    private var loaded = false
    private val map = HashMap<String, State>()
    private fun file(ctx: Context) = File(ctx.filesDir, "srs_deck.json")

    @Synchronized private fun load(ctx: Context) {
        if (loaded) return
        loaded = true
        try { val f = file(ctx); if (f.isFile) map.putAll(fromJson(f.readText(Charsets.UTF_8))) } catch (e: Throwable) { LogStore.err("SrsDeck:load", e) }
    }

    @Synchronized private fun save(ctx: Context) {
        try { file(ctx).writeText(toJson(map), Charsets.UTF_8) } catch (e: Throwable) { LogStore.err("SrsDeck:save", e) }
    }

    /** سجّل نتيجة بطاقة وبيرجع رسالة الموعد الجديد */
    @Synchronized fun mark(ctx: Context, word: String, known: Boolean): String {
        load(ctx)
        val now = System.currentTimeMillis()
        val st = step(map[word], known, now)
        map[word] = st
        save(ctx)
        return dueLabel(st, now)
    }

    @Synchronized fun due(ctx: Context): List<String> { load(ctx); return dueWords(map, System.currentTimeMillis()) }
    @Synchronized fun size(ctx: Context): Int { load(ctx); return map.size }
    @Synchronized fun dueCount(ctx: Context): Int { load(ctx); return dueCount(map, System.currentTimeMillis()) }
    @Synchronized fun clear(ctx: Context) { load(ctx); map.clear(); try { file(ctx).delete() } catch (_: Throwable) {} }
}
