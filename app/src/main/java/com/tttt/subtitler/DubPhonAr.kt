package com.tttt.subtitler

/**
 * (v2234) قارئ النطق العربي الفصيح للنص المتشكّل — منقول من nipponjo/tts_arabic (مبني على Arabic-Phonetiser لنوار حلبي، CC BY-NC 4.0).
 * [njIds] أرقام رموز موديل nipponjo · [ipa] نفس النطق برموز IPA زي espeak (لأصوات Piper).
 * كوتلن صافي من غير أي اعتماد على أندرويد.
 */
object DubPhonAr {
    private val A2B: Map<Char, Char> = ("\u0628b\u0630*\u0637T\u0645m\u062at\u0631r\u0638Z\u0646n\u062b^\u0632z\u0639E\u0647h" +
        "\u062cj\u0633s\u063ag\u062dH\u0642q\u0641f\u062ex\u0635S\u0634$\u062fd\u0636D\u0643k\u0623>\u0621'\u0626}\u0624&" +
        "\u0625<\u0622|\u0627A\u0649Y\u0629p\u064ay\u0644l\u0648w\u064bF\u064cN\u064dK\u064ea\u064fu\u0650i\u0651~\u0652o")
        .chunked(2).associate { it[0] to it[1] }

    private const val PLAIN = "b*Tmtr Zn^zEhjsgHqfxS\$dDk"
    private const val HAMZA = ">'}&<"
    private const val CONS = "><}&'bt^jHxd*rzs\$SDTZEgfqklmnh|"
    private const val EMPH = "DSTZgxq"
    private const val DIAC = "oauiFNK~"
    private const val DIAC_NS = "oauiFNK"
    private val PUNCT = setOf(".", ",", "?", "!")

    private val FIXED: Map<String, List<String>> = mapOf(
        "h*A" to listOf("h aa * aa", "h aa * a"), "h*h" to listOf("h aa * i0 h i0", "h aa * i1 h"),
        "h*An" to listOf("h aa * aa n i0", "h aa * aa n"), "h&lA'" to listOf("h aa < u0 l aa < i0", "h aa < u0 l aa <"),
        "*lk" to listOf("* aa l i0 k a", "* aa l i0 k"), "k*lk" to listOf("k a * aa l i0 k a", "k a * aa l i1 k"),
        ">wl}k" to listOf("< u0 l aa < i0 k a", "< u0 l aa < i1 k"), "lkn" to listOf("l aa k i0 nn a", "l aa k i1 n"),
        "lknk" to listOf("l aa k i0 nn a k a", "l aa k i0 nn a k i0"), "AlrHmn" to listOf("rr a H m aa n i0", "rr a H m aa n"),
        "Allh" to listOf("ll aa h i0", "ll aa h", "ll AA h u0", "ll AA h a", "ll AA h", "ll A"),
        "h*yn" to listOf("h aa * a y n i0", "h aa * a y n")
    )
    /** كلمات بنطق واحد من غير شرط على آخر حرف */
    private val FIXED1: Map<String, String> = mapOf(
        "*lkm" to "* aa l i0 k u1 m", "Th" to "T aa h a", "lknh" to "l aa k i0 nn a h u0", "lknhm" to "l aa k i0 nn a h u1 m",
        "lknkm" to "l aa k i0 nn a k u1 m", "lknkmA" to "l aa k i0 nn a k u0 m aa", "lknnA" to "l aa k i0 nn a n aa",
        "nt" to "n i1 t", "fydyw" to "v i0 d y uu1", "lndn" to "l A n d u1 n"
    )

    private fun fixed(word: String): List<String>? {
        val last = if (word.isEmpty()) "" else word.substring(word.length - 1)
        val accept: (String) -> Boolean = when (last) {
            "a" -> { p -> p == "a" || p == "A" }
            "A" -> { p -> p == "aa" }
            "u" -> { p -> p == "u0" }
            "i" -> { p -> p == "i0" }
            else -> {
                if (last.isNotEmpty() && (last[0] != ' ' && PLAIN.indexOf(last[0]) >= 0 || HAMZA.indexOf(last[0]) >= 0)) {
                    val c = if (HAMZA.indexOf(last[0]) >= 0) "<" else last
                    { p -> p == c }
                } else { p -> last.contains(p) }
            }
        }
        val key = word.filter { "h*Ahn'>wl}kmyTtfd".indexOf(it) >= 0 }
        FIXED1[key]?.let { return it.split(' ') }
        val l = FIXED[key] ?: return null
        return l.firstOrNull { accept(it.substringAfterLast(' ')) }?.split(' ')
    }

