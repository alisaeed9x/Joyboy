package com.tttt.subtitler

/** (v1634) 🎯 اختبار الكلمة الناقصة: جملة من الفيديو فيها كلمة من دفترك متخبّية و٣ اختيارات — المنطق النقي بيختبره clozetest. */
object ClozeQuiz {
    data class Item(val line: String, val answer: String, val meaning: String, val choices: List<String>)

    /** استبدال أول ظهور للكلمة (حدود كلمة، أي حالة أحرف) بخط فارغ — يرجع null لو مش موجودة */
    fun blank(line: String, word: String): String? {
        val m = Regex("(?i)(^|[^A-Za-z])" + Regex.escape(word) + "([^A-Za-z]|\$)").find(line) ?: return null
        return line.replaceRange(m.range.first + m.groupValues[1].length, m.range.last + 1 - m.groupValues[2].length, "ـــــ")
    }

    /** بناء n سؤال من أسطر الفيديو × كلمات الدفتر: كل سؤال جملته فيها الكلمة، واختياراته = الإجابة + كلمتين تانيين من الدفتر */
    fun items(lines: List<String>, entries: List<WordBook.Entry>, n: Int, seed: Long): List<Item> {
        if (entries.size < 3) return emptyList()
        val r = java.util.Random(seed)
        val pool = entries.shuffled(r)
        val out = ArrayList<Item>()
        val usedLines = HashSet<String>()
        for (e in pool) {
            if (out.size >= n) break
            val ln = lines.firstOrNull { it !in usedLines && blank(it, e.word) != null } ?: continue
            val blanked = blank(ln, e.word) ?: continue
            val others = entries.filter { !it.word.equals(e.word, ignoreCase = true) }.shuffled(r).take(2)
            if (others.size < 2) continue
            usedLines.add(ln)
            out.add(Item(blanked, e.word, e.meaning, (others.map { it.word } + e.word).shuffled(r)))
        }
        return out
    }

    fun summary(score: Int, total: Int): String =
        "🎯 نتيجتك: " + score + " من " + total + (if (total > 0 && score == total) " — مية المية! 🏆" else if (score * 2 >= total) " — كويس جدًا 👏" else " — راجع الدفتر 📒")
}
