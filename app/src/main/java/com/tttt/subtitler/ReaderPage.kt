package com.tttt.subtitler

/** (v1658) 📖 وضع القراءة: ترجمة الفيديو كلها كصفحات مقروءة — دوس على أي جملة تقفز لها.
 *  الصفحات عشان فيديو بـ1500 جملة ما يعملش 1500 View. المنطق النقي بيختبره readertest. */
object ReaderPage {
    const val PAGE = 60

    /** رقم صفحة الجملة idx (0-based) */
    fun pageOf(idx: Int): Int = if (idx < 0) 0 else idx / PAGE

    fun pageCount(n: Int): Int = if (n <= 0) 0 else (n + PAGE - 1) / PAGE

    /** [أول، آخر) جمل الصفحة p من إجمالي n — p بيتقص للمجال */
    fun range(n: Int, p: Int): IntRange {
        val pc = pageCount(n); if (pc == 0) return IntRange.EMPTY
        val cp = p.coerceIn(0, pc - 1)
        val from = cp * PAGE
        val to = minOf(from + PAGE, n) - 1
        return from..to
    }

    /** (v1668) 🔍 بحث في الترجمة: مؤشرات الجمل اللي فيها النص (أصلي أو مترجم)، حالة-غير-حساسة، حد 100 نتيجة */
    fun search(subs: List<Sub>, query: String, limit: Int = 100): List<Int> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        val out = ArrayList<Int>()
        for (i in subs.indices) {
            val sb = subs[i]
            if (sb.original.lowercase().contains(q) || sb.translated.lowercase().contains(q)) {
                out.add(i)
                if (out.size >= limit) break
            }
        }
        return out
    }

    /** «صفحة 3 من 25» */
    fun label(n: Int, p: Int): String {
        val pc = pageCount(n); if (pc == 0) return ""
        return "صفحة " + (p.coerceIn(0, pc - 1) + 1) + " من " + pc
    }
}
