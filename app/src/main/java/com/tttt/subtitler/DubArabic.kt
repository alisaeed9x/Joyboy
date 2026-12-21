package com.tttt.subtitler

import java.text.Normalizer

/**
 * (v2155) الواجهة العربية لمحرك Tiny-Voca — نقل Kotlin مطابق للمصدر الرسمي للموديل:
 * oddadmix/tiny-voca-arabic-v2.1 → code/arabic_frontend.py + code/numbers.py + code/text.py (Apache-2.0).
 *
 * اللي بندخله: نص عربي **مشكول** (التشكيل مرحلة مستقلة قبله — خطة الدبلجة القسم ١ و٣.٣)، فمفيش CATT هنا.
 * اللي بنطلعه: tokens (أرقام الرموز الـ٤٩) + stress (0/1 لكل رمز) — نفس مدخلات ONNX في بطاقة الموديل.
 * القواعد: شمسية/قمرية، همزة الوصل وحذفها، الشدة، التنوين، التاء المربوطة، الصيغ الوقفية، التفخيم، ونبر المقطع.
 * ملاحظة: ده نقل آلي من المصدر — أي فرق في النطق يتصلّح هنا بمقارنة samples/ الرسمية على الجهاز.
 */
object DubArabic {
    // ===== الرموز بترتيب onnx/model.json بالحرف (الترتيب جزء من الموديل — ممنوع يتغيّر) =====
    const val PAD = "<pad>"
    const val BOS = "<bos>"
    const val EOS = "<eos>"
    const val SP = "<sp>"
    const val UNK = "<unk>"
    const val MAX_TOKENS = 500   // بطاقة الموديل: 500 فونيم / ٣٢ ثانية كحد أقصى للاستدعاء

    val SYMBOLS: List<String> = listOf(
        PAD, BOS, EOS, SP, UNK,
        ",", ".", "?", "!", ";", ":", "…",
        "b", "d", "dʒ", "dˤ", "f", "h", "j", "k", "l", "lˤ", "m", "n", "q", "r", "s", "sˤ",
        "t", "tˤ", "w", "x", "z", "ð", "ðˤ", "ħ", "ɣ", "ʃ", "ʔ", "ʕ", "θ",
        "a", "i", "u", "aː", "iː", "uː", "ɑ", "ɑː"
    )
    private val SYM_ID: Map<String, Long> = SYMBOLS.withIndex().associate { it.value to it.index.toLong() }
    private val PHONE_SET: Set<String> = SYMBOLS.drop(12).toSet()
    private val PUNCTUATION: Set<String> = setOf(",", ".", "?", "!", ";", ":", "…")

    /** نتيجة التحويل: معرّفات الرموز + النبر لكل رمز */
    class Ph(val ids: LongArray, val stress: LongArray) { val size: Int get() = ids.size }

    // ===== الحروف والحركات =====
    private const val FATHA = "\u064E"
    private const val DAMMA = "\u064F"
    private const val KASRA = "\u0650"
    private const val SUKUN = "\u0652"
    private const val SHADDA = "\u0651"
    private const val FATHATAN = "\u064B"
    private const val DAMMATAN = "\u064C"
    private const val KASRATAN = "\u064D"
    private const val DAGGER = "\u0670"

    private val MARKS: Set<Char> = setOf(FATHA[0], DAMMA[0], KASRA[0], SUKUN[0], SHADDA[0], FATHATAN[0], DAMMATAN[0], KASRATAN[0], DAGGER[0])
    private val SHORT: Map<Char, String> = mapOf(FATHA[0] to "a", DAMMA[0] to "u", KASRA[0] to "i")
    private val TANWEEN: Map<Char, String> = mapOf(FATHATAN[0] to "a", DAMMATAN[0] to "u", KASRATAN[0] to "i")

