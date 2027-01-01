package com.tttt.subtitler

/** (v1624) 🧠 بطاقات مراجعة الكلمات من دفتر الكلمات — المنطق النقي (الخلط/التقدم/الملخص) بيختبره flashdecktest. */
object FlashDeck {
    /** ترتيب خلط حتمي لبذرة معينة (Fisher-Yates) — نفس البذرة = نفس الترتيب */
    fun order(n: Int, seed: Long): List<Int> {
        val a = (0 until n).toMutableList()
        val r = java.util.Random(seed)
        for (i in a.size - 1 downTo 1) { val j = r.nextInt(i + 1); val t = a[i]; a[i] = a[j]; a[j] = t }
        return a
    }

    fun progress(idx: Int, total: Int): String = "البطاقة " + (idx + 1).coerceAtMost(total) + " من " + total

    fun summary(known: Int, total: Int): String =
        "خلّصت المراجعة! عارف " + known + " من " + total + (if (total > 0 && known * 2 >= total) " — ممتاز 🎉" else " — راجعهم تاني 💪")
}
