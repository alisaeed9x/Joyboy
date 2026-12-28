package com.tttt.subtitler

/** (v2219) عربي مشكول ← رموز KemeTone بالنطق القاهري (ج=ɡ · ق=ʔ · ث=ت · ذ=د · ظ=ز + قوايم الاستثناء). من غير أي استيراد أندرويد.
 *  قوايم الاستثناء من KemeTone (Apache-2.0). */
object KtG2p {
    private val IDS = mapOf(' ' to 16, '.' to 4, ',' to 3, '!' to 5, '?' to 6, ':' to 2, ';' to 1, 'ʕ' to 7, 'ħ' to 8, 'a' to 43, 'b' to 44, 'd' to 46, 'f' to 48, 'h' to 50, 'i' to 51, 'j' to 52, 'k' to 53, 'l' to 54, 'm' to 55, 'n' to 56, 'q' to 59, 'r' to 60, 's' to 61, 't' to 62, 'u' to 63, 'w' to 65, 'x' to 66, 'z' to 68, 'ʔ' to 148, 'ʃ' to 131, 'ʒ' to 147, 'ɡ' to 92, 'ɣ' to 139, 'χ' to 142, 'ˈ' to 156, 'ː' to 158, 'θ' to 119, 'ð' to 81)
    private val QAF = setOf("اقتصاد", "اقتصادي", "اقتصاديه", "الاقتصاد", "الانشقاق", "التقوي", "الثقافه", "العلق", "الفرقان", "الفقه", "الفقهاء", "الفلق", "القارعه", "القانون", "القبله", "القدر", "القدس", "القران", "القوانين", "القوميه", "القيامه", "المقرئ", "المنافقون", "المنطق", "الموسيقي", "الوثائق", "الوثيقه", "بالقران", "تقدير", "تقوي", "ثقافه", "ثقافي", "ثقافيه", "فقه", "فقهاء", "فقهي", "قانون", "قانوني", "قانونيه", "قبله", "قدر", "قران", "قرانا", "قراني", "قرانيه", "قوانين", "قوميه", "للقران", "مقرئ", "منطق", "منطقي", "منطقيه", "موسيقي", "موسيقيه", "موسيقيين", "والقران", "وثائق", "وثيقه")
    private val THEH = setOf("ابحاث", "اثار", "اثبات", "اثر", "اثري", "اثرياء", "اثناء", "احاديث", "اضغاث", "الاثار", "الاثر", "الاثناء", "الاثير", "الاضغاث", "الباحث", "البث", "البحث", "البراغيث", "التاثير", "التلوث", "الثابت", "الثانويه", "الثروه", "الثقافه", "الثقالبه", "الثقه", "الثوره", "الجثه", "الحادث", "الحادثه", "الحديث", "الحديثه", "الحوادث", "الكارثه", "المثال", "المثقفين", "المثلث", "المستثمرين", "الميثين", "الميراث", "الوثائق", "الوثيقه", "الوراثه", "امثله", "باحث", "باحثين", "بحث", "بحوث", "تؤثر", "تاثير", "تثير", "تحديث", "تلوث", "تندثر", "ثابت", "ثانوي", "ثانويه", "ثبات", "ثروه", "ثري", "ثقافه", "ثقافي", "ثقافيه", "ثقه", "ثنائي", "ثنائيه", "ثورات", "ثوره", "ثوري", "ثوريه", "جثث", "جثه", "حادث", "حديث", "حديثه", "حوادث", "حيث", "فثم", "كارثه", "لوث", "مؤثر", "متاثر", "مثال", "مثبت", "مثقال", "مثقف", "مثل", "مثلا", "مثلث", "مثير", "مثيره", "ملوث", "ميثان", "ميراث", "نموذج", "واثق", "وثائق", "وثيقه", "وراثه", "وراثي", "يؤثر", "يثبت", "يثير", "يلبثوا")
    private val DHAL = setOf("الذهب", "بالذهب", "تاخذ", "ذراعه", "ذكر", "ذهب", "ياخذ", "يذوب")
    private val ZAH = setOf("الظهر", "بالظبط", "نظاره", "نظيف", "نظيفه")

