package com.tttt.subtitler

/** (v1651) ✍ تمرين الإملاء: اسمع الجملة واكتب اللي سمعته — تقييم كلمة-كلمة مع الكلمات الناقصة والزيادة.
 *  المنطق النقي بيختبره dictationtest على JVM. */
object DictationQuiz {

    /** تقسيم وتطبيع: حروف صغيرة، شيل علامات الترقيم من الأطراف، فلترة الفاضي */
    fun words(t: String): List<String> =
        t.lowercase().split(Regex("\\s+")).map { it.trim('.', ',', '!', '?', '،', '؛', ':', ';', '"', '\'', '(', ')', '-', '…') }.filter { it.isNotEmpty() }

    data class Score(val pct: Int, val missing: List<String>, val extra: List<String>)

    /** مطابقة متعددة المجموعات (كل كلمة بتتحسب بقدر تكرارها): صح = مجموع الحد الأدنى لكل تكرار. النسبة من كلمات الهدف. */
    fun score(target: String, typed: String): Score {
        val tw = words(target); val yw = words(typed)
        if (tw.isEmpty()) return Score(if (yw.isEmpty()) 100 else 0, emptyList(), yw.distinct())
        val tc = tw.groupingBy { it }.eachCount().toMutableMap()
        val yc = yw.groupingBy { it }.eachCount()
        var hit = 0
        for ((w, n) in yc) { val have = tc[w] ?: 0; hit += minOf(n, have); tc[w] = (have - minOf(n, have)) }
        val missing = ArrayList<String>()
        for ((w, left) in tc) repeat(left) { missing.add(w) }
        val extra = ArrayList<String>()
        for ((w, n) in yc) { val have = tw.count { it == w }; repeat(n - minOf(n, have)) { extra.add(w) } }
        return Score((hit * 100) / tw.size, missing.distinct(), extra.distinct())
    }

    /** n جمل للتمرين من أسطر الفيديو: مش أغاني، ٣-١٢ كلمة، من غير تكرار */
    fun pick(subs: List<Sub>, n: Int, seed: Long): List<String> {
        val good = subs.filter { !it.isSong && words(it.original).size in 3..12 }.map { it.original.trim() }.distinct()
        if (good.size < 3) return emptyList()
        return good.shuffled(java.util.Random(seed)).take(n)
    }

    /** تقدير لفظي للنسبة */
    fun grade(pct: Int): String = when {
        pct >= 95 -> "🏆 ممتاز — سمعك دقيق أوي!"
        pct >= 80 -> "🌟 قريب جدًا — راجع الكلمات الناقصة"
        pct >= 60 -> "💪 كويس — اسمعها تاني وركّز"
        else -> "🎧 اسمع الجملة كذا مرة وجرب تاني"
    }
}