    private fun word(w0: String): List<String> {
        if (w0 in PUNCT) return listOf(w0)
        fixed(w0)?.let { return tidy(it) }
        var em = false
        val w = "bb" + w0 + "ee"
        val ph = ArrayList<String>()
        for (i in 2 until w.length - 2) {
            val c = w[i]; val n1 = w[i + 1]; val n2 = w[i + 2]; val p1 = w[i - 1]; val p2 = w[i - 2]
            if ((c in CONS || c == 'w' || c == 'y') && c !in EMPH) em = false
            if (c in EMPH) em = true
            if (n1 in EMPH && n1 != 'g' && n1 != 'x') em = true
            if (c != ' ' && c in PLAIN) ph.add(c.toString())
            if (c in HAMZA) ph.add("<")
            if (c == 'l') ph.add(if (n1 !in DIAC && n1 !in "AYwyaui" && n2 == '~') "" else "l")
            if (c == '~' && p1 != 'w' && p1 != 'y' && ph.isNotEmpty()) ph[ph.size - 1] = ph.last() + ph.last()
            if (c == '|') ph.add("<")
            if (c == 'p') ph.add(if (n1 in DIAC) "t" else "")
            if (c !in "AYwyaui") continue
            val long = when (c) { 'w' -> if (em) "UU0" else "uu0"; 'y' -> if (em) "II0" else "ii0"; else -> "" }
            if (c == 'w' || c == 'y') {
                val cs = c.toString()
                if (n1 in DIAC_NS || n1 == 'A' || n1 == 'Y' || ((n1 == 'w' || n1 == 'y') && n2 !in DIAC && n2 !in "Awy") ||
                    (p1 in DIAC_NS && (n1 in CONS || n1 == 'e'))) {
                    if ((c == 'w' && p1 == 'u' && n1 !in "aiAY") || (c == 'y' && p1 == 'i' && n1 !in "auAY")) ph.add(long)
                    else ph.add(cs)
                } else if (n1 == '~') {
                    if (p1 == 'a' || (c == 'w' && (p1 == 'i' || p1 == 'y')) || (c == 'y' && (p1 == 'w' || p1 == 'u'))) { ph.add(cs); ph.add(cs) }
                    else { ph.add(long); ph.add(cs) }
                } else ph.add(long)
            }
            if (c == 'u' || c == 'i') {
                val mild = (n1 != ' ' && (n1 in PLAIN || n1 == 'l')) && n2 == 'e' && w.length > 7
                val base = if (c == 'u') (if (em) "U" else "u") else (if (em) "I" else "i")
                ph.add(base + if (mild) "1" else "0")
            }
            if (c == 'a' || c == 'A' || c == 'Y') {
                if (c == 'A' && (p1 == 'w' || p1 == 'k') && p2 == 'b') ph.add("a")
                else if (c == 'A' && (p1 == 'u' || p1 == 'i')) { }
                else if (c == 'A' && p1 == 'w' && n1 == 'e') ph.add("aa")
                else if (c == 'a') ph.add(if (em) "A" else "a")
                else ph.add(if (em) "AA" else "aa")
            }
        }
        return tidy(ph.filter { it.isNotEmpty() })
    }

    private fun tidy(src: List<String>): List<String> {
        val p = ArrayList(src)
        var prev = ""
        val del = ArrayList<Int>()
        for (i in p.indices) {
            val x = p[i]
            if (i > 0 && x in listOf("aa", "uu0", "ii0", "AA", "UU0", "II0") && prev.equals(x.substring(1), true)) { del.add(i - 1); p[i] = p[i - 1].substring(0, 1) + p[i - 1] }
            if (i > 0 && (x == "u0" || x == "i0") && prev.equals(x, true)) { del.add(i - 1); p[i] = p[i - 1] }
            if (i > 0 && (x == "y" || x == "w") && prev == x) { p[i - 1] = p[i - 1] + p[i - 1]; del.add(i) }
            prev = x
        }
        for (i in del.reversed()) if (i in p.indices) p.removeAt(i)
        return p
    }

    private val PUNCT_MAP = mapOf('\u060C' to ',', '\u061B' to ',', '\u061F' to '?', ':' to ',')

    /** علامات عربي ← علامات الموديل، وأي حاجة برّه العربي بتتشال (اللاتيني كان هيتقري كـBuckwalter) */
    private fun prepare(t: String): String {
        val sb = StringBuilder()
        for (ch in t) {
            val c = PUNCT_MAP[ch] ?: ch
            if (c == '\u0640') continue
            if (c in '\u0600'..'\u06FF' || c == '.' || c == ',' || c == '?' || c == '!') sb.append(c)
            else if (c.isWhitespace()) sb.append(' ')
        }
        return sb.toString().replace(Regex(" +"), " ").trim()
    }

