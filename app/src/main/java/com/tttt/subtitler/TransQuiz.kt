package com.tttt.subtitler

/** (v1659) 🈯 اختبار الترجمة: جملة أصلية و3 ترجمات عربية — اختار الصح. المنطق النقي بيختبره transquiztest. */
object TransQuiz {
    data class Item(val original: String, val answer: String, val choices: List<String>)

    /** n سؤال من أسطر الفيديو: جمل مترجمة (مش أغاني) طول أصلها 10-80 وترجمتها 5-100، الاختيارات من ترجمات جمل تانية */
    fun items(subs: List<Sub>, n: Int, seed: Long): List<Item> {
        val good = subs.filter {
            !it.isSong && it.original.trim().length in 10..80 && it.translated.trim().length in 5..100 && it.translated.trim() != it.original.trim()
        }
        if (good.size < 3) return emptyList()
        val r = java.util.Random(seed)
        val out = ArrayList<Item>()
        for (s in good.shuffled(r)) {
            if (out.size >= n) break
            val ans = s.translated.trim()
            val others = good.filter { it !== s && it.translated.trim() != ans }.shuffled(r).take(2).map { it.translated.trim() }
            if (others.size < 2) continue
            out.add(Item(s.original.trim(), ans, (others + ans).shuffled(r)))
        }
        return out
    }
}