    private val CONS: Map<Char, String> = mapOf(
        'ء' to "ʔ", 'أ' to "ʔ", 'إ' to "ʔ", 'ؤ' to "ʔ", 'ئ' to "ʔ", 'ب' to "b", 'ت' to "t", 'ث' to "θ",
        'ج' to "dʒ", 'ح' to "ħ", 'خ' to "x", 'د' to "d", 'ذ' to "ð", 'ر' to "r", 'ز' to "z", 'س' to "s",
        'ش' to "ʃ", 'ص' to "sˤ", 'ض' to "dˤ", 'ط' to "tˤ", 'ظ' to "ðˤ", 'ع' to "ʕ", 'غ' to "ɣ", 'ف' to "f",
        'ق' to "q", 'ك' to "k", 'ل' to "l", 'م' to "m", 'ن' to "n", 'ه' to "h", 'و' to "w", 'ي' to "j", 'ة' to "t"
    )
    private val SUN: Set<Char> = "تثدذرزسشصضطظلن".toSet()
    private val EMPHATIC: Set<String> = setOf("sˤ", "dˤ", "tˤ", "ðˤ", "q", "lˤ")
    private val BACKING_BEFORE: Set<String> = setOf("x", "ɣ", "r")
    private val VOWELS: Set<String> = setOf("a", "i", "u", "aː", "iː", "uː", "ɑ", "ɑː")
    private val LONG: Set<String> = setOf("aː", "iː", "uː", "ɑː")
    private val SHORTEN: Map<String, String> = mapOf("aː" to "a", "iː" to "i", "uː" to "u", "ɑː" to "ɑ")
    private const val PAUSE_PUNCT = "،,.؟?!:;؛…"

    private val PUNCT_MAP: Map<String, String> = mapOf(
        "،" to ",", "," to ",", "." to ".", "؟" to "?", "?" to "?", "!" to "!", "؛" to ";", ";" to ";", ":" to ":", "…" to "…"
    )

    /** كلمات شاذة/فيها حركة طويلة مخفية (نفس جدول المصدر بالحرف) */
    private val LEXICON: Map<String, String> = mapOf(
        "هذا" to "haːðaː", "هذه" to "haːðihi", "هذان" to "haːðaːni", "هذين" to "haːðajni", "هؤلاء" to "haːʔulaːʔi",
        "ذلك" to "ðaːlika", "ذلكم" to "ðaːlikum", "تلك" to "tilka", "لكن" to "laːkin", "لكنه" to "laːkinnahu",
        "لكنها" to "laːkinnahaː", "لكنني" to "laːkinnaniː", "لكني" to "laːkinniː", "أولئك" to "ʔulaːʔika", "هكذا" to "haːkaðaː",
        "الله" to "ʔallˤaːh", "والله" to "wallˤaːhi", "بالله" to "billaːhi", "لله" to "lillaːhi", "الرحمن" to "ʔarraħmaːn",
        "إله" to "ʔilaːh", "طه" to "tˤaːhaː", "داود" to "daːwuːd", "عمرو" to "ʕamr", "مئة" to "miʔa", "مائة" to "miʔa"
    )

    // ═══════════════════ الأرقام (code/numbers.py) ═══════════════════
    private val ONES = listOf("صفر", "واحد", "اثنان", "ثلاثة", "أربعة", "خمسة", "ستة", "سبعة", "ثمانية", "تسعة")
    private val TEENS = listOf("عشرة", "أحد عشر", "اثنا عشر", "ثلاثة عشر", "أربعة عشر", "خمسة عشر", "ستة عشر", "سبعة عشر", "ثمانية عشر", "تسعة عشر")
    private val TENS = listOf("", "", "عشرون", "ثلاثون", "أربعون", "خمسون", "ستون", "سبعون", "ثمانون", "تسعون")
    private val HUNDREDS = listOf("", "مائة", "مئتان", "ثلاثمائة", "أربعمائة", "خمسمائة", "ستمائة", "سبعمائة", "ثمانمائة", "تسعمائة")
    private val SCALES = listOf(
        Triple(1_000_000_000L, "مليار", "ملياران") to "مليارات",
        Triple(1_000_000L, "مليون", "مليونان") to "ملايين",
        Triple(1000L, "ألف", "ألفان") to "آلاف"
    )
    private val INDIC = "٠١٢٣٤٥٦٧٨٩۰۱۲۳۴۵۶۷۸۹"
    private val ASCII = "01234567890123456789"

    private fun indicToAscii(s: String): String {
        val b = StringBuilder(s.length)
        for (ch in s) {
            val k = INDIC.indexOf(ch)
            b.append(if (k >= 0) ASCII[k] else ch)
        }
        return b.toString()
    }

    private fun below1000(nIn: Long): String {
        var n = nIn
        val parts = ArrayList<String>()
        val h = (n / 100).toInt(); n %= 100
        if (h > 0 && h < HUNDREDS.size) parts.add(HUNDREDS[h])
        if (n > 0) {
            if (n < 10) parts.add(ONES[n.toInt()])
            else if (n < 20) parts.add(TEENS[(n - 10).toInt()])
            else {
                val t = (n / 10).toInt(); val o = (n % 10).toInt()
                parts.add(if (o > 0) ONES[o] + " و" + TENS[t] else TENS[t])
            }
        }
        return parts.joinToString(" و")
    }

