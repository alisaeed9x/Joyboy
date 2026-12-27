package com.tttt.subtitler

/**
 * (v1532) قاعدة محايدة لمحركات «تفريغ ثم ترجمة» بسيطة (سحابي أو على الجهاز): مابتعرفش اسم أي محرك.
 * المحرك الفعلي بيطبّق بس: transcribe (صوت ← مقاطع) و translate (نصوص ← نصوص) وإعداداته الخاصة.
 * الباتش = مقطع بطول chunkSec(). مفيش رجوع صامت لأي محرك تاني: أي فشل بيظهر في اللوج وعلامة ❌.
 * التقدم بيتحفظ في ملف خاص بالمحرك (Store.forNs). ما اتجرّبش على جهاز.
 */
abstract class SimpleEngine(
    private val conf: Conf, private val openSource: () -> AudioSource, store0: Store?, protected val host: Host, private val engId: String
) : EngineBackend {
    /** مقطع مفرَّغ: بداية/نهاية بالثواني نسبة لبداية الصوت المبعوت + النص */
    class Seg(val start: Double, val end: Double, val text: String)

    protected abstract fun chunkSec(): Int
    /** يفرّغ صوت WAV 16kHz mono. يرمي استثناء عند الفشل. lang = لغة الكلام لو معروفة (فاضي = تلقائي). يرجّع اللغة المكتشفة لو عرفها */
    protected abstract fun transcribe(wav: ByteArray, durSec: Double, lang: String, log: (String) -> Unit): Pair<String, List<Seg>>
    /** يترجم نصوص ← نفس العدد والترتيب. null = جملة فشلت. يرمي استثناء عند فشل الشبكة/المفتاح */
    protected abstract fun translate(texts: List<String>, srcLang: String, dialect: String, log: (String) -> Unit): List<String?>
    /** رسالة عند عدم جاهزية المحرك (مفتاح/موديل ناقص) — null = جاهز */
    protected abstract fun notReady(): String?
    protected open fun maxFails(): Int = 3
    /** مقطع اتعلّم ❌ وسببه اتحل (مثلًا حاجة ناقصة اتنزّلت): يتعاد لوحده */
    protected open fun unblocked(i: Int): Boolean = false
    /** بيتنده لما الحلقة تخلص (تحرير الذاكرة/الموديل) */
    protected open fun onClose() {}
    /** (v1568) false = مفيش تثبيت للغة الجلسة (وضع «متعدد»): كل مقطع بيكتشف لغته وبيترجم منها */
    protected open fun langLock(): Boolean = true
    /** (v1761) false = المحرك مابيعتمدش على الصوت (قراءة هاردسب من الفريمات): أدوات الصوت (تنقية/متكلمين/هلوسة/ترقيم) مابتتطبقش */
    protected open fun audioTools(): Boolean = true
    /** (v1904) رقم المقطع اللي الحلقة شغّالة عليه دلوقتي (للمحركات اللي بتفرّغ مقاطع جاية بالتوازي أو بتحتفظ بسياق) */
    @Volatile protected var curChunk = -1

    private val store: Store? = store0?.forNs(engId)
    private val lock = Any()
    @Volatile private var subsL: List<Sub> = emptyList()
    private val doneC = HashSet<Int>()
    private val failedC = HashMap<Int, Int>()
    private val inflightC = HashSet<Int>()
    @Volatile private var cursor = 0
    @Volatile private var sticky = false
    @Volatile private var only: Int = -1
    @Volatile private var stopFlag = false
    @Volatile private var stoppedFlag = true
    @Volatile private var running = false
    @Volatile private var closed = false
    @Volatile private var srcLang = ""
    @Volatile private var durKnown = 0.0
    @Volatile private var finishedOnce = false
    @Volatile private var src: AudioSource? = null
    private val ch: Int get() = chunkSec().coerceAtLeast(10)

    override val subs: List<Sub> get() = subsL
    override var paused = false
    override var userPaused = false
    override var keepGoing = true
    override var convDialect = ""
    override var transOnly = false
    override var toneStyle = ""
    override var toneStrength = ""
    override var titleHint = ""
    override var skipIfBaseLang = false
    override var baseSkipped = false
    override var baseLangCode = ""
    override val refiningSegs: List<DoubleArray> get() = emptyList()
    override val versions: List<TrVersion> get() = versionsL
    private val versionsL = ArrayList<TrVersion>()
    override var persistBlocked = false
    override var onFreshRun: (() -> Unit)? = null
    override var origView = false
    override var imported = false
    override var markRetro = false
    override var headless = false
    override var onFinished: ((Boolean) -> Unit)? = null
    override var fatal: String? = null

    private fun dur(): Double { val d = maxOf(durKnown, host.playerDuration(), try { src?.durationSec() ?: 0.0 } catch (_: Throwable) { 0.0 }); return d }
    private fun cStart(i: Int): Double = i.toDouble() * ch
    private fun cEnd(i: Int, d: Double): Double = minOf(cStart(i + 1), if (d > 0) d else cStart(i + 1))
    private fun chunkCount(): Int { val d = dur(); if (d <= 0) return 0; var i = 0; while (cStart(i) < d) i++; return i }
    private fun subCount(i: Int): Int = subsL.count { it.chunk == i }

    override fun coveredSec(): Double = synchronized(lock) { val d = dur(); doneC.sumOf { cEnd(it, d) - cStart(it) }.coerceAtLeast(0.0) }
    override fun pendingCount(): Int = 0
    override fun coverageSegs(): List<DoubleArray> = Coverage.spans(subsL, 2.0)
    override fun pendingSegs(): List<DoubleArray> = emptyList()
    override fun inflightSegs(): List<DoubleArray> = synchronized(lock) { val d = dur(); inflightC.map { doubleArrayOf(cStart(it), cEnd(it, d)) } }
    override fun batches(): List<BatchInfo> {
        val d = dur(); if (d <= 0) return emptyList()
        val out = ArrayList<BatchInfo>()
        synchronized(lock) {
            for (i in 0 until chunkCount()) {
                val mark = when {
                    i in inflightC -> "⏳"
                    (failedC[i] ?: 0) >= maxFails() -> "❌"
                    i in doneC -> if (subCount(i) == 0) "🔇" else "✅"
                    (failedC[i] ?: 0) > 0 -> "🔁"
                    else -> "▫"
                }
                out.add(BatchInfo(i, cStart(i), cEnd(i, d), mark, subCount(i)))
            }
        }
        return out
    }
    override fun batchRows(): List<Pair<String, Boolean>> {
        val c = (host.position() / ch).toInt().coerceAtLeast(0)
        val out = ArrayList<Pair<String, Boolean>>()
        synchronized(lock) {
            for (i in maxOf(0, c - 1)..c + 6) {
                if (cStart(i) >= dur() && dur() > 0) break
                val m = when { i in inflightC -> "⏳"; (failedC[i] ?: 0) >= maxFails() -> "❌"; i in doneC -> "✅"; else -> "▫" }
                out.add(("${i + 1} " + m) to (i == c))
            }
        }
        return out
    }
    override fun problems(): List<BatchInfo> {
        val d = dur(); if (d <= 0) return emptyList()
        return synchronized(lock) { failedC.filter { it.value >= maxFails() }.keys.sorted().map { BatchInfo(it, cStart(it), cEnd(it, d), "❌", subCount(it)) } }
    }
    override fun failedCount(): Int = synchronized(lock) { failedC.count { it.value >= maxFails() } }
    override fun fullyDone(): Boolean { val n = chunkCount(); if (n == 0) return false; return synchronized(lock) { (0 until n).all { it in doneC } } }
    override fun chunkOfSec(sec: Double): Int = (sec.coerceAtLeast(0.0) / ch).toInt()
    override fun chunkStartSec(i: Int): Double = cStart(i)
    override fun charactersNow(): List<Chr> = emptyList()
    override fun analyzeCharsNow(report: (String) -> Unit, done: (List<Chr>) -> Unit) { report("المحرك ده مابيحلّلش الشخصيات"); done(emptyList()) }

    override fun translateFrom(sec: Double) { only = -1; sticky = false; cursor = chunkOfSec(sec); paused = false; userPaused = false }
    override fun translateFromStart() { only = -1; sticky = true; cursor = 0; paused = false; userPaused = false }
    private fun redo(from: Int, to: Int, keep: Boolean) {
        synchronized(lock) {
            val n = chunkCount().let { if (it == 0) 100000 else it }
            for (i in from..(if (to < 0) n else to)) { doneC.remove(i); failedC.remove(i) }
            if (!keep) subsL = subsL.filter { s -> s.chunk < from || (to >= 0 && s.chunk > to) }
        }
        persist(true); host.changed()
    }
    override fun redoAll(keep: Boolean) { try { onFreshRun?.invoke() } catch (_: Throwable) {}; redo(0, -1, keep); only = -1; sticky = true; cursor = 0; paused = false }
    override fun redoFrom(i: Int, keep: Boolean) { redo(i, -1, keep); only = -1; sticky = true; cursor = i; paused = false }
    override fun redoOnly(i: Int, keep: Boolean) { redo(i, i, keep); only = i; cursor = i; paused = false }
    override fun setDialect(d: String) { convDialect = d }
    override fun adoptDialect(d: String) { convDialect = d }
    override fun applyConf(c: Conf) {}
    override fun saveNow() { persist(true) }
    override fun stop() { stopFlag = true; paused = true }
    override fun awaitStopped(ms: Long) { val t0 = System.currentTimeMillis(); while (!stoppedFlag && System.currentTimeMillis() - t0 < ms) try { Thread.sleep(50) } catch (_: InterruptedException) { return } }
    override fun reopen(): Boolean { if (running) return false; stopFlag = false; paused = false; closed = false; return true }
    override fun importSubs(l: List<Sub>) { subsL = l; imported = l.isNotEmpty() }
    override fun markAllDone(lastEnd: Double) { synchronized(lock) { val d = maxOf(dur(), lastEnd); var i = 0; while (cStart(i) < d) { doneC.add(i); i++ } } }
    override fun retryProblems(): Int { var n = 0; synchronized(lock) { for (k in failedC.filter { it.value >= maxFails() }.keys.toList()) { failedC.remove(k); doneC.remove(k); n++ } }; if (n > 0) { stopFlag = false; paused = false }; return n }
    override fun retryFailed() { retryProblems() }
    override fun removeDuplicates(): Int {
        var n = 0
        synchronized(lock) { val seen = HashSet<String>(); val out = ArrayList<Sub>(); for (s in subsL) { val k = "%.1f|%s".format(s.start, s.original); if (seen.add(k)) out.add(s) else n++ }; if (n > 0) subsL = out }
        if (n > 0) { persist(true); host.changed() }
        return n
    }
    override fun saveVersion(name: String, dialect: String) { synchronized(lock) { versionsL.add(TrVersion(name, subsL, dialect.ifBlank { convDialect })) } }
    override fun applyVersion(i: Int): Int { val v = synchronized(lock) { versionsL.getOrNull(i) } ?: return 0; subsL = v.subs; persist(true); host.changed(); return v.subs.size }
    override fun recap(upToSec: Double, report: (String) -> Unit, done: (String) -> Unit) { report("الملخّص مش متاح في المحرك ده"); done("") }
    override fun rewriteAll(label: String, instruction: String, fromSec: Double, report: (String) -> Unit, done: (Int) -> Unit) { report("إعادة الصياغة مش متاحة في المحرك ده"); done(0) }
    override fun refineWholeNow(report: (String) -> Unit, done: (Int) -> Unit) { report("التنقيح مش متاح في المحرك ده"); done(0) }
    override fun correctPronounsNow(report: (String) -> Unit, done: (Int) -> Unit) { report("تصحيح الضمائر مش متاح في المحرك ده"); done(0) }
    override fun peekSaved(): SavedPeek? {
        val s = store?.load() ?: return null
        if (s.subs.isEmpty()) return null
        var cov = s.done.sumOf { (it[1] - it[0]).coerceAtLeast(0.0) }
        if (cov <= 0.0) cov = s.subs.sumOf { (it.end - it.start).coerceAtLeast(0.0) }
        return SavedPeek(s.subs.size, cov, s.subs.maxOf { it.end })
    }
    override fun durationSec(): Double = dur()
    override fun load(): Double {
        val s = store?.load() ?: return 0.0
        synchronized(lock) {
            if (s.chunkSec == ch) {
                subsL = s.subs; srcLang = s.srcLang
                val d = dur()
                for (r in s.done) { var i = (r[0] / ch).toInt(); while (cStart(i) < r[1] - 0.5) { if (cStart(i) >= r[0] - 0.5 && (cEnd(i, maxOf(d, r[1])) <= r[1] + 0.5)) doneC.add(i); i++ } }
                for (r in s.failed) failedC[(r[0] / ch).toInt()] = maxFails()
            }
        }
        return s.pos
    }
    override fun loadSnapshot(list: List<Sub>) { subsL = list }
    override fun toolState(): Pair<String, Float> = Pair("", 0f)
    override fun restoreBackup(): Int = 0

    private fun persist(force: Boolean = false) {
        val st = store ?: return
        if (persistBlocked) return
        if (closed && !force) return
        val saved = synchronized(lock) {
            val d = dur()
            val dn = doneC.sorted().map { doubleArrayOf(cStart(it), cEnd(it, d)) }
            val fr = failedC.filter { it.value >= maxFails() }.keys.sorted().map { doubleArrayOf(cStart(it), cStart(it + 1)) }
            Saved(ch, srcLang, true, subsL, dn, fr, emptyList(), emptyList(), emptyMap(), host.position(), 0, emptyMap(), emptyList(), imported)
        }
        try { st.save(saved) } catch (e: Exception) { host.log("⚠ تعذر حفظ التقدم: " + (e.message ?: "").take(80)) }
    }

    /** الحلقة الرئيسية: بتتنده من خيط خلفي مرة واحدة. بتفضل شغّالة (بتنام لما مفيش شغل) لحد stop() */
    override fun run() {
        if (running) { paused = false; stopFlag = false; return }
        running = true; stoppedFlag = false; stopFlag = false; closed = false
        ToolBox.impactReset()   // (v1694 — بطلب علي) تصفير عدادات التأثير مع بداية كل رن
        ModelReport.translation(engId) { host.log(it) }
        try {
            val nr = notReady()
            if (nr != null) { fatal = nr; host.log("⛔ " + nr); host.notice(nr); onFinished?.invoke(false); return }
            val s = try { openSource() } catch (e: Throwable) { fatal = "فتح الصوت فشل: " + (e.message ?: "").take(80); host.log("⛔ " + fatal); onFinished?.invoke(false); return }
            src = s; durKnown = try { s.durationSec() } catch (_: Throwable) { 0.0 }
            try {
                while (!stopFlag && !closed) {
                    if (paused || userPaused) { sleep(300); continue }
                    val i = nextChunk()
                    if (i < 0) {
                        if (!finishedOnce && fullyDone()) { finishedOnce = true; persist(true); host.log("✅ كل المقاطع خلصت"); ToolBox.impactLog(engId) { host.log(it) }; onFinished?.invoke(true) }   // (v1694) سطر تأثير فعلي لكل أداة
                        if (only >= 0) { only = -1 }
                        sleep(500); continue
                    }
                    finishedOnce = false
                    doChunk(s, i)
                }
            } finally { try { s.close() } catch (_: Throwable) {}; src = null }
        } finally { persist(true); try { onClose() } catch (_: Throwable) {}; running = false; stoppedFlag = true }
    }
    private fun sleep(ms: Long) { try { Thread.sleep(ms) } catch (_: InterruptedException) {} }

    private fun nextChunk(): Int {
        val n = chunkCount(); if (n == 0) return -1
        val o = only
        synchronized(lock) {
            if (o >= 0) return if (o in doneC || (failedC[o] ?: 0) >= maxFails()) -1 else o
            val start = if (sticky) cursor.coerceIn(0, n - 1) else maxOf(cursor, chunkOfSec(host.position())).coerceIn(0, n - 1)
            for (k in 0 until n) { val i = (start + k) % n; if (i !in doneC && ((failedC[i] ?: 0) < maxFails() || unblocked(i))) return i }
        }
        return -1
    }

    private fun doChunk(s: AudioSource, i: Int) {
        val d = dur()
        synchronized(lock) { inflightC.add(i) }; host.changed()
        try {
            curChunk = i
            val w = s.wav(cStart(i), cEnd(i, d))
            if (w == null || w.silent) { synchronized(lock) { doneC.add(i); failedC.remove(i) }; if (!sticky && only < 0) cursor = i + 1; persist(); host.changed(); return }
            val t0 = System.currentTimeMillis()
            var wBytes = w.bytes; var wDur = w.durSec
            if (audioTools()) try { val pre = ToolBox.preAsr(engId, w.bytes, { host.log(it) }); if (pre != null) { wBytes = pre.first; wDur = pre.second } } catch (_: Throwable) {}   // (v1586) تنقية GTCRN قبل التفريغ (v1694: التعليق كان بيقول «+ قص الصمت VAD» وده مش بيحصل هنا — عيب 18)
            val (dl, segs0) = transcribe(wBytes, wDur, srcLang, { host.log(it) })
            if (langLock() && srcLang.isEmpty() && dl.isNotBlank() && segs0.count { it.text.isNotBlank() } >= 3 && segs0.map { it.text.trim().lowercase() }.distinct().size >= 3) { srcLang = dl; host.log("🔒 لغة الكلام اتثبّتت للجلسة: " + dl) }   // (v1568) langLock=false («متعدد») = كل مقطع بلغته · (v1582) شرط 3 نصوص مختلفة: رد منهار (20×«أنت») كان بيثبّت لغة الهلوسة ويكبّرها في باقي الجلسة
            val segs = if (!audioTools()) segs0.filter { it.text.isNotBlank() } else try { ToolBox.tagSpeakers(engId, wBytes, ToolBox.cleanHallucinations(engId, wBytes, segs0.filter { it.text.isNotBlank() }, { host.log(it) }), { host.log(it) }) } catch (_: Throwable) { segs0.filter { it.text.isNotBlank() } }   // (v1586) تقسيم المتكلمين
            val texts = if (!audioTools()) segs.map { it.text.trim() } else try { ToolBox.punctuate(segs.map { it.text.trim() }, srcLang.ifBlank { dl }, { host.log(it) }) } catch (_: Throwable) { segs.map { it.text.trim() } }   // (v1586) ترقيم قبل الترجمة (en/zh)
            val tr: List<String?> = if (texts.isEmpty()) emptyList() else if (transOnly) texts else {
                var r = translate(texts, srcLang.ifBlank { dl }, convDialect, { host.log(it) })
                if (r.any { it == null }) {
                    val miss = r.indices.filter { r[it] == null }
                    val again = translate(miss.map { texts[it] }, srcLang.ifBlank { dl }, convDialect, { host.log(it) })
                    val m = r.toMutableList(); for ((q, k) in miss.withIndex()) m[k] = again.getOrNull(q); r = m
                }
                r
            }
            host.log("🌐 ترجمة " + texts.size + " جملة · " + (if (transOnly) "تفريغ بس (من غير ترجمة)" else "ناجحة " + tr.count { it != null } + " · فاشلة " + tr.count { it == null }))   // (v1717) تشخيص «مفيش ترجمة»: لوج واضح للعدد والنوع
            val bad = tr.count { it == null }
            if (bad > 0 && bad * 10 > texts.size) throw java.io.IOException("الترجمة رجّعت ناقصة ($bad من ${texts.size})")
            val base = w.startSec
            val made = segs.mapIndexed { k, g ->
                val t = tr.getOrNull(k)
                Sub(base + g.start, base + maxOf(g.end, g.start + 0.5), texts[k], t ?: texts[k], "unknown", "unknown", "none", emptyList(), emptyList(), false, t == null, i, src = engId)
            }
            synchronized(lock) {
                val cur = subsL.filter { it.chunk != i }.toMutableList(); cur.addAll(made); cur.sortBy { it.start }
                subsL = cur; doneC.add(i); failedC.remove(i)
            }
            try { for (s in made) CheckLog.trAdd(engId, "صوتي", s.start, s.original, s.translated) } catch (_: Throwable) {}   // (v1719) لوج الترجمة اللايف
            host.log("✅ مقطع ${i + 1}: ${made.size} جملة · ${(System.currentTimeMillis() - t0) / 1000}ث")
            if (!sticky && only < 0) cursor = i + 1
            persist(); host.changed()
        } catch (e: Throwable) {
            if (stopFlag || closed) return
            if (e is NoticeSegErr) {   // رسالة بتظهر مكان ترجمة المقطع، والمقطع يفضل ❌ عشان يتعاد
                val m = e.message ?: ""
                synchronized(lock) {
                    val cur = subsL.filter { it.chunk != i }.toMutableList()
                    cur.add(Sub(cStart(i), cEnd(i, d), m, m, "unknown", "unknown", "none", emptyList(), emptyList(), false, false, i, src = engId))
                    cur.sortBy { it.start }; subsL = cur; failedC[i] = maxFails()
                }
                host.log("⚠ مقطع ${i + 1}: " + m); persist(); return
            }
            val n = synchronized(lock) { val v = (failedC[i] ?: 0) + 1; failedC[i] = v; v }
            val msg = (e.message ?: e.javaClass.simpleName).take(160)
            host.log("⚠ مقطع ${i + 1} فشل ($n/${maxFails()}): " + msg)
            if (n >= maxFails()) host.notice("❌ مقطع ${i + 1} فشل: " + msg)
            if (e is FatalEngineErr) { fatal = e.message; synchronized(lock) { failedC[i] = maxFails() }; stopFlag = true; onFinished?.invoke(false) }
            else sleep(1500L * n)
        } finally { synchronized(lock) { inflightC.remove(i) }; host.changed() }
    }
}

