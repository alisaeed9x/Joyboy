package com.tttt.subtitler

/** (v1663) 🎵 تخطي الأغاني: المنطق النقي بيختبره songskiptest. */
object SongSkip {
    /** لو الموضع الحالي جوّه جملة أغنية ← بداية أول جملة مش-أغنية بعدها؛ وإلا null.
     *  أغاني متتالية بتتخطى كلها مرة واحدة. */
    fun skipTarget(subs: List<Sub>, posSec: Double): Double? {
        val i = subs.indexOfFirst { posSec >= it.start - 0.05 && posSec < it.end - 0.05 }
        if (i < 0 || !subs[i].isSong) return null
        var j = i + 1
        while (j < subs.size && subs[j].isSong) j++
        if (j >= subs.size) return null   // أغنية لآخر الفيديو — سيبها تخلص عادي
        return subs[j].start
    }
}
