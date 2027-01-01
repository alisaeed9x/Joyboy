package com.tttt.subtitler

/** (v1654) ✍ كوّن جملة من كلماتك: البرنامج بيقترح كلمات من دفترك وانت تكتب جملة فيها أكبر عدد منهم.
 *  المنطق النقي بيختبره wordsentencetest. */
object WordSentence {

    /** الكلمات المقترحة: n كلمات عشوائية من الدفتر (3-12 حرف، من غير تكرار) */
    fun prompt(allWords: List<String>, n: Int, seed: Long): List<String> {
        val good = allWords.map { it.trim() }.filter { it.length in 3..12 }.distinct()
        if (good.size < 2) return emptyList()
        return good.shuffled(java.util.Random(seed)).take(n)
    }

    data class Result(val used: List<String>, val missed: List<String>, val pct: Int)

    /** أنهي كلمات الاقتراح اتستخدمت في الجملة المكتوبة (مطابقة كلمة كاملة بعد التطبيع) */
    fun check(prompt: List<String>, sentence: String): Result {
        val sw = DictationQuiz.words(sentence).toSet()
        val used = prompt.filter { it.lowercase() in sw }
        val missed = prompt.filter { it.lowercase() !in sw }
        val pct = if (prompt.isEmpty()) 0 else used.size * 100 / prompt.size
        return Result(used, missed, pct)
    }

    fun grade(pct: Int): String = when {
        pct >= 100 -> "🏆 استخدمتهم كلهم — جملة بطولية!"
        pct >= 66 -> "🌟 أغلبهم اتحط — كمّل!"
        pct >= 33 -> "💪 بداية كويسة — حاول تدخل الباقي"
        else -> "✍ جرب تدخل كلمات أكتر من الاقتراح"
    }
}
