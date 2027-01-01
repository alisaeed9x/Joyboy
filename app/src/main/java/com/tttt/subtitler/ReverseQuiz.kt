package com.tttt.subtitler

/** (v1635) 🔄 اختبار عكسي: الترجمة ظاهرة وانت تختار الكلمة الإنجليزية الصح من ٤ — شغال من دفتر الكلمات من غير ما تحتاج ترجمة فيديو.
 *  المنطق النقي بيختبره reversetest. */
object ReverseQuiz {
    data class Item(val meaning: String, val answer: String, val choices: List<String>)

    /** n سؤال: لكل كلمة معناها + ٣ كلمات تانيين مشتتين — بيحتاج ٤ كلمات على الأقل في الدفتر */
    fun items(entries: List<WordBook.Entry>, n: Int, seed: Long): List<Item> {
        if (entries.size < 4) return emptyList()
        val r = java.util.Random(seed)
        val out = ArrayList<Item>()
        for (e in entries.shuffled(r)) {
            if (out.size >= n) break
            val others = entries.filter { !it.word.equals(e.word, ignoreCase = true) && it.meaning != e.meaning }.shuffled(r).take(3)
            if (others.size < 3) continue
            out.add(Item(e.meaning, e.word, (others.map { it.word } + e.word).shuffled(r)))
        }
        return out
    }
}