    private fun numberWords(nIn: Long): String {
        var n = nIn
        if (n == 0L) return ONES[0]
        if (n >= 1_000_000_000_000L) return n.toString().map { ONES[it - '0'] }.joinToString(" ")
        val parts = ArrayList<String>()
        for ((sc, few) in SCALES) {
            val (value, one, two) = sc
            val k = n / value; n %= value
            if (k == 0L) continue
            parts.add(when {
                k == 1L -> one
                k == 2L -> two
                k <= 10L -> below1000(k) + " " + few
                else -> below1000(k) + " " + one
            })
        }
        if (n > 0) parts.add(below1000(n))
        return parts.joinToString(" و")
    }

    private val NUM = Regex("(-?)(\\d{1,3}(?:[,٬]\\d{3})+|\\d+)(?:[.٫](\\d+))?(\\s*[%٪])?")

    fun expandNumbers(text: String): String {
        val src = indicToAscii(text)
        val out = NUM.replace(src) { m ->
            val sign = m.groupValues[1]
            val whole = m.groupValues[2].replace(",", "").replace("٬", "")
            val frac = m.groupValues[3].takeIf { m.groups[3] != null } ?: ""
            val pct = m.groupValues[4].takeIf { m.groups[4] != null } ?: ""
            var s = numberWords(whole.toLongOrNull() ?: 0L)
            if (frac.isNotEmpty()) {
                s += " فاصلة " + (if (!frac.startsWith("0")) numberWords(frac.toLongOrNull() ?: 0L)
                else frac.map { ONES[(it - '0').coerceIn(0, 9)] }.joinToString(" "))
            }
            if (sign.isNotEmpty()) s = "سالب $s"
            if (pct.isNotEmpty()) s += " في المائة"
            " $s "
        }
        return out.replace(Regex("[ \t]+"), " ").trim()
    }

    // ═══════════════════ التطبيع والتقطيع ═══════════════════
    fun normalize(text: String): String {
        var t = try { Normalizer.normalize(text, Normalizer.Form.NFC) } catch (_: Throwable) { text }
        t = t.replace("ـ", "")
        t = t.replace(Regex("[\"'«»“”()\\[\\]{}<>*_~`]"), " ")
        t = t.replace(Regex("\\s*-\\s*"), " ")
        return t.replace(Regex("\\s+"), " ").trim()
    }

    /** [(عبارة, علامة وقف)] — التقسيم عند علامات الوقف (نفس split_phrases) */
    fun splitPhrases(text: String): List<Pair<String, String>> {
        val norm = normalize(text)
        if (norm.isEmpty()) return emptyList()
        val re = Regex("([" + PAUSE_PUNCT + "]+)")
        // Kotlin split مابيرجّعش الفواصل نفسها (عكس بايثون) — كان كل عبارة تانية بتتحسب «علامة» وتترمي
        val out = ArrayList<Pair<String, String>>()
        var from = 0
        for (m in re.findAll(norm)) {
            val ph = norm.substring(from, m.range.first).trim()
            val pu = m.value.take(1)
            if (ph.isNotEmpty()) out.add(ph to pu)
            else if (out.isNotEmpty() && out[out.size - 1].second.isEmpty()) out[out.size - 1] = out[out.size - 1].first to pu
            from = m.range.last + 1
        }
        val rest = norm.substring(from).trim()
        if (rest.isNotEmpty()) out.add(rest to "")
        return out
    }

    // ═══════════════════ الحروف ═══════════════════
    private class Let(var ch: Char, val marks: MutableSet<Char>)

    private fun letters(word: String): MutableList<Let> {
        val out = ArrayList<Let>()
        for (ch in word) {
            if (MARKS.contains(ch) && out.isNotEmpty()) out[out.size - 1].marks.add(ch)
            else if ((ch in '\u0621'..'\u064A') || ch == 'ٱ') out.add(Let(ch, HashSet()))
        }
        return out
    }

    fun stripMarks(s: String): String = s.filter { !MARKS.contains(it) }

    private fun firstMark(marks: Set<Char>, map: Map<Char, String>): Char? = marks.firstOrNull { map.containsKey(it) }