/** خطأ مش قابل للإعادة (مفتاح غلط/ناقص): بيوقف الجلسة برسالة واضحة بدل إعادات بلا فايدة */
class FatalEngineErr(m: String) : Exception(m)

/** المقطع مايتفرّغش دلوقتي: النص يظهر للمستخدم مكان الترجمة */
class NoticeSegErr(m: String) : Exception(m)

/** (v1532) تنظيف عام لمخرجات التفريغ: عبارات هلوسة معروفة بتطلع على الصمت/الموسيقى. محايد (مشترك بين محركات التفريغ) */
object AsrClean {
    /** WAV 16kHz mono PCM16 ← عينات float (null لو الصيغة مش مدعومة أو الصوت قصير جدًا) */
    fun pcm(b: ByteArray): FloatArray? {
        if (b.size < 46 || b[0] != 'R'.code.toByte()) return null
        val rate = (b[24].toInt() and 255) or ((b[25].toInt() and 255) shl 8) or ((b[26].toInt() and 255) shl 16)
        val ch = (b[22].toInt() and 255)
        if (rate != 16000 || ch != 1) return null
        val n = (b.size - 44) / 2
        if (n < 1600) return null
        val out = FloatArray(n)
        var o = 44
        for (i in 0 until n) { out[i] = ((b[o].toInt() and 255) or (b[o + 1].toInt() shl 8)).toShort() / 32768f; o += 2 }
        return out
    }
    /** (v1586) WAV 16kHz mono PCM16 ← عينات float (عكس pcm()) */
    fun wav(pcm: FloatArray): ByteArray? {
        if (pcm.size < 1600) return null
        val n = pcm.size
        val out = ByteArray(44 + n * 2)
        out[0] = 82; out[1] = 73; out[2] = 70; out[3] = 70   // RIFF
        le32(out, 4, 36 + n * 2)
        out[8] = 87; out[9] = 65; out[10] = 86; out[11] = 69   // WAVE
        out[12] = 102; out[13] = 109; out[14] = 116; out[15] = 32   // fmt_
        le32(out, 16, 16); le16(out, 20, 1); le16(out, 22, 1); le32(out, 24, 16000); le32(out, 28, 32000); le16(out, 32, 2); le16(out, 34, 16)
        out[36] = 100; out[37] = 97; out[38] = 116; out[39] = 97   // data
        le32(out, 40, n * 2)
        var o = 44
        for (i in 0 until n) { val v = (pcm[i].coerceIn(-1f, 1f) * 32767).toInt(); out[o] = (v and 255).toByte(); out[o + 1] = ((v shr 8) and 255).toByte(); o += 2 }
        return out
    }
    private fun le32(b: ByteArray, o: Int, v: Int) { b[o] = (v and 255).toByte(); b[o + 1] = ((v shr 8) and 255).toByte(); b[o + 2] = ((v shr 16) and 255).toByte(); b[o + 3] = ((v shr 24) and 255).toByte() }
    private fun le16(b: ByteArray, o: Int, v: Int) { b[o] = (v and 255).toByte(); b[o + 1] = ((v shr 8) and 255).toByte() }
    fun isHallucination(t: String): Boolean {
        val n = t.lowercase().replace(Regex("[\\p{P}\\p{S}\\s]+"), " ").trim()
        if (n.isEmpty()) return t.isNotBlank()   // (v1582) علامات ترقيم/رموز بس من غير حروف («.»/«…») = بقايا هلوسة — كانت بتعدّي لأن الفلتر بيشيل الترقيم قبل الفحص
        if (n.contains("نانسي قنقر")) return true
        if (n.contains("do not translate") || n == "لا تترجم" || n.contains("transcribe the audio exactly")) return true
        if (n.replace("ـ", "") == "ال" || (n.none { it.isLetter() } && n.length <= 6)) return true
        if (n.length < 45 && ((n.contains("اشترك") && n.contains("القنا")) || (n.contains("subscribe") && n.contains("channel")))) return true
        return n == "thanks for watching" || n == "thank you for watching" || n == "please subscribe" || n == "شكرا للمشاهدة" || n == "شكرا على المشاهدة"
    }
}