    private const val FATHA = '\u064E'; private const val DAMMA = '\u064F'; private const val KASRA = '\u0650'
    private const val SHADDA = '\u0651'; private const val SUKUN = '\u0652'
    private const val FTAN = '\u064B'; private const val DTAN = '\u064C'; private const val KTAN = '\u064D'
    private val MARKS = setOf(FATHA, DAMMA, KASRA, SHADDA, SUKUN, FTAN, DTAN, KTAN)
    private const val SUN = "تثدذرزسشصضطظلن"
    private val VOW = setOf('a', 'i', 'u')

    private class L(val c: Char, var v: Char? = null, var sh: Boolean = false)

    private fun letters(w: String): List<L> {
        val out = ArrayList<L>()
        for (ch in w) {
            if (ch in MARKS) {
                val l = out.lastOrNull() ?: continue
                if (ch == SHADDA) l.sh = true else l.v = ch
            } else if (ch in '\u0621'..'\u064A' && ch != 'ـ') out.add(L(ch))
        }
        return out
    }

    private fun bare(ls: List<L>): String = buildString {
        for (l in ls) append(when (l.c) { 'أ', 'إ', 'آ' -> 'ا'; 'ة' -> 'ه'; 'ى' -> 'ي'; else -> l.c })
    }

    private fun cons(c: Char, key: String, msa: Boolean): String = if (msa && c in "جثذظق") when (c) {
        'ج' -> "dʒ"; 'ث' -> "θ"; 'ق' -> "q"; else -> "ð"
    } else when (c) {
        'ء', 'أ', 'إ', 'ؤ', 'ئ' -> "ʔ"
        'ب' -> "b"; 'ت', 'ط' -> "t"; 'ج' -> "ɡ"; 'ح' -> "ħ"; 'خ' -> "χ"; 'د', 'ض' -> "d"
        'ث' -> if (key in THEH) "s" else "t"
        'ذ' -> if (key in DHAL) "z" else "d"
        'ظ' -> if (key in ZAH) "d" else "z"
        'ق' -> if (key in QAF) "q" else "ʔ"
        'ر' -> "r"; 'ز' -> "z"; 'س', 'ص' -> "s"; 'ش' -> "ʃ"; 'ع' -> "ʕ"; 'غ' -> "ɣ"
        'ف' -> "f"; 'ك' -> "k"; 'ل' -> "l"; 'م' -> "m"; 'ن' -> "n"; 'ه' -> "h"; 'و' -> "w"; 'ي' -> "j"
        else -> ""
    }

    private fun short(v: Char?): String = when (v) { FATHA -> "a"; DAMMA -> "u"; KASRA -> "i"; FTAN -> "an"; DTAN -> "un"; KTAN -> "in"; else -> "" }

