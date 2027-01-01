package com.tttt.subtitler

/** منطق نقي للمشغّل (متختبر في PlayerLogicTest) */
object PlayerLogic {
    /** (v1851 — A10) عتبة «اتشاف» واحدة لكل التطبيق: الريل والقوايم والمكتبة بيستخدموا نفس الرقم بدل ٩٥٪ هنا و٩٢٪ هناك */
    const val DONE_FRAC = 0.95
    val speeds = listOf(0.25f, 0.5f, 1f, 1.5f, 2f, 3f)   // (v1882 — طلب علي) ١٫٢٥ و١٫٧٥ و٠٫٧٥ اتشالوا: القايمة ٠٫٢٥ · ٠٫٥ · ١ · ١٫٥ · ٢ · ٣
    val fitNames = listOf("احتواء", "ملء (قص)", "تمديد", "100%")

    fun nextSpeed(cur: Float): Float { val i = speeds.indexOfFirst { Math.abs(it - cur) < 0.01f }; return speeds[(i + 1) % speeds.size] }
    val tvSpeeds = listOf(1f, 1.25f, 1.5f, 2f, 3f, 0.5f, 0.75f)
    fun nextTvSpeed(cur: Float): Float { val i = tvSpeeds.indexOfFirst { Math.abs(it - cur) < 0.01f }; return tvSpeeds[(i + 1) % tvSpeeds.size] }

    /** (v1845 — بطلب علي) محطات سلايدر السرعة اللي بيتسحب عليه: 0.25× · 0.5× · 1× · 2× · 3× */
    val SPEED_STOPS = floatArrayOf(0.25f, 0.5f, 1f, 1.5f, 2f, 3f)   // (v1882 — طلب علي) ٠٫٢٥ · ٠٫٥ · ١ · ١٫٥ · ٢ · ٣ (شيل ١٫٢٥ و١٫٧٥)

    /** أقرب محطة لسرعة [cur] بعد سحب [dx] بكسل، خطوة [stepPx] لكل محطة — منطق نقي (متختبر) */
    fun speedStopAt(cur: Float, dx: Float, stepPx: Float): Float {
        val i0 = SPEED_STOPS.indexOfFirst { Math.abs(it - cur) < 0.01f }.let { if (it < 0) 0 else it }   // (v1854) البداية من ١×
        val i = if (stepPx <= 0f) i0 else (i0 + Math.round(dx / stepPx).toInt()).coerceIn(0, SPEED_STOPS.size - 1)
        return SPEED_STOPS[i]
    }
    fun speedLabel(s: Float) = (if (s == s.toInt().toFloat()) s.toInt().toString() else s.toString()) + "x"

    /** مقاس الفيديو جوه الحاوية: 0 = احتواء، 1 = ملء بالقص، 2 = تمديد، 3 = طبيعي 1:1 */
    fun fitSize(boxW: Int, boxH: Int, vw: Int, vh: Int, mode: Int): Pair<Int, Int> {
        if (vw <= 0 || vh <= 0 || boxW <= 0 || boxH <= 0) return boxW to boxH
        if (mode == 2) return boxW to boxH
        if (mode == 3) return vw to vh
        val sc = if (mode == 1) maxOf(boxW.toFloat() / vw, boxH.toFloat() / vh) else minOf(boxW.toFloat() / vw, boxH.toFloat() / vh)
        return Math.round(vw * sc) to Math.round(vh * sc)
    }

    /** فهرس الجملة الحالية في قايمة مرتبة بالبداية (-1 لو مفيش). offsetMs بيزحزح توقيت الترجمة */
    fun currentIndex(starts: LongArray, ends: LongArray, posMs: Long, offsetMs: Long): Int {
        val t = posMs - offsetMs
        var lo = 0; var hi = starts.size - 1; var r = -1
        while (lo <= hi) { val m = (lo + hi) ushr 1; if (starts[m] <= t) { r = m; lo = m + 1 } else hi = m - 1 }
        return if (r >= 0 && t <= ends[r]) r else -1
    }

