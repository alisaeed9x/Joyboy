package com.tttt.subtitler

import java.util.Calendar

/** (v1626) 📈 إحصائيات التعلّم: كلمات الدفتر موزعة على الأيام (بنفس سلسلة v1614/v1619) — المنطق النقي بيختبره learnstatstest. */
object LearnStats {
    /** عدد الكلمات المضافة في كل يوم لآخر days يوم منتهي بـ endDay (الأقدم أولًا) */
    fun wordsByDay(entries: List<WordBook.Entry>, endDay: String, days: Int): List<Pair<String, Long>> {
        val counts = HashMap<String, Long>()
        for (e in entries) {
            if (e.ts <= 0L) continue
            val c = Calendar.getInstance(); c.timeInMillis = e.ts
            val k = VidStats.dayKey(c)
            counts[k] = (counts[k] ?: 0L) + 1L
        }
        val st = VidStats.Store()
        for ((k, v) in counts) st.days[k] = v
        return VidStats.series(st, endDay, days)
    }

    /** كلمات اتضافت في آخر nDays يوم (بالميلي ثانية) */
    fun wordsRecent(entries: List<WordBook.Entry>, nDays: Int, nowMs: Long): Int {
        val cut = nowMs - nDays * 86_400_000L
        return entries.count { it.ts >= cut }
    }
}