    /** فونيمات كلمة مشكولة → (قايمة (فونيم, اختياري), بدأت بهمزة وصل) */
    private fun wordPhones(word: String, firstInPhrase: Boolean, lastInPhrase: Boolean): Pair<MutableList<Pair<String, Boolean>>, Boolean> {
        val bare = stripMarks(word)
        val out = ArrayList<Pair<String, Boolean>>()
        val lex = LEXICON[bare]
        if (lex != null) {
            var seq = lexTokens(lex)
            if (bare.startsWith("ال") && !firstInPhrase) seq = seq.drop(2).toMutableList()
            if (!lastInPhrase && lex.isNotEmpty() && lex.last() in "aiu" && seq.size > 1) {
                val l = ArrayList<Pair<String, Boolean>>()
                for (k in seq.indices) l.add(seq[k] to (k == seq.size - 1))
                return Pair(l, bare.startsWith("ال"))
            }
            val l = ArrayList<Pair<String, Boolean>>()
            for (s in seq) l.add(s to false)
            return Pair(l, bare.startsWith("ال"))
        }
        val L = letters(word)
        if (L.isEmpty()) return Pair(out, false)
        var wasl = false
        var i = 0
        val pro = ArrayList<Let>()
        while (i < L.size - 2 && L[i].ch in "وفبك" && L[i + 1].ch == 'ا' && L[i + 2].ch == 'ل' && i == 0) {
            pro.add(L[i]); i += 1; break
        }
        var artL = false
        if (i == 0 && L.size > 2 && L[0].ch == 'ل' && L[1].ch == 'ل' && !L[0].marks.contains(SUKUN[0])) {
            out.add("l" to false); out.add("i" to false); i = 1; artL = true
        }
        for (c in pro) {
            val cons = CONS[c.ch] ?: continue
            out.add(cons to false)
            val mk = firstMark(c.marks, SHORT)
            out.add((if (mk != null) SHORT[mk]!! else if (c.ch != 'ب') "a" else "i") to false)
        }
        if (!artL && i < L.size - 1 && (L[i].ch == 'ا' || L[i].ch == 'ٱ') && L[i + 1].ch == 'ل') {
            val nxt = if (i + 2 < L.size) L[i + 2].ch else '\u0000'
            if (pro.isEmpty()) {
                wasl = true
                if (firstInPhrase) { out.add("ʔ" to false); out.add("a" to false) }
            }
            i += 1
            if (nxt in SUN) {
                i += 1
                if (i < L.size && L[i].ch != 'ل' && !L[i].marks.contains(SHADDA[0])) L[i].marks.add(SHADDA[0])
            } else {
                out.add("l" to false); i += 1
            }
        } else if (artL) {
            i = 1
            val nxt = if (L.size > 2) L[2].ch else '\u0000'
            if (nxt in SUN && nxt != 'ل') {
                i = 2
                if (!L[2].marks.contains(SHADDA[0])) L[2].marks.add(SHADDA[0])
            } else {
                out.add("l" to false); i = 2
            }
        } else if (i == 0 && (L[0].ch == 'ا' || L[0].ch == 'ٱ')) {
            wasl = true
            val mk = firstMark(L[0].marks, SHORT)
            if (firstInPhrase) { out.add("ʔ" to false); out.add((if (mk != null) SHORT[mk]!! else "i") to false) }
            i = 1
        }
        val n = L.size
        while (i < n) {
            val c = L[i].ch
            val mm = L[i].marks
            val last = i == n - 1
            val nxt = if (i + 1 < n) L[i + 1] else null
            val prevV = if (out.isNotEmpty()) out[out.size - 1].first else ""
            if (c == 'ا') {
                when {
                    prevV == "a" || prevV == "ɑ" -> out[out.size - 1] = "aː" to false
                    i == n - 1 && n > 1 && L[i - 1].ch == 'و' -> {}
                    i > 0 && L[i - 1].marks.contains(FATHATAN[0]) -> {}
                    else -> out.add("aː" to false)
                }
                i += 1; continue
            }
            if (c == 'آ') { out.add("ʔ" to false); out.add("aː" to false); i += 1; continue }
            if (c == 'ى') {
                if (prevV == "a" || prevV == "ɑ" || prevV.isEmpty()) {
                    if (out.isNotEmpty()) out[out.size - 1] = "aː" to false else out.add("aː" to false)
                } else if (prevV == "i") out[out.size - 1] = "iː" to false
                else out.add("aː" to false)
                i += 1; continue
            }
            if (c == 'و' || c == 'ي') {
                val marked = mm.any { SHORT.containsKey(it) } || mm.any { TANWEEN.containsKey(it) } || mm.contains(SHADDA[0])
                if (!marked) {
                    val shortV = if (c == 'و') "u" else "i"
                    val longV = if (c == 'و') "uː" else "iː"
                    if (prevV == shortV) { out[out.size - 1] = longV to false; i += 1; continue }
                    if ((prevV == "a" || prevV == "ɑ") && mm.contains(SUKUN[0])) {
                        CONS[c]?.let { out.add(it to false) }; i += 1; continue
                    }
                    if (prevV.isEmpty() || VOWELS.contains(prevV)) {
                        if (!mm.contains(SUKUN[0]) && mm.isEmpty() && !VOWELS.contains(prevV)) {
                            out.add(longV to false); i += 1; continue
                        }
                    }
                }
            }
            val cons: String?
            if (c == 'ة') {
                if (lastInPhrase) { i += 1; continue }
                cons = "t"
            } else cons = CONS[c]
            if (cons == null) { i += 1; continue }
            out.add(cons to false)
            if ((c == 'أ' || c == 'إ') && !(mm.any { SHORT.containsKey(it) } || mm.any { TANWEEN.containsKey(it) } || mm.contains(SUKUN[0])) &&
                nxt != null && nxt.ch !in "اوي") {
                mm.add(if (c == 'إ') KASRA[0] else FATHA[0])
            }
            if (mm.contains(SHADDA[0])) out.add(cons to false)
            if (mm.contains(DAGGER[0])) out.add("aː" to false)
            val tv = mm.firstOrNull { TANWEEN.containsKey(it) }
            val sv = mm.firstOrNull { SHORT.containsKey(it) }
            if (tv != null) {
                val v = TANWEEN[tv]!!
                if (lastInPhrase) { if (v == "a" && c != 'ة') out.add("aː" to false) }
                else { out.add(v to true); out.add("n" to true) }
            } else if (sv != null) {
                val v = SHORT[sv]!!
                if (!(last && lastInPhrase)) out.add(v to last)
            }
            i += 1
        }
        return Pair(out, wasl)
    }

