package com.tttt.subtitler

/**
 * (v2171) محوّل نطق FastPitch العربي: نقل Kotlin لملفات nipponjo/tts_arabic
 * (text/phonetise_buckwalter.py + text/__init__.py + symbols.py)، وأصلها Arabic-Phonetiser لنوار حلبي (CC BY-NC 4.0).
 * ملف مستقل من غير أي اعتماد على أندرويد. الناتج أرقام رموز موديل fp_ms.onnx.
 */
object DubPhon {
    /** ترتيب الرموز جزء من الموديل — ممنوع يتغيّر */
    private val SYMBOLS = listOf(
        "_pad_", "_eos_", "_sil_", "_dbl_", "_+_", ".", ",", "?", "!",
        "<", "b", "t", "^", "j", "H", "x", "d", "*", "r", "z", "s", "$", "S", "D", "T", "Z", "E", "g", "f", "q", "k", "l", "m", "n", "h", "w", "y", "v",
        "a", "u", "i", "aa", "uu", "ii"
    )
    private val ID: Map<String, Long> = SYMBOLS.withIndex().associate { it.value to it.index.toLong() }

    private val AR_BW: Map<Char, Char> = mapOf(
        'ب' to 'b', 'ذ' to '*', 'ط' to 'T', 'م' to 'm', 'ت' to 't', 'ر' to 'r', 'ظ' to 'Z', 'ن' to 'n', 'ث' to '^', 'ز' to 'z', 'ع' to 'E', 'ه' to 'h',
        'ج' to 'j', 'س' to 's', 'غ' to 'g', 'ح' to 'H', 'ق' to 'q', 'ف' to 'f', 'خ' to 'x', 'ص' to 'S', 'ش' to '$', 'د' to 'd', 'ض' to 'D', 'ك' to 'k',
        'أ' to '>', 'ء' to '\'', 'ئ' to '}', 'ؤ' to '&', 'إ' to '<', 'آ' to '|', 'ا' to 'A', 'ى' to 'Y', 'ة' to 'p', 'ي' to 'y', 'ل' to 'l', 'و' to 'w',
        '\u064B' to 'F', '\u064C' to 'N', '\u064D' to 'K', '\u064E' to 'a', '\u064F' to 'u', '\u0650' to 'i', '\u0651' to '~', '\u0652' to 'o'
    )

    private val UNAMBIG: Map<Char, String> = mapOf(
        'b' to "b", '*' to "*", 'T' to "T", 'm' to "m", 't' to "t", 'r' to "r", 'Z' to "Z", 'n' to "n", '^' to "^", 'z' to "z", 'E' to "E", 'h' to "h",
        'j' to "j", 's' to "s", 'g' to "g", 'H' to "H", 'q' to "q", 'f' to "f", 'x' to "x", 'S' to "S", '$' to "$", 'd' to "d", 'D' to "D", 'k' to "k",
        '>' to "<", '\'' to "<", '}' to "<", '&' to "<", '<' to "<"
    )

    private const val DIAC = "oauiFNK~"
    private const val DIAC_NS = "oauiFNK"
    private const val EMPH = "DSTZgxq"
    private const val FWD = "gx"
    private const val CONS = "><}&'bt^jHxd*rzs\$SDTZEgfqklmnh|"
    private const val PUNCT = ".,?!"
    private val VOWEL_KEYS = "AYwyaui"

    /** أول احتمال (غير مفخّم ثم مفخّم) لكل حرف علة */
    private fun v0(c: Char, emph: Boolean): String = when (c) {
        'A', 'Y' -> if (emph) "AA" else "aa"
        'w' -> if (emph) "UU0" else "uu0"
        'y' -> if (emph) "II0" else "ii0"
        'a' -> if (emph) "A" else "a"
        'u' -> if (emph) "U0" else "u0"
        else -> if (emph) "I0" else "i0"
    }

    private val FIXED: Map<String, List<String>> = mapOf(
        "h*A" to listOf("h aa * aa", "h aa * a"),
        "h*h" to listOf("h aa * i0 h i0", "h aa * i1 h"),
        "h*An" to listOf("h aa * aa n i0", "h aa * aa n"),
        "h&lA'" to listOf("h aa < u0 l aa < i0", "h aa < u0 l aa <"),
        "*lk" to listOf("* aa l i0 k a", "* aa l i0 k"),
        "k*lk" to listOf("k a * aa l i0 k a", "k a * aa l i1 k"),
        ">wl}k" to listOf("< u0 l aa < i0 k a", "< u0 l aa < i1 k"),
        "lkn" to listOf("l aa k i0 nn a", "l aa k i1 n"),
        "lknk" to listOf("l aa k i0 nn a k a", "l aa k i0 nn a k i0"),
        "AlrHmn" to listOf("rr a H m aa n i0", "rr a H m aa n"),
        "Allh" to listOf("ll aa h i0", "ll aa h", "ll AA h u0", "ll AA h a", "ll AA h", "ll A"),
        "h*yn" to listOf("h aa * a y n i0", "h aa * a y n")
    )
    /** كلمات ليها نطق واحد (بيتضاف من غير فحص آخر حرف) */
    private val FIXED_ONE: Map<String, String> = mapOf(
        "*lkm" to "* aa l i0 k u1 m", "Th" to "T aa h a", "lknh" to "l aa k i0 nn a h u0", "lknhm" to "l aa k i0 nn a h u1 m",
        "lknkm" to "l aa k i0 nn a k u1 m", "lknkmA" to "l aa k i0 nn a k u0 m aa", "lknnA" to "l aa k i0 nn a n aa",
        "nt" to "n i1 t", "fydyw" to "v i0 d y uu1", "lndn" to "l A n d u1 n"
    )
    private const val KEEP = "h*Ahn'>wl}kmyTtfd"