    /** كل الجمل الشغالة دلوقتي (بترتيب البداية). الجملة الإضافية لازم تتداخل مع الأساسية minOverlapMs على الأقل
     *  عشان فروق الحدود الصغيرة بين جملتين ورا بعض مايبانش كأنها كلام متداخل. */
    fun activeIndices(starts: LongArray, ends: LongArray, posMs: Long, offsetMs: Long, minOverlapMs: Long = 400L, maxN: Int = 3): List<Int> {
        val t = posMs - offsetMs
        var lo = 0; var hi = starts.size - 1; var r = -1
        while (lo <= hi) { val m = (lo + hi) ushr 1; if (starts[m] <= t) { r = m; lo = m + 1 } else hi = m - 1 }
        if (r < 0) return emptyList()
        val cand = ArrayList<Int>()
        for (j in r downTo maxOf(0, r - 8)) if (ends[j] >= t) cand.add(j)
        if (cand.isEmpty()) return emptyList()
        val p = cand[0]   // أحدث جملة بدأت وماخلصتش
        val keep = ArrayList<Int>(); keep.add(p)
        for (j in cand.drop(1)) if (minOf(ends[j], ends[p]) - maxOf(starts[j], starts[p]) >= minOverlapMs) keep.add(j)
        return keep.sorted().takeLast(maxN)
    }

