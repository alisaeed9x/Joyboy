package com.tttt.subtitler

/** (v1662) 🆕 كلمات جديدة ليك في الفيديو: أكثر الكلمات تكرارًا في الترجمة اللي مش في دفتر كلماتك —
 *  عشان تعرف المفردات اللي هتقابلك قبل ما تتفرج. المنطق النقي بيختبره wordgaptest. */
object WordGap {
    /** كلمات شائعة في الإنجليزية ما تتحسبش «جديدة» حتى لو مش في الدفتر */
    val STOP = setOf("the","a","an","and","or","but","of","to","in","on","at","for","with","is","are","was","were","be","been","it","its","this","that","these","those","i","you","he","she","we","they","me","him","her","us","them","my","your","his","our","their","do","does","did","not","no","yes","so","if","as","by","from","up","out","about","into","over","after","what","when","where","who","how","why","which","can","could","will","would","shall","should","may","might","must","have","has","had","there","here","just","very","too","also","than","then","now","all","any","some","one","two","get","got","go","going","come","came","say","said","know","think","see","look","want","like","make","take","well","oh","yeah","okay","ok","uh","um","dont","can't","won't","isn't","aren't","wasn't","didn't","doesn't","i'm","you're","he's","she's","it's","we're","they're","i've","i'll","you'll","that's","there's","let's")

    /** أكثر n كلمة تكرارًا مش في known ولا في STOP، مرتبة بالتكرار (ثم أبجديًا للثبات) */
    fun topNew(subs: List<Sub>, known: Set<String>, n: Int): List<Pair<String, Int>> {
        val freq = HashMap<String, Int>()
        for (s in subs) {
            if (s.isSong) continue
            for (w in DictationQuiz.words(s.original)) {
                if (w.length < 4 || w in STOP || w in known) continue
                freq[w] = (freq[w] ?: 0) + 1
            }
        }
        return freq.entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key }).take(n).map { it.key to it.value }
    }

    /** نسبة تغطية مفردات الفيديو بكلماتك المعروفة: % من الكلمات المختلفة (بره STOP) اللي في دفترك */
    fun coverage(subs: List<Sub>, known: Set<String>): Int {
        val all = HashSet<String>()
        for (s in subs) { if (s.isSong) continue; for (w in DictationQuiz.words(s.original)) if (w.length >= 4 && w !in STOP) all.add(w) }
        if (all.isEmpty()) return 0
        return all.count { it in known } * 100 / all.size
    }
}