    private fun fixedWord(word: String): List<String>? {
        val key = word.filter { it in KEEP }
        FIXED_ONE[key]?.let { return it.split(' ') }
        val list = FIXED[key] ?: return null
        val last = if (word.isEmpty()) ' ' else word.last()
        for (p in list) {
            val parts = p.split(' ')
            val tail = parts.last()
            val ok = when (last) {
                'a' -> tail == "a" || tail == "A"
                'A' -> tail == "aa"
                'u' -> tail == "u0"
                'i' -> tail == "i0"
                else -> UNAMBIG[last]?.let { tail == it } ?: (word.isNotEmpty() && tail == last.toString())
            }
            if (ok) return parts
        }
        return null
    }

    private class P(var s: String, val alt: Boolean = false)

    private fun generate(raw: String): MutableList<String> {
        val word = "bb" + raw + "ee"
        var emph = false
        val ph = ArrayList<P>()
        for (i in 2 until word.length - 2) {
            val c = word[i]; val n1 = word[i + 1]; val n2 = word[i + 2]; val p1 = word[i - 1]; val p2 = word[i - 2]
            if ((c in CONS || c == 'w' || c == 'y') && c !in EMPH && c != 'r') emph = false
            if (c in EMPH) emph = true
            if (n1 in EMPH && n1 !in FWD) emph = true
            UNAMBIG[c]?.let { ph.add(P(it)) }
            if (c == 'l') ph.add(P(if (n1 !in DIAC && n1 !in VOWEL_KEYS && n2 == '~') "" else "l"))
            if (c == '~' && p1 != 'w' && p1 != 'y' && ph.isNotEmpty()) { val l = ph.last(); if (!l.alt) l.s += l.s }
            if (c == '|') ph.add(P("<", true))
            if (c == 'p') ph.add(P(if (n1 in DIAC) "t" else ""))
            if (c !in VOWEL_KEYS) continue
            if (c == 'w' || c == 'y') {
                if (n1 in DIAC_NS || n1 == 'A' || n1 == 'Y' || ((n1 == 'w' || n1 == 'y') && !(n2 in DIAC || n2 == 'A' || n2 == 'w' || n2 == 'y')) || (p1 in DIAC_NS && (n1 in CONS || n1 == 'e'))) {
                    if ((c == 'w' && p1 == 'u' && !(n1 == 'a' || n1 == 'i' || n1 == 'A' || n1 == 'Y')) || (c == 'y' && p1 == 'i' && !(n1 == 'a' || n1 == 'u' || n1 == 'A' || n1 == 'Y'))) ph.add(P(v0(c, emph)))
                    else if (n1 == 'A' && c == 'w' && n2 == 'e') ph.add(P(c.toString(), true))
                    else ph.add(P(c.toString()))
                } else if (n1 == '~') {
                    if (p1 == 'a' || (c == 'w' && (p1 == 'i' || p1 == 'y')) || (c == 'y' && (p1 == 'w' || p1 == 'u'))) { ph.add(P(c.toString())); ph.add(P(c.toString())) }
                    else { ph.add(P(v0(c, false))); ph.add(P(c.toString())) }
                } else {
                    ph.add(P(v0(c, emph), (p1 in CONS || p1 == 'u' || p1 == 'i') && n1 == 'e'))
                }
            }
            if (c == 'u' || c == 'i') {
                val last = (n1 in UNAMBIG || n1 == 'l') && n2 == 'e' && word.length > 7
                val base = if (c == 'u') (if (emph) "U" else "u") else (if (emph) "I" else "i")
                ph.add(P(base + (if (last) "1" else "0")))
            }
            if (c == 'a' || c == 'A' || c == 'Y') {
                if (c == 'A' && (p1 == 'w' || p1 == 'k') && p2 == 'b') ph.add(P("a", true))
                else if (c == 'A' && (p1 == 'u' || p1 == 'i')) { }
                else if (c == 'A' && p1 == 'w' && n1 == 'e') ph.add(P("aa", true))
                else if ((c == 'A' || c == 'Y') && n1 == 'e') ph.add(P(v0(c, emph), true))
                else ph.add(P(v0(c, emph)))
            }
        }
        return ph.filter { it.s.isNotEmpty() }.map { it.s }.toMutableList()
    }