    private fun lexTokens(s: String): MutableList<String> {
        val out = ArrayList<String>()
        var i = 0
        val multi = listOf("dʒ", "sˤ", "dˤ", "tˤ", "ðˤ", "lˤ")
        while (i < s.length) {
            var hit: String? = null
            for (m in multi) if (s.startsWith(m, i)) { hit = m; break }
            if (hit != null) { out.add(hit); i += hit.length; continue }
            val c = s[i]
            if (c in 'a'..'z' || c in "ʔʕħθðʃɣχ") {
                if (i + 1 < s.length && s[i + 1] == 'ː') { out.add("" + c + "ː"); i += 2 } else { out.add(c.toString()); i += 1 }
            } else i += 1
        }
        return out
    }

    /** تفخيم: a/aː جنب حرف مطبق أو بعد خ/غ/ر */
    private fun emphasis(seq: List<String>): List<String> {
        val out = seq.toMutableList()
        for (k in out.indices) {
            val p = out[k]
            if (p != "a" && p != "aː") continue
            val prev = if (k > 0) out[k - 1] else ""
            val nxt = if (k + 1 < out.size) out[k + 1] else ""
            if (EMPHATIC.contains(prev) || BACKING_BEFORE.contains(prev) || EMPHATIC.contains(nxt)) out[k] = if (p == "a") "ɑ" else "ɑː"
        }
        return out
    }

    /** نبر المقطع بوزن المقطع (نفس حساب المصدر بالحرف) */
    private fun syllableStress(phones: List<String>): Int {
        val vidx = phones.indices.filter { VOWELS.contains(phones[it]) }
        if (vidx.isEmpty()) return -1
        val syl = ArrayList<Pair<Int, Int>>()
        for (j in vidx.indices) {
            val k = vidx[j]
            val coda = if (j + 1 < vidx.size) (vidx[j + 1] - k - 2) else (phones.size - k - 1)
            val cd = if (coda > 0) coda else 0
            val longV = LONG.contains(phones[k])
            val w = if (!longV && cd == 0) 1 else if (longV && cd == 0) 2 else 3
            syl.add(k to w)
        }
        if (syl.size == 1) return syl[0].first
        if (syl[syl.size - 1].second == 3) return syl[syl.size - 1].first
        if (syl[syl.size - 2].second >= 2 || syl.size == 2) return syl[syl.size - 2].first
        return syl[syl.size - 3].first
    }

