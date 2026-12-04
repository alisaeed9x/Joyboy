package com.tttt.subtitler

/** (v1670) 🏃 ماراثون المراجعة: جولة واحدة بتخلط كل أنواع الاختبارات — كلمة ناقصة 🎯 وعكسي 🔄 وسماع 🎧 وترجمة 🈯 —
 *  بتوزيع متساوي بالتناوب. المنطق النقي بيختبره marathontest. */
object Marathon {
    const val KIND_CLOZE = 0; const val KIND_REVERSE = 1; const val KIND_LISTEN = 2; const val KIND_TRANS = 3

    data class Q(
        val kind: Int,                 // واحد من KIND_*
        val prompt: String,            // الجملة الناقصة / المعنى / نص العرض
        val answer: String,
        val choices: List<String>,
        val segStartMs: Long = -1L,    // أسئلة السماع بس
        val segEndMs: Long = -1L,
        val hint: String = ""          // معنى الكلمة في الكلمة الناقصة
    )

    fun kindLabel(kind: Int): String = when (kind) {
        KIND_CLOZE -> "🎯 أكمّل الجملة"
        KIND_REVERSE -> "🔄 اختار الكلمة"
        KIND_LISTEN -> "🎧 سمعت إيه؟"
        KIND_TRANS -> "🈯 اختار الترجمة"
        else -> "❓"
    }

    /** بناء الماراثون: n سؤال بالتناوب على الأنواع المتاحة — النوع اللي مفيش بياناته بيتخطى */
    fun build(subs: List<Sub>, entries: List<WordBook.Entry>, n: Int, seed: Long): List<Q> {
        val r = java.util.Random(seed)
        val lines = subs.filter { !it.isSong }.map { it.original.trim() }
        val pools = ArrayList<ArrayList<Q>>()
        val cloze = ClozeQuiz.items(lines, entries, n, seed + 1).map { Q(KIND_CLOZE, it.line, it.answer, it.choices, hint = it.meaning) }
        if (cloze.isNotEmpty()) pools.add(ArrayList(cloze))
        val rev = ReverseQuiz.items(entries, n, seed + 2).map { Q(KIND_REVERSE, it.meaning, it.answer, it.choices) }
        if (rev.isNotEmpty()) pools.add(ArrayList(rev))
        val lis = ListeningQuiz.items(subs, n, seed + 3).map { Q(KIND_LISTEN, "🎧", it.answer, it.choices, it.startMs, it.endMs) }
        if (lis.isNotEmpty()) pools.add(ArrayList(lis))
        val tr = TransQuiz.items(subs, n, seed + 4).map { Q(KIND_TRANS, it.original, it.answer, it.choices) }
        if (tr.isNotEmpty()) pools.add(ArrayList(tr))
        if (pools.isEmpty()) return emptyList()
        val out = ArrayList<Q>()
        var i = 0
        while (out.size < n) {
            val pool = pools[i % pools.size]
            if (pool.isEmpty()) {   // نوع خلص — شيله وكمّل
                pools.removeAt(i % pools.size)
                if (pools.isEmpty()) break
                continue
            }
            out.add(pool.removeAt(r.nextInt(pool.size)))
            i++
        }
        return out
    }

    fun summary(score: Int, total: Int): String =
        "🏃 خلصت الماراثون: " + score + " من " + total + (if (total > 0 && score * 10 >= total * 9) " — وحش! 🏆" else if (score * 2 >= total) " — أداء قوي 👏" else " — المراجعة المتنوعة أصعب وأنفع 💪")
}
