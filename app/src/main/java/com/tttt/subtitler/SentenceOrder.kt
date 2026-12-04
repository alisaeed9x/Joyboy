package com.tttt.subtitler

/** (v1652) 🧩 لغز ترتيب الجملة: كلمات الجملة متلخبطة — دوس عليها بالترتيب الصح. المنطق النقي بيختبره wordordertest. */
object SentenceOrder {

    /** خلط كلمات الجملة ببذرة — لو الخلطة طلعت زي الأصل بيحاول تاني (لحد 8 مرات) عشان التمرين ما يجيش محلول */
    fun shuffledWords(line: String, seed: Long): List<String> {
        val w = DictationQuiz.words(line)
        if (w.size < 2) return w
        val r = java.util.Random(seed)
        var out = w
        repeat(8) {
            out = w.shuffled(r)
            if (out != w) return out
        }
        // فشل الخلط (كل الكلمات متشابهة) ← بدّل أول اتنين لو مختلفين، وإلا سيبها
        return if (out.size >= 2 && out[0] != out[1]) listOf(out[1], out[0]) + out.subList(2, out.size) else out
    }

    /** صح لو الكلمات المختارة (بالترتيب) هي كلمات الجملة بالظبط */
    fun check(line: String, picked: List<String>): Boolean = picked == DictationQuiz.words(line)

    /** n جمل مناسبة من أسطر الفيديو: مش أغاني، ٣-١٠ كلمات */
    fun pick(subs: List<Sub>, n: Int, seed: Long): List<String> {
        val good = subs.filter { !it.isSong && DictationQuiz.words(it.original).size in 3..10 }.map { it.original.trim() }.distinct()
        if (good.size < 3) return emptyList()
        return good.shuffled(java.util.Random(seed)).take(n)
    }
}