    /** تقسيم الجملة الطويلة لأجزاء متوازنة (حوالي thresh كلمات أو أقل لكل جزء). جملة قصيرة أو فيها سطور = جزء واحد */
    fun splitParts(text: String, thresh: Int): List<String> {
        val w = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (thresh < 1 || w.size <= thresh || text.contains('\n')) return listOf(text)
        val n = (w.size + thresh - 1) / thresh; val per = (w.size + n - 1) / n
        return w.chunked(per).map { it.joinToString(" ") }
    }
    /** (v1045) عرض بالتتابع: الجملة بتتقسم عند علامة الفصل (. ! ? ؟ … ، , ؛ ;) وكل جزء بيظهر لوقته (بالتناسب مع طوله على مدة الجملة) وبعدين اللي بعده.
     *  جزء أقل من كلمتين بيتضم لجاره، وجزء طويل من غير علامة (أكتر من maxWords) بيتقسم بالتساوي. جملة قصيرة/فيها سطور/مدتها ما تكفيش (أقل من 700ms للجزء) = جزء واحد. */
    private val SEQ_SPLIT = Regex("(?<=[.!?؟…،,؛;])\\s+")
    fun seqParts(text: String, durMs: Long, maxWords: Int): List<String> {
        val t = text.trim()
        if (t.isEmpty() || t.contains('\n')) return listOf(text)
        fun wc(x: String) = x.trim().split(Regex("\\s+")).count { it.isNotEmpty() }
        val merged = ArrayList<String>()
        for (p in SEQ_SPLIT.split(t).filter { it.isNotBlank() }) {
            if (merged.isNotEmpty() && (wc(p) < 2 || wc(merged.last()) < 2)) merged[merged.size - 1] = merged.last() + " " + p else merged.add(p)
        }
        val out = ArrayList<String>()
        for (p in merged) out.addAll(if (wc(p) > maxWords) splitParts(p, maxWords) else listOf(p))
        if (out.size <= 1 || durMs / out.size < 700L) return listOf(text)
        return out
    }
    /** (v169) سطرين فوق بعض (مش أجزاء بالتتابع):
     *  - لو فيه فاصلة/نقطة/؟/!/… → التقسيم عند علامة الترقيم الأقرب للنص (الأول فوق والتاني تحت).
     *  - لو مفيش علامة وعرض النص أكبر من limitPx (70% من عرض الفيديو) → بالنص بالظبط بالكلمات (10 و10 مش 18 و2).
     *  - غير كده الجملة سطر واحد. measure = عرض النص بالبكسل بنفس الخط. */
    private val PUNCT_END = Regex("[.!?؟…،,؛]$")
    fun twoLines(text: String, limitPx: Float, measure: (String) -> Float): String {
        if (text.contains('\n')) return text
        val w = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (w.size < 2) return text
        // أحسن نقطة تقسيم عند علامة ترقيم: الأقرب لنص الكلمات (بالحروف) — كل سطر لازم فيه كلمة على الأقل
        val len = w.map { it.length + 1 }; val total = len.sum()
        var best = -1; var bestD = Int.MAX_VALUE; var acc = 0
        for (i in 0 until w.size - 1) {
            acc += len[i]
            if (i >= 1 && w.size - i - 1 >= 2 && PUNCT_END.containsMatchIn(w[i])) {   // كل سطر كلمتين على الأقل
                val dd = Math.abs(total / 2 - acc); if (dd < bestD) { bestD = dd; best = i } }
        }
        if (best >= 0) return w.subList(0, best + 1).joinToString(" ") + "\n" + w.subList(best + 1, w.size).joinToString(" ")
        if (measure(w.joinToString(" ")) <= limitPx) return text
        // مفيش علامة: بالنص بالكلمات (لو الكلمات الطويلة بتخلّي الفرق كبير نختار أقرب نقطة للتوازن بالعرض)
        var cut = (w.size + 1) / 2; var bd = Float.MAX_VALUE
        for (k in maxOf(1, w.size / 2 - 1)..minOf(w.size - 1, (w.size + 1) / 2 + 1)) {
            val d = Math.abs(measure(w.subList(0, k).joinToString(" ")) - measure(w.subList(k, w.size).joinToString(" ")))
            if (d < bd) { bd = d; cut = k }
        }
        return w.subList(0, cut).joinToString(" ") + "\n" + w.subList(cut, w.size).joinToString(" ")
    }
    /** أي جزء يظهر دلوقتي: التوقيت موزّع على مدة الجملة بالتناسب مع عدد كلمات كل جزء (البداية والنهاية الأصليتين ما بيتغيروش) */
    fun partIndex(startMs: Long, endMs: Long, t: Long, parts: List<String>, byChars: Boolean = false): Int {
        if (parts.size <= 1) return 0
        val wc = parts.map { if (byChars) maxOf(1, it.count { c -> !c.isWhitespace() }) else maxOf(1, it.trim().split(Regex("\\s+")).size) }; val total = wc.sum()
        val frac = ((t - startMs).toDouble() / (endMs - startMs).coerceAtLeast(1)).coerceIn(0.0, 0.9999)
        var acc = 0
        for (i in parts.indices) { acc += wc[i]; if (frac < acc.toDouble() / total) return i }
        return parts.size - 1
    }

    /** ترتيب المتحدثين المتداخلين: لو كلهم ليهم speaker_tag رقم مختلف بيترتبوا بيه (1 فوق)، وإلا بترتيب البداية */
    fun orderSpeakers(subs: List<Sub>): List<Sub> {
        if (subs.size < 2) return subs
        val tags = subs.map { it.speakerTag.trim().toIntOrNull() }
        val base = if (tags.all { it != null } && tags.toSet().size == subs.size) subs.sortedBy { it.speakerTag.trim().toInt() } else subs
        return base.sortedBy { if (it.faint) 0 else 1 }   // الخافت فوق، والعادي تحته (الترتيب ثابت جوه كل مجموعة)
    }

    const val FAINT_TAG = "🔈 (صوت خافت) "

    private val AR_DIGITS = "٠١٢٣٤٥٦٧٨٩"
    fun arNum(n: Int) = n.toString().map { AR_DIGITS[it - '0'] }.joinToString("")