    private val LONGS = setOf("aa", "uu0", "ii0", "AA", "UU0", "II0")

    private fun tidy(p: MutableList<String>): MutableList<String> {
        var prev = ""
        val del = ArrayList<Int>()
        for (i in p.indices) {
            val c = p[i]
            if (c in LONGS && prev.lowercase() == c.substring(1).lowercase()) { del.add(i - 1); val b = p[(i - 1 + p.size) % p.size]; p[i] = b.substring(0, 1) + b }
            if ((c == "u0" || c == "i0") && prev.lowercase() == c.lowercase()) { del.add(i - 1); p[i] = p[(i - 1 + p.size) % p.size] }
            if ((c == "y" || c == "w") && prev == c) { p[i - 1] = p[i - 1] + p[i - 1]; del.add(i) }
            prev = c
        }
        for (k in del.indices.reversed()) { var at = del[k]; if (at < 0) at += p.size; if (at in p.indices) p.removeAt(at) }
        return p
    }

    private fun word(w: String): List<String> {
        val fixed = fixedWord(w)
        if (fixed != null) return tidy(fixed.toMutableList())
        return tidy(generate(w))
    }

    private fun preprocess(u0: String): List<String> {
        var u = u0.replace("AF", "F").replace("\u0640", "").replace("o", "").replace("aA", "A").replace("aY", "Y").replace(" A", " ")
            .replace("F", "an").replace("N", "un").replace("K", "in").replace("|", ">A")
            .replace("i~", "~i").replace("a~", "~a").replace("u~", "~u")
            .replace("Ai", "<i").replace("Aa", ">a").replace("Au", ">u")
        u = Regex("^>([^auAw])").replace(u) { ">a" + it.groupValues[1] }
        u = Regex(" >([^auAw ])").replace(u) { " >a" + it.groupValues[1] }
        u = Regex("<([^i])").replace(u) { "<i" + it.groupValues[1] }
        u = Regex("(\\S)(\\.|\\?|,|!)").replace(u) { it.groupValues[1] + " " + it.groupValues[2] }
        return u.split(' ')
    }

    /** بيسيب الحروف والتشكيل وعلامات الوقف بس — أي رمز تاني مالوش نطق في الموديل */
    fun clean(ar: String): String {
        val sb = StringBuilder()
        for (ch in ar) {
            val c = when (ch) { '،', '؛', ';', ':', '…' -> ','; '؟' -> '?'; 'ٱ' -> 'ا'; 'گ' -> 'ج'; 'پ' -> 'ب'; 'ڤ' -> 'ف'; else -> ch }
            if (c in AR_BW || c in PUNCT) sb.append(c) else if (c != '\u0640' && c != '\u0670') sb.append(' ')
        }
        return sb.toString().replace(Regex("\\s+"), " ").trim()
    }

    /** نص عربي مشكول ← رموز FastPitch (منفصلة بمسافات) */
    fun tokens(ar: String): List<String> {
        val bw = clean(ar).map { AR_BW[it] ?: it }.joinToString("")
        if (bw.isEmpty()) return emptyList()
        val words = ArrayList<MutableList<String>>()
        for (w in preprocess(bw)) {
            if (w.length == 1 && w[0] in PUNCT && words.isNotEmpty()) words.last().add(w)
            else if (w.length == 1 && w[0] in PUNCT) words.add(mutableListOf(w))
            else words.add(word(w).toMutableList())
        }
        val out = words.joinToString(" + ") { it.joinToString(" ") }
            .replace("sil", "").replace("+", "_+_").split(Regex("\\s+")).filter { it.isNotEmpty() }.toMutableList()
        var i = 0
        while (i < out.size) {
            val p = out[i]
            if (p.length == 2 && p !in VOWELS && p[0] == p[1]) { out[i] = p[0].toString(); out.add(i + 1, "_dbl_") }
            VOWELS[out[i]]?.let { out[i] = it }
            i++
        }
        out.add("_+_"); out.add("_eos_")
        return out
    }

    private val VOWELS: Map<String, String> = mapOf(
        "aa" to "aa", "AA" to "aa", "uu0" to "uu", "uu1" to "uu", "UU0" to "uu", "UU1" to "uu", "ii0" to "ii", "ii1" to "ii", "II0" to "ii", "II1" to "ii",
        "a" to "a", "A" to "a", "u0" to "u", "u1" to "u", "U0" to "u", "U1" to "u", "i0" to "i", "i1" to "i", "I0" to "i", "I1" to "i"
    )

    fun ids(ar: String): LongArray = tokens(ar).mapNotNull { ID[it] }.toLongArray()
}