    private fun words(text: String): List<List<String>> {
        var u = prepare(text).map { A2B[it] ?: it }.joinToString("")
        for ((a, b) in listOf("AF" to "F", "o" to "", "aA" to "A", "aY" to "Y", " A" to " ", "F" to "an", "N" to "un", "K" to "in",
            "|" to ">A", "i~" to "~i", "a~" to "~a", "u~" to "~u", "Ai" to "<i", "Aa" to ">a", "Au" to ">u")) u = u.replace(a, b)
        u = u.replace(Regex("^>([^auAw])"), ">a$1").replace(Regex(" >([^auAw ])"), " >a$1")
        u = u.replace(Regex("<([^i])"), "<i$1").replace(Regex("(\\S)([.?,!])"), "$1 $2")
        val out = ArrayList<ArrayList<String>>()
        for (w in u.split(' ')) {
            if (w == "-" || w == "sil") { out.add(arrayListOf("sil")); continue }
            val p = word(w)
            if (w in PUNCT && out.isNotEmpty()) out.last().addAll(p) else out.add(ArrayList(p))
        }
        return out
    }

    private val VOWEL = mapOf("aa" to "aa", "AA" to "aa", "uu0" to "uu", "uu1" to "uu", "UU0" to "uu", "UU1" to "uu",
        "ii0" to "ii", "ii1" to "ii", "II0" to "ii", "II1" to "ii", "a" to "a", "A" to "a", "u0" to "u", "u1" to "u",
        "U0" to "u", "U1" to "u", "i0" to "i", "i1" to "i", "I0" to "i", "I1" to "i")

    private const val DBL = "_dbl_"
    private const val SEP = "_+_"

    private fun tokens(ws: List<List<String>>): List<String> {
        val t = ArrayList<String>()
        for ((k, w) in ws.withIndex()) {
            if (k > 0) t.add(SEP)
            for (x in w) if (x != "sil" && x.isNotEmpty()) t.add(x)
        }
        var i = 0
        while (i < t.size) {
            val x = t[i]
            if (x.length == 2 && x !in VOWEL && x[0] == x[1]) { t[i] = x.substring(0, 1); t.add(i + 1, DBL) }
            VOWEL[t[i]]?.let { t[i] = it }
            i++
        }
        return t
    }

    private val SYMBOLS = listOf("_pad_", "_eos_", "_sil_", DBL, SEP, ".", ",", "?", "!", "<", "b", "t", "^", "j", "H", "x", "d",
        "*", "r", "z", "s", "\$", "S", "D", "T", "Z", "E", "g", "f", "q", "k", "l", "m", "n", "h", "w", "y", "v", "a", "u", "i", "aa", "uu", "ii")

    /** أرقام رموز nipponjo — فاضي لو مفيش حرف عربي يتنطق */
    fun njIds(text: String): IntArray {
        val t = tokens(words(text))
        if (t.none { SYMBOLS.indexOf(it) > 8 }) return IntArray(0)
        return (t + SEP + "_eos_").map { SYMBOLS.indexOf(it) }.filter { it >= 0 }.toIntArray()
    }

    private val IPA = mapOf("<" to "ʔ", "b" to "b", "t" to "t", "^" to "θ", "j" to "dʒ", "H" to "ħ", "x" to "χ", "d" to "d", "*" to "ð",
        "r" to "r", "z" to "z", "s" to "s", "\$" to "ʃ", "S" to "s̪", "D" to "dˤ", "T" to "t̪", "Z" to "ðˤ", "E" to "ʕ", "g" to "ɣ",
        "f" to "f", "q" to "q", "k" to "k", "l" to "l", "m" to "m", "n" to "n", "h" to "h", "w" to "w", "y" to "j", "v" to "v",
        "a" to "a", "u" to "u", "i" to "i", "aa" to "aː", "uu" to "uː", "ii" to "iː")
    private val VOW = setOf("a", "u", "i", "aa", "uu", "ii")

    /** النبرة العربية: المقطع الأخير لو تقيل جدًا، وإلا قبل الأخير لو تقيل، وإلا اللي قبله */
    private fun stressAt(w: List<String>): Int {
        val v = w.indices.filter { w[it] in VOW }
        if (v.size < 2) return v.firstOrNull() ?: -1
        fun codas(k: Int): Int {
            val end = if (k + 1 < v.size) v[k + 1] else w.size
            val n = (v[k] + 1 until end).count { w[it] !in PUNCT }
            return if (k + 1 < v.size) (n - 1).coerceAtLeast(0) else n
        }
        val last = v.size - 1
        val longLast = w[v[last]].length == 2
        if ((longLast && codas(last) >= 1) || codas(last) >= 2) return v[last]
        if (w[v[last - 1]].length == 2 || codas(last - 1) >= 1 || v.size == 2) return v[last - 1]
        return v[last - 2]
    }

    fun ipa(text: String): String {
        val words = ArrayList<ArrayList<String>>()
        words.add(ArrayList())
        for (x in tokens(words(text))) {
            if (x == SEP) words.add(ArrayList())
            else if (x == DBL) words.last().lastOrNull()?.let { words.last().add(it) }
            else words.last().add(x)
        }
        return words.filter { it.isNotEmpty() }.joinToString(" ") { w ->
            val st = stressAt(w)
            val sb = StringBuilder()
            for ((i, x) in w.withIndex()) {
                if (i == st) sb.append('ˈ')
                sb.append(IPA[x] ?: x)
            }
            sb.toString()
        }
    }
}
