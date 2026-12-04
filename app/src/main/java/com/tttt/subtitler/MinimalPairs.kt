package com.tttt.subtitler

/** (v1665) 👂 تمرين الأزواج المتشابهة: اسمع كلمة واختار اللي سمعتها من اتنين متشابهين في النطق —
 *  أصعب مهارة في السماع (ship/sheep, bad/bed). المنطق النقي بيختبره pairtest. */
object MinimalPairs {
    /** أزواج شائعة الصعوبة على العربي */
    val PAIRS = listOf(
        "ship" to "sheep", "bad" to "bed", "full" to "fool", "bat" to "bet",
        "live" to "leave", "walk" to "work", "pen" to "pan", "cat" to "cut",
        "man" to "men", "sit" to "seat", "bit" to "beat", "hat" to "hot",
        "pull" to "pool", "fan" to "van", "berry" to "very", "light" to "right",
        "glass" to "grass", "play" to "pray", "boat" to "vote", "thin" to "sin",
        "think" to "sink", "day" to "they", "said" to "sad", "head" to "had",
        "cot" to "caught", "low" to "law", "feel" to "fill", "heel" to "hill",
        "luck" to "lack", "dug" to "dog", "cup" to "cap"
    )

    data class Item(val answer: String, val choices: List<String>)

    /** n سؤال: من كل زوج كلمة عشوائية هي الصح، والاختياران هما الزوج بترتيب عشوائي — من غير تكرار زوج */
    fun items(n: Int, seed: Long): List<Item> {
        val r = java.util.Random(seed)
        val out = ArrayList<Item>()
        for (p in PAIRS.shuffled(r)) {
            if (out.size >= n) break
            val ans = if (r.nextBoolean()) p.first else p.second
            out.add(Item(ans, listOf(p.first, p.second).shuffled(r)))
        }
        return out
    }

    fun summary(score: Int, total: Int): String =
        "ودانك " + score + " من " + total + (if (total > 0 && score * 10 >= total * 8) " — سمع ممتاز 🎧✨" else " — الأزواج المتشابهة محتاجة تدريب 💪")
}
