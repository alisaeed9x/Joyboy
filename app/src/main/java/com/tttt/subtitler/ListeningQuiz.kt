package com.tttt.subtitler

/** (v1641) 🎧 اختبار السماع: اسمع جملة من الفيديو واختار نصها الصح من ٣ — المنطق النقي بيختبره listeningtest. */
object ListeningQuiz {
    data class Item(val startMs: Long, val endMs: Long, val answer: String, val choices: List<String>)

    /** n سؤال من أسطر الفيديو: جمل أصلية طولها ١٠-٨٠ حرف (مش أغاني)، الإجابة + جملتين تانيين مشتتين */
    fun items(subs: List<Sub>, n: Int, seed: Long): List<Item> {
        val good = subs.filter { !it.isSong && it.original.trim().length in 10..80 && it.end > it.start }
        if (good.size < 3) return emptyList()
        val r = java.util.Random(seed)
        val out = ArrayList<Item>()
        val used = HashSet<Int>()
        for (s in good.shuffled(r)) {
            if (out.size >= n) break
            val idx = good.indexOf(s); if (idx in used) continue
            val others = good.filter { it !== s && it.original != s.original }.shuffled(r).take(2)
            if (others.size < 2) continue
            used.add(idx)
            val ans = s.original.trim()
            out.add(Item((s.start * 1000).toLong(), (s.end * 1000).toLong(), ans, (others.map { it.original.trim() } + ans).shuffled(r)))
        }
        return out
    }
}
