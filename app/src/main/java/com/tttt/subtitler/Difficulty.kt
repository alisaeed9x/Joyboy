package com.tttt.subtitler

/** (v1656) 🌡 مقياس صعوبة الفيديو: من سرعة الكلام وتنوّع المفردات ونسبة الكلمات اللي عارفها —
 *  بيطلع مستوى 1-5 مع وصف، بيظهر في شاشة معلومات الفيديو. المنطق النقي بيختبره difficultytest. */
object Difficulty {
    data class Score(val level: Int, val label: String, val wpm: Int, val uniqRatio: Int, val knownPct: Int)

    /** wpm = كلمات/دقيقة على مدة الكلام الفعلية؛ uniqRatio = % كلمات مختلفة من الإجمالي؛ knownPct = % موجودة في دفتر الكلمات */
    fun analyze(subs: List<Sub>, knownWords: Set<String>): Score {
        val talk = subs.filter { !it.isSong && it.end > it.start }
        if (talk.isEmpty()) return Score(0, "مفيش كلام كفاية للتحليل", 0, 0, 0)
        val speechMs = talk.sumOf { ((it.end - it.start) * 1000).toLong() }.coerceAtLeast(1L)
        val words = talk.flatMap { DictationQuiz.words(it.original) }
        if (words.isEmpty()) return Score(0, "مفيش كلمات كفاية للتحليل", 0, 0, 0)
        val wpm = (words.size * 60000L / speechMs).toInt()
        val uniq = words.toSet()
        val uniqRatio = uniq.size * 100 / words.size
        val known = uniq.count { it in knownWords }
        val knownPct = known * 100 / uniq.size
        // التقييم: سرعة الكلام أهم عامل، بعدها تنوّع المفردات، ومعرفتك للكلمات بترجّح مستوى أقل
        var pts = when { wpm < 90 -> 1; wpm < 120 -> 2; wpm < 150 -> 3; wpm < 180 -> 4; else -> 5 }
        if (uniqRatio > 60) pts++
        if (knownPct >= 60) pts--
        val level = pts.coerceIn(1, 5)
        val label = when (level) {
            1 -> "🟢 سهل — مثالي للمبتدئين"
            2 -> "🟢 متوسط-سهل"
            3 -> "🟡 متوسط"
            4 -> "🟠 متقدّم"
            else -> "🔴 صعب — تحدّي حقيقي"
        }
        return Score(level, label, wpm, uniqRatio, knownPct)
    }

    fun details(sc: Score): String = if (sc.level == 0) sc.label
    else sc.label + "\n🗣 سرعة الكلام: " + sc.wpm + " كلمة/دقيقة   ·   📚 تنوّع المفردات: " + sc.uniqRatio + "%   ·   ✔ كلمات بتعرفها: " + sc.knownPct + "%"
}