    /** جملة واحدة للعرض: لو أكتر من متحدث بيتكلموا مع بعض بتتجمّع كل واحد في سطر وقبله شرطة (- ) */
    fun combine(subs: List<Sub>): Sub? {
        if (subs.isEmpty()) return null
        if (subs.size == 1) return if (subs[0].faint) subs[0].copy(translated = FAINT_TAG + subs[0].translated.ifBlank { subs[0].original }) else subs[0]
        fun line(i: Int, t: String) = if (subs[i].faint) FAINT_TAG + t else "- " + t
        val tr = subs.mapIndexed { i, x -> line(i, x.translated.ifBlank { x.original }) }.joinToString("\n")
        val og = subs.mapIndexed { i, x -> line(i, x.original) }.joinToString("\n")
        val pv = if (subs.all { it.pivot.isNotBlank() }) subs.mapIndexed { i, x -> line(i, x.pivot) }.joinToString("\n") else ""
        return subs[0].copy(start = subs.minOf { it.start }, end = subs.maxOf { it.end }, original = og, translated = tr,
            people = subs.flatMap { it.people }.distinct(), places = subs.flatMap { it.places }.distinct(),
            isContinuation = false, overlap = true, pivot = pv)
    }

    fun clock(ms: Long): String {
        val s = ms / 1000
        return if (s >= 3600) String.format("%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) else String.format("%02d:%02d", s / 60, s % 60)
    }
    fun srtTime(ms: Long) = String.format("%02d:%02d:%02d,%03d", ms / 3600000, ms / 60000 % 60, ms / 1000 % 60, ms % 1000)
    fun toSrt(subs: List<Sub>, offsetMs: Long = 0): String {
        val sb = StringBuilder(); var n = 1
        for (q in subs.sortedBy { it.start }) {
            val a = maxOf(0L, (q.start * 1000).toLong() + offsetMs); val b = maxOf(a, (q.end * 1000).toLong() + offsetMs)
            sb.append("${n++}\n${srtTime(a)} --> ${srtTime(b)}\n${if (q.translated.isEmpty()) q.original else q.withSpeaker(q.translated)}\n\n")
        }
        return sb.toString()
    }
    /** (v153) SRT بالنص الأصلي المستخرج (من غير الترجمة) — لتحميله من الإعدادات */
    fun toSrtOriginal(subs: List<Sub>, offsetMs: Long = 0): String {
        val sb = StringBuilder(); var n = 1
        for (q in subs.sortedBy { it.start }) {
            if (q.isSound || q.original.isBlank()) continue
            val a = maxOf(0L, (q.start * 1000).toLong() + offsetMs); val b = maxOf(a, (q.end * 1000).toLong() + offsetMs)
            sb.append("${n++}\n${srtTime(a)} --> ${srtTime(b)}\n${q.original.trim()}\n\n")
        }
        return sb.toString()
    }
    /** نسبة التغطية % */
    fun percent(coveredSec: Double, durSec: Double) = if (durSec <= 0) 0 else (coveredSec / durSec * 100).toInt().coerceIn(0, 100)

    /** استيراد SRT بسيط: بيرجّع (start,end,text) بالثواني */
    fun parseSrt(text: String): List<Triple<Double, Double, String>> {
        val rx = Regex("(\\d+):(\\d+):(\\d+)[,.](\\d+)\\s*-->\\s*(\\d+):(\\d+):(\\d+)[,.](\\d+)")
        fun sec(h: String, m: String, s: String, ms: String) = h.toInt() * 3600.0 + m.toInt() * 60 + s.toInt() + ms.padEnd(3, '0').take(3).toInt() / 1000.0
        val out = ArrayList<Triple<Double, Double, String>>()
        for (blk in text.replace("\r", "").split(Regex("\n\\s*\n"))) {
            val lines = blk.trim().lines(); val i = lines.indexOfFirst { rx.containsMatchIn(it) }
            if (i < 0) continue
            val g = rx.find(lines[i])!!.groupValues
            val body = lines.drop(i + 1).joinToString("\n").trim()
            if (body.isNotEmpty()) out.add(Triple(sec(g[1], g[2], g[3], g[4]), sec(g[5], g[6], g[7], g[8]), body))
        }
        return out
    }
}