    private class X(var p: String, val word: Int, val stress: Int = 0, val optional: Boolean = false)

    /** النص المشكول → رموز + نبر. null = مفيش حاجة تتنطق (زي المصدر) */
    fun phonemize(diacritized: String): Ph? {
        val text = expandNumbers(diacritized)
        val parts = splitPhrases(text)
        if (parts.isEmpty()) return null
        val phones = ArrayList<X>()
        phones.add(X("^", -1))
        var wi = 0
        for ((phrase, punct) in parts) {
            val words = phrase.split(Regex("\\s+")).filter { it.isNotBlank() }
            if (words.isEmpty()) continue
            val pw = ArrayList<Pair<MutableList<Pair<String, Boolean>>, Boolean>>()
            for (j in words.indices) pw.add(wordPhones(words[j], j == 0, j == words.size - 1))
            for (j in 1 until pw.size) {
                if (pw[j].second && pw[j - 1].first.isNotEmpty()) {
                    val prev = pw[j - 1].first
                    val lastP = prev[prev.size - 1].first
                    if (LONG.contains(lastP)) prev[prev.size - 1] = SHORTEN[lastP]!! to false
                    else if (!VOWELS.contains(lastP)) {
                        val bare = stripMarks(words[j - 1])
                        val helper = when {
                            bare in setOf("هم", "أنتم", "لكم", "عليهم", "بكم", "منهم") -> "u"
                            bare == "من" -> "a"
                            else -> "i"
                        }
                        prev.add(helper to false)
                    } else if (prev[prev.size - 1].second) prev[prev.size - 1] = lastP to false
                }
            }
            for (j in 1 until pw.size) {
                if (stripMarks(words[j]) == "الله" && pw[j - 1].first.isNotEmpty() && pw[j - 1].first[pw[j - 1].first.size - 1].first == "i") {
                    val fixed = pw[j].first.map { (if (it.first == "lˤ") "l" else it.first) to it.second }.toMutableList()
                    pw[j] = fixed to pw[j].second
                }
            }
            for (j in pw.indices) {
                val seq = pw[j].first
                if (seq.isEmpty()) continue
                val ps = emphasis(seq.map { it.first })
                val st = syllableStress(ps)
                if (j > 0) phones.add(X(" ", -1))
                for (k in ps.indices) phones.add(X(ps[k], wi, if (k == st) 1 else 0, seq[k].second))
                wi += 1
            }
            phones.add(X(if (punct.isNotEmpty()) punct else " ", -1))
        }
        if (phones.isNotEmpty() && phones[phones.size - 1].p == " ") phones.removeAt(phones.size - 1)
        phones.add(X("$", -1))

        // تجميع الرموز زي text.py: تحويل العلامات، دمج الوقف المتكرر، ومسح المسافة قبل الوقف
        val syms = ArrayList<String>()
        val strs = ArrayList<Long>()
        for (x in phones) {
            val s = when {
                x.p == "^" -> BOS
                x.p == "$" -> EOS
                x.p == " " -> SP
                x.word < 0 -> PUNCT_MAP[x.p] ?: ","
                else -> x.p
            }
            if (PUNCTUATION.contains(s) && syms.isNotEmpty() && PUNCTUATION.contains(syms[syms.size - 1])) continue
            if (PUNCTUATION.contains(s) && syms.isNotEmpty() && syms[syms.size - 1] == SP) {
                syms.removeAt(syms.size - 1); if (strs.isNotEmpty()) strs.removeAt(strs.size - 1)
            }
            syms.add(s); strs.add(if (x.stress != 0) 1L else 0L)
        }
        if (!syms.any { PHONE_SET.contains(it) }) return null
        val ids = LongArray(syms.size) { SYM_ID[syms[it]] ?: 4L }
        val st = LongArray(strs.size) { strs[it] }
        return Ph(ids, st)
    }

    /** اسم الصوت المقروء من فهرس الموديل (بطاقة Tiny-Voca v2.1) */
    val VOICES: List<Pair<String, String>> = listOf(
        "a000" to "مساعد · أنثى", "am6" to "مساعد · ذكر", "nf2" to "أخبار · أنثى", "nm2" to "أخبار · ذكر",
        "sf1" to "حكي · أنثى", "sm3" to "حكي · ذكر", "pf4" to "إعلان · أنثى", "pm2" to "إعلان · ذكر"
    )
}