    /** كلمة واحدة ← رموز (من غير نبر) */
    private fun word(w: String, first: Boolean, msa: Boolean): String {
        val ls = letters(w)
        if (ls.isEmpty()) return ""
        val key = bare(ls)
        val o = StringBuilder()
        var i = 0
        var art = -1   // «ال» لوحدها أو بعد و/ف/ب/ك
        if (ls.size > 2 && ls[0].c == 'ا' && ls[1].c == 'ل') art = 0
        else if (ls.size > 3 && ls[0].c in "وفبك" && ls[1].c == 'ا' && ls[2].c == 'ل') art = 1
        if (art >= 0) {
            if (art == 1) {
                o.append(cons(ls[0].c, key, msa)).append(short(ls[0].v).ifEmpty { if (ls[0].c == 'ب' || ls[0].c == 'ك') "i" else "a" })
            } else { if (first) o.append('ʔ'); o.append('a') }
            val n = ls[art + 2]
            if (n.c in SUN) { o.append(cons(n.c, key, msa)); n.sh = false; o.append(cons(n.c, key, msa)).append(short(n.v)); i = art + 3 }
            else { o.append('l'); i = art + 2 }
        }
        while (i < ls.size) {
            val l = ls[i]
            val next = ls.getOrNull(i + 1)
            val last = i == ls.size - 1
            val prev = o.lastOrNull()
            when {
                l.c == 'آ' -> o.append("ʔaː")
                l.c == 'ا' || l.c == 'ى' -> {
                    if (i == 0) o.append('ʔ').append(short(l.v).ifEmpty { "i" })
                    else if (ls[i - 1].v == FTAN) { }
                    else if (l.v == FTAN) o.append("an")
                    else if (last && l.c == 'ا' && ls[i - 1].c == 'و' && prev == 'ː') { }
                    else if (prev == 'a') o.append('ː')
                    else if (prev != 'ː') o.append("aː")
                }
                l.c == 'ة' -> {
                    if (l.v != null && l.v != SUKUN) { if (prev != 'a') o.append('a'); o.append('t').append(short(l.v)) }
                    else if (prev != 'a') o.append('a')
                }
                (l.c == 'و' || l.c == 'ي') && i > 0 && !l.sh && (l.v == null || l.v == SUKUN) -> {
                    val long = if (l.c == 'و') 'u' else 'i'
                    when {
                        prev == long -> o.append('ː')
                        prev == 'a' -> o.append(cons(l.c, key, msa))
                        prev != null && prev !in VOW && prev != 'ː' && l.v == null && next?.c != 'ا' -> o.append(long).append('ː')
                        else -> o.append(cons(l.c, key, msa))
                    }
                }
                else -> {
                    val c = cons(l.c, key, msa)
                    o.append(c); if (l.sh) o.append(c)
                    var v = short(l.v)
                    if (l.c == 'أ' && l.v == null) v = "a"
                    if (l.c == 'إ' && l.v == null) v = "i"
                    o.append(v)
                }
            }
            i++
        }
        return o.toString()
    }

    /** نبر العربي: المقطع الأخير لو تقيل جدًا، وإلا قبل الأخير لو تقيل، وإلا التالت من الآخر */
    private fun stress(p: String): String {
        val at = ArrayList<Int>()
        for (i in p.indices) if (p[i] in VOW) at.add(i)
        if (at.isEmpty()) return p
        fun after(k: Int): Pair<Boolean, Int> {
            var j = at[k] + 1
            var long = false
            if (j < p.length && p[j] == 'ː') { long = true; j++ }
            var c = 0
            while (j < p.length && p[j] !in VOW) { if (p[j] != 'ː') c++; j++ }
            return long to c
        }
        val n = at.size
        val (ll, lc) = after(n - 1)
        val pick = if (n == 1 || (ll && lc >= 1) || lc >= 2) n - 1 else {
            val (pl, pc) = after(n - 2)
            if (n == 2 || pl || pc >= 2) n - 2 else n - 3
        }
        return p.substring(0, at[pick]) + "ˈ" + p.substring(at[pick])
    }

    /** النص كله ← رموز. علامات الوقف بتفضل. */
    fun phones(text: String, msa: Boolean = false): String {
        val o = StringBuilder()
        var first = true
        for (t in text.split(Regex("\\s+"))) {
            if (t.isEmpty()) continue
            val p = stress(word(t, first, msa))
            if (p.isNotEmpty()) { if (o.isNotEmpty()) o.append(' '); o.append(p); first = false }
            val m = when (t.last()) { '،', ',' -> ','; '.', '…' -> '.'; '!' -> '!'; '؟', '?' -> '?'; ':' -> ':'; '؛', ';' -> ';'; else -> null }
            if (m != null && o.isNotEmpty()) { o.append(m); first = true }
        }
        return o.toString()
    }

    fun ids(phones: String): IntArray = phones.mapNotNull { IDS[it] }.toIntArray()
}
