package com.tttt.subtitler

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/**
 * (v1529) جلسة محرك جروك: بتقطّع الصوت باتشات، كل باتش يتفرّغ بـ Whisper على جروك، وبعدين (لو مش «تفريغ بس»)
 * النص بيتترجم بموديل gpt-oss على جروك. كل حاجة هنا مستقلة عن جيميناي — بتتكلم مع المشغّل من خلال EngineBackend بس.
 */
class GroqSession(
    conf0: Conf,
    private val openSource: () -> AudioSource,
    private val store: Store?,
    private val host: Host
) : EngineBackend {

    private class Stopped : RuntimeException()

    companion object {
        const val MAX_TRIES = 4
        private const val AR_PROMPT = "Transcribe the audio exactly as spoken, in its own language. لو الكلام عربي، فرّغه بالعامية الطبيعية زي ما بيتقال بالظبط — من غير تحويله لفصحى رسمية ولا ألفاظ قديمة."
        private val CHAT_FALLBACKS = listOf("openai/gpt-oss-20b")
        private const val TR_BATCH = 40
    }

    @Volatile private var conf: Conf = conf0
    private val lock = Any()
    private val owner = CallOwner()

    @Volatile override var subs: List<Sub> = emptyList()
        private set
    @Volatile override var paused = false
    @Volatile override var userPaused = false
    @Volatile override var keepGoing = false
    @Volatile override var convDialect = ""
    @Volatile override var transOnly = false
    @Volatile override var toneStyle = ""
    @Volatile override var toneStrength = ""
    @Volatile override var titleHint = ""
    @Volatile override var skipIfBaseLang = false
    @Volatile override var baseSkipped = false
    @Volatile override var baseLangCode = ""
    @Volatile override var persistBlocked = false
    @Volatile override var onFreshRun: (() -> Unit)? = null
    @Volatile override var origView = false
    @Volatile override var imported = false
    @Volatile override var markRetro = false
    @Volatile override var headless = false
    @Volatile override var onFinished: ((Boolean) -> Unit)? = null
    @Volatile override var fatal: String? = null
    override val refiningSegs: List<DoubleArray> = emptyList()
    private val vers = ArrayList<TrVersion>()
    override val versions: List<TrVersion> get() = synchronized(lock) { vers.toList() }

    @Volatile private var closed = false
    @Volatile private var running = false
    @Volatile private var stoppedFlag = false
    @Volatile private var srcDur = 0.0
    @Volatile private var lockedLang = ""
    @Volatile private var aacBad = false
    @Volatile private var forcedCursor = -1
    @Volatile private var forcedSticky = false
    @Volatile private var lastPos = 0.0
    @Volatile private var srcLang = ""
    @Volatile private var detDone = false
    private var lastKept = ""
    private var pendingSpans: List<DoubleArray> = emptyList()

    private val done = ConcurrentHashMap.newKeySet<Int>()
    private val failed = ConcurrentHashMap<Int, Int>()
    private val incomplete = ConcurrentHashMap.newKeySet<Int>()
    private val inflight = ConcurrentHashMap.newKeySet<Int>()
    private val nextTry = ConcurrentHashMap<Int, Long>()

    private val bad = ConcurrentHashMap.newKeySet<String>()
    private val cool = ConcurrentHashMap<String, Long>()
    @Volatile private var keySig = ""
    private var rr = 0
    @Volatile private var noKeyShown = false

    private fun len(): Double = GroqCfg.chunkSec()
    private fun cStart(i: Int): Double = i * len()
    private fun cEnd(i: Int, d: Double): Double = if (d > 0.0) minOf((i + 1) * len(), d) else (i + 1) * len()
    private fun chunkCount(d: Double): Int = if (d <= 0.0) 0 else Math.ceil(d / len()).toInt()
    private fun dur(): Double {
        val a = srcDur
        if (a > 0.0) return a
        return host.playerDuration()
    }

    private fun tm(sec: Double): String {
        val s = sec.toInt()
        return String.format(java.util.Locale.US, "%d:%02d", s / 60, s % 60)
    }

    private fun nap(ms: Long) {
        var left = ms
        while (left > 0) {
            if (closed) throw Stopped()
            val s = if (left > 100L) 100L else left
            try { Thread.sleep(s) } catch (_: InterruptedException) { throw Stopped() }
            left -= s
        }
        if (closed) throw Stopped()
    }

    // ===== المفاتيح =====

    private fun syncKeys() {
        val sig = GroqKeys.all().joinToString("|")
        if (sig != keySig) {
            keySig = sig
            bad.clear()
            cool.clear()
            fatal = null
            noKeyShown = false
        }
    }

    private fun pickKey(): String? {
        syncKeys()
        val all = GroqKeys.all().filter { it !in bad }
        if (all.isEmpty()) return null
        while (true) {
            val now = System.currentTimeMillis()
            val ready = all.filter { (cool[it] ?: 0L) <= now }
            if (ready.isNotEmpty()) {
                rr++
                return ready[rr % ready.size]
            }
            val soonest = all.minOf { cool[it] ?: 0L }
            val wait = soonest - now
            if (wait > 90000L) throw GroqRateLimit("كل مفاتيح Groq في كوتا — أقرب واحد بعد " + (wait / 1000) + "ث", (wait / 1000).toInt())
            host.status("⏳ جروك: كل المفاتيح في كوتا — انتظار " + (wait / 1000 + 1) + "ث")
            nap(wait + 200L)
        }
    }

    private fun <T> withKey(what: String, f: (String) -> T): T {
        var last: Exception? = null
        for (attempt in 1..MAX_TRIES) {
            if (closed) throw Stopped()
            val key = pickKey() ?: throw (last ?: GroqAuthError("مفيش مفتاح Groq صالح — ضيف أو صحّح مفتاح من الإعدادات ← 🔑 المفاتيح"))
            try {
                return f(key)
            } catch (e: GroqAuthError) {
                bad.add(key)
                last = e
                host.log("🔑 مفتاح جروك مرفوض: " + key.take(8) + "…")
            } catch (e: GroqRateLimit) {
                last = e
                val ws = if (e.waitSec > 0) e.waitSec else 20
                cool[key] = System.currentTimeMillis() + ws * 1000L
                host.log("⏳ جروك كوتا على مفتاح " + key.take(8) + "… — " + ws + "ث")
            } catch (e: GroqBadRequest) {
                throw e
            } catch (e: IOException) {
                last = e
                if (closed) throw Stopped()
                host.log("⚠ " + what + ": " + (e.message ?: "").take(120) + " (محاولة " + attempt + ")")
                nap(2000L * attempt)
            }
        }
        throw last ?: IOException(what + " فشل")
    }

    // ===== التفريغ =====

    private fun sttOnce(key: String, model: String, bytes: ByteArray): GroqApi.Stt {
        val lang = lockedLang
        val prompt = if (lang == "ar") AR_PROMPT else ""
        val isWav = bytes.size > 4 && bytes[0] == 0x52.toByte() && bytes[1] == 0x49.toByte() && bytes[2] == 0x46.toByte() && bytes[3] == 0x46.toByte()
        if (isWav && !aacBad) {
            val m4 = try {
                val pk = AudioEnc.pack(bytes)
                if (pk.mime.endsWith("wav")) null else AudioEnc.toM4a(pk.bytes)
            } catch (_: Throwable) { null }
            if (m4 != null) {
                try {
                    return GroqApi.transcribe(key, model, lang, "chunk.m4a", "audio/mp4", m4, prompt, owner)
                } catch (e: GroqBadRequest) {
                    aacBad = true
                    host.log("⚠ جروك رفض صيغة m4a (" + (e.message ?: "").take(200) + ") — رجعت لـ WAV للجلسة دي")
                }
            }
        }
        return GroqApi.transcribe(key, model, lang, if (isWav) "chunk.wav" else "chunk.m4a", if (isWav) "audio/wav" else "audio/mp4", bytes, prompt, owner)
    }

    private fun transcribe(i: Int, w: WavChunk): List<Sub> {
        val model = GroqCfg.sttModel()
        val st = withKey("تفريغ جروك") { key -> sttOnce(key, model, w.bytes) }
        host.log("⚡ جروك (" + model + "): رجّع " + st.segs.size + " مقطع" + (if (st.lang.isNotEmpty()) " · اللغة: " + st.lang else ""))
        val iso = GroqText.isoOf(st.lang)
        if (lockedLang.isEmpty() && st.segs.count { it.text.isNotBlank() } >= 5 && iso.isNotEmpty()) {
            lockedLang = iso
            srcLang = iso
            detDone = true
            host.log("🔒 لغة جروك اتثبّتت للجلسة: " + iso)
            if (skipIfBaseLang && baseLangCode.isNotBlank() && iso == baseLangCode) {
                baseSkipped = true
                transOnly = true
                host.log("↪ لغة الفيديو هي لغة الأساس — تفريغ بس من غير ترجمة")
            }
        }
        val a = cStart(i)
        val off = w.startSec
        val out = ArrayList<Sub>()
        for (g in st.segs) {
            val t = g.text.trim()
            if (t.isEmpty()) continue
            if (GroqText.isHallucination(t)) {
                host.log("🧹 هلوسة اتشالت: " + t.take(40))
                continue
            }
            if (g.noSpeech > 0.85) continue
            val tn = GroqText.norm(t)
            if (tn.isNotEmpty() && tn == lastKept) continue
            if (tn.isNotEmpty()) lastKept = tn
            if ((t.startsWith("[") && t.endsWith("]")) || (t.startsWith("(") && t.endsWith(")"))) continue
            val s0 = maxOf(a, off + g.start)
            val e0 = maxOf(s0 + 0.3, off + g.end)
            out.add(Sub(
                start = s0, end = e0, original = t, translated = t,
                gender = "unknown", addressee = "unknown", topicGender = "none",
                people = emptyList(), places = emptyList(), isSong = false,
                lowConf = g.avgLogprob != 0.0 && g.avgLogprob < -1.2,
                chunk = i, src = GroqCfg.ID
            ))
        }
        return out
    }

    // ===== الترجمة =====

    private fun targetPrompt(): String {
        val d = convDialect.ifBlank { if (conf.lang == "فصحى") "" else conf.lang }
        val style = toneStyle.ifBlank { conf.style }
        val sb = StringBuilder()
        if (d.isBlank()) {
            sb.append("Translate into Modern Standard Arabic (fusha). ")
        } else {
            sb.append("Translate into the Arabic dialect: ").append(d).append(" — real colloquial speech as native speakers talk, NOT Modern Standard Arabic. ")
            if (d == "مصري") sb.append("Use pure Egyptian Arabic: ده/دي/دول, إيه, ليه, إزاي, فين, إمتى, مين, اللي, مش, مفيش, عايز, دلوقتي, كده, عشان, أوي; present tense with ب (بيقول), future with ه (هعمل), negation ما…ش. ")
        }
        if (TrNorm.style(style) == TrNorm.FAMILY) {
            sb.append("Style: family-friendly — soften profanity, insults and sexual innuendo into mild, polite wording suitable for all ages while keeping the meaning. ")
        } else {
            sb.append("Style: literal — translate exactly what was said with the same words and the same strength of swearing, no softening and no polishing. ")
        }
        sb.append("Translate only what was actually said — do not add words or meanings that are not in the original, and do not remove what is there. ")
        return sb.toString()
    }

    private fun chatCall(texts: List<String>, ctx: List<String>): Array<String?> {
        val sys = "You are a professional subtitle translator. " + targetPrompt() +
            "Keep the meaning, tone, names and numbers; never merge or split items; do not explain. " +
            "The input is a JSON array of objects {\"i\": index, \"t\": text}. Reply with ONLY a JSON array of objects {\"i\": index, \"t\": translation} using the same i values."
        val arrIn = JSONArray()
        for ((k, t) in texts.withIndex()) arrIn.put(JSONObject().put("i", k).put("t", t))
        val sl = srcLang
        val user = (if (sl.isNotEmpty()) "Source language: " + sl + "\n" else "") +
            (if (ctx.isNotEmpty()) "Previous lines for context only (do NOT translate them): " + JSONArray(ctx).toString() + "\n" else "") +
            arrIn.toString()
        val first = GroqCfg.chatModel()
        val cands = (listOf(first) + CHAT_FALLBACKS).distinct()
        var content = ""
        var lastErr: Exception? = null
        var ok = false
        for ((k, m) in cands.withIndex()) {
            try {
                content = withKey("ترجمة جروك") { key -> GroqApi.chat(key, m, sys, user, owner) }
                ok = true
                break
            } catch (e: IOException) {
                lastErr = e
                val gone = (e.message ?: "").let { it.contains("404") || it.contains("does not exist") }
                if (!gone || k == cands.lastIndex) throw e
                host.log("⚠ موديل جروك " + m + " مش موجود — بجرّب " + cands[k + 1])
            }
        }
        if (!ok) throw (lastErr ?: IOException("ترجمة جروك فشلت"))
        val a = content.indexOf('[')
        val b = content.lastIndexOf(']')
        if (a < 0 || b <= a) throw IOException("رد الموديل مش JSON array")
        val arr = JSONArray(content.substring(a, b + 1))
        val out = arrayOfNulls<String>(texts.size)
        for (k in 0 until arr.length()) {
            val o = arr.opt(k)
            if (o is JSONObject) {
                val idx = o.optInt("i", -1)
                val t = o.optString("t", "").trim()
                if (idx in out.indices && t.isNotEmpty()) out[idx] = t
            } else if (o is String && arr.length() == texts.size) {
                val t = o.trim()
                if (t.isNotEmpty()) out[k] = t
            }
        }
        if (out.all { it == null }) throw IOException("رد الموديل مفيهوش ترجمة")
        return out
    }

    /** بيترجم قايمة نصوص على دفعات؛ اللي ما رجعتش بتفضل null (ويتعاد طلبها مرة) */
    private fun translateTexts(texts: List<String>, ctx: List<String>): Array<String?> {
        val res = arrayOfNulls<String>(texts.size)
        var from = 0
        var c = ctx
        while (from < texts.size) {
            val to = minOf(texts.size, from + TR_BATCH)
            val part = texts.subList(from, to)
            val r = chatCall(part, c)
            for (k in part.indices) res[from + k] = r[k]
            val miss = part.indices.filter { r[it] == null }
            if (miss.isNotEmpty()) {
                val again = chatCall(miss.map { part[it] }, c)
                for ((n, k) in miss.withIndex()) res[from + k] = again[n]
            }
            c = part.takeLast(3)
            from = to
        }
        return res
    }

    // ===== معالجة باتش =====

    private fun replaceChunk(i: Int, d: Double, fresh: List<Sub>) {
        val a = cStart(i)
        val b = cEnd(i, d)
        synchronized(lock) {
            val keep = subs.filter { !(it.start >= a - 0.01 && it.start < b - 0.0001) }
            subs = (keep + fresh).sortedBy { it.start }
        }
    }

    private fun markDone(i: Int) {
        done.add(i)
        failed.remove(i)
        incomplete.remove(i)
        nextTry.remove(i)
    }

    /** true = الباتش خلص كامل، false = اتفرّغ بس والترجمة ناقصة */
    private fun processChunk(i: Int, src: AudioSource, d: Double): Boolean {
        val a = cStart(i)
        val b = cEnd(i, d)
        var tx: List<Sub>
        val have = synchronized(lock) { subs.filter { it.chunk == i } }
        if (i in incomplete && have.isNotEmpty()) {
            tx = have
        } else {
            host.status("⚡ جروك: تفريغ باتش " + (i + 1) + "/" + chunkCount(d))
            val w = try { src.wav(a, b) } catch (e: Throwable) { throw IOException("فك الصوت فشل: " + (e.message ?: e.javaClass.simpleName)) }
            if (w == null || w.silent) {
                replaceChunk(i, d, emptyList())
                markDone(i)
                return true
            }
            tx = transcribe(i, w)
            replaceChunk(i, d, tx)
            host.changed()
        }
        if (tx.isEmpty()) {
            markDone(i)
            return true
        }
        if (transOnly) {
            markDone(i)
            return true
        }
        host.status("⚡ جروك: ترجمة باتش " + (i + 1) + "/" + chunkCount(d))
        val ctx = synchronized(lock) { subs.filter { it.start < a && it.translated.isNotBlank() }.takeLast(3).map { it.translated } }
        val tr = translateTexts(tx.map { it.original }, ctx)
        var missing = 0
        val fin = ArrayList<Sub>()
        for ((k, s) in tx.withIndex()) {
            val t = tr[k]
            if (t == null) {
                missing++
                fin.add(s.copy(translated = s.original))
            } else {
                fin.add(s.copy(translated = t, conv = convDialect.isNotBlank()))
            }
        }
        replaceChunk(i, d, fin)
        host.changed()
        if (missing > 0) {
            host.log("⚠ باتش " + (i + 1) + ": " + missing + " سطر ما اترجمش — هيتعاد")
            return false
        }
        markDone(i)
        return true
    }

    private fun eligible(i: Int, d: Double): Boolean {
        if (i in done || i in inflight) return false
        if ((failed[i] ?: 0) >= MAX_TRIES) return false
        if ((nextTry[i] ?: 0L) > System.currentTimeMillis()) return false
        if (cStart(i) >= d) return false
        return true
    }

    private fun pickNext(d: Double): Int {
        val n = chunkCount(d)
        if (n <= 0) return -1
        val pos = host.position()
        lastPos = pos
        val cur = minOf(n - 1, if (forcedCursor >= 0) forcedCursor else chunkOfSec(pos))
        val unlimited = keepGoing || headless || forcedSticky
        val limit = if (unlimited) n - 1 else minOf(n - 1, cur + maxOf(1, conf.ahead))
        for (i in cur..limit) if (eligible(i, d)) return i
        if (unlimited) {
            for (i in 0 until cur) if (eligible(i, d)) return i
        } else if (cur - 1 >= 0 && eligible(cur - 1, d)) {
            return cur - 1
        }
        if (forcedCursor >= 0) forcedCursor = -1
        return -1
    }

    private fun allSettled(d: Double): Boolean {
        val n = chunkCount(d)
        if (n <= 0) return false
        for (i in 0 until n) if (i !in done && (failed[i] ?: 0) < MAX_TRIES) return false
        return true
    }

    // ===== الحفظ والتحميل =====

    private fun persist(force: Boolean) {
        val st = store ?: return
        if (persistBlocked && !force) return
        try {
            val d = dur()
            val spans = ArrayList<DoubleArray>()
            for (i in done.sorted()) spans.add(doubleArrayOf(cStart(i), cEnd(i, d)))
            val fl = ArrayList<DoubleArray>()
            for ((k, v) in failed) fl.add(doubleArrayOf(k.toDouble(), v.toDouble()))
            for (k in incomplete) fl.add(doubleArrayOf(k.toDouble(), -1.0))
            st.save(Saved(len().toInt(), srcLang, detDone, subs, spans, fl, emptyList(), emptyList(), emptyMap(), lastPos, 0, emptyMap(), emptyList(), imported))
        } catch (e: Throwable) {
            host.log("⚠ حفظ التقدّم فشل: " + (e.message ?: e.javaClass.simpleName))
        }
    }

    private fun applyPending() {
        val sp = pendingSpans
        if (sp.isEmpty()) return
        val l = len()
        val merged = ArrayList<DoubleArray>()
        for (x in sp.sortedBy { it[0] }) {
            if (merged.isNotEmpty() && x[0] <= merged.last()[1] + 0.6) {
                if (x[1] > merged.last()[1]) merged.last()[1] = x[1]
            } else {
                merged.add(doubleArrayOf(x[0], x[1]))
            }
        }
        for (m in merged) {
            var i = Math.round(m[0] / l).toInt()
            while (cStart(i) < m[1] - 0.5) {
                val a = cStart(i)
                val reach = minOf(a + l, m[1])
                if (m[0] <= a + 0.5 && m[1] >= reach - 0.5 && (m[1] >= a + l - 0.5 || m[1] - a < l)) done.add(i)
                i++
            }
        }
        pendingSpans = emptyList()
    }

    override fun load(): Double {
        val s = try { store?.load() } catch (_: Throwable) { null } ?: return 0.0
        synchronized(lock) {
            subs = s.subs
            imported = s.imp
        }
        srcLang = s.srcLang
        detDone = s.detDone
        if (srcLang.isNotEmpty()) lockedLang = srcLang
        failed.clear()
        incomplete.clear()
        for (f in s.failed) {
            if (f.size < 2) continue
            val idx = f[0].toInt()
            val v = f[1].toInt()
            if (v < 0) incomplete.add(idx) else failed[idx] = v
        }
        pendingSpans = s.done
        applyPending()
        return s.pos
    }

    override fun peekSaved(): SavedPeek? {
        val s = try { store?.load() } catch (_: Throwable) { null } ?: return null
        var cov = 0.0
        for (r in s.done) cov += maxOf(0.0, r[1] - r[0])
        return SavedPeek(s.subs.size, cov, s.subs.maxOfOrNull { it.end } ?: 0.0)
    }

    override fun durationSec(): Double = dur()

    override fun loadSnapshot(list: List<Sub>) {
        synchronized(lock) { subs = list }
    }

    // ===== الحلقة الرئيسية =====

    override fun run() {
        if (running) return
        running = true
        stoppedFlag = false
        try {
            loop()
        } catch (_: Stopped) {
        } catch (t: Throwable) {
            fatal = "جروك وقف: " + (t.message ?: t.javaClass.simpleName)
            host.log("❌ " + fatal)
            try { onFinished?.invoke(false) } catch (_: Throwable) {}
        } finally {
            running = false
            stoppedFlag = true
        }
    }

    private fun loop() {
        val src = try { openSource() } catch (e: Throwable) {
            fatal = "مصدر الصوت فشل: " + (e.message ?: e.javaClass.simpleName)
            host.log("❌ " + fatal)
            try { onFinished?.invoke(false) } catch (_: Throwable) {}
            return
        }
        try {
            srcDur = try { src.durationSec() } catch (_: Throwable) { 0.0 }
            var signalled = false
            while (!closed) {
                if (paused || userPaused) { nap(300L); continue }
                syncKeys()
                if (GroqKeys.all().none { it !in bad }) {
                    if (!noKeyShown) {
                        noKeyShown = true
                        val msg = if (GroqKeys.all().isEmpty()) "⚡ جروك محتاج مفتاح — ضيفه من الإعدادات ← 🔑 المفاتيح" else "🔑 كل مفاتيح جروك مرفوضة — صحّحها من الإعدادات"
                        host.notice(msg)
                        host.log(msg)
                        if (headless) { fatal = msg; try { onFinished?.invoke(false) } catch (_: Throwable) {}; return }
                    }
                    nap(1500L)
                    continue
                }
                val d = dur()
                if (d <= 0.0) { nap(400L); continue }
                val next = pickNext(d)
                if (next < 0) {
                    if (allSettled(d) && !signalled) {
                        signalled = true
                        persist(true)
                        val clean = failedCount() == 0 && incomplete.isEmpty()
                        host.status(if (clean) "✅ جروك: الترجمة خلصت" else "⚠ جروك: خلص وفيه باتشات فاشلة")
                        host.changed()
                        try { onFinished?.invoke(clean) } catch (_: Throwable) {}
                        if (headless) return
                    }
                    nap(400L)
                    continue
                }
                signalled = false
                inflight.add(next)
                try {
                    val ok = processChunk(next, src, d)
                    if (!ok) {
                        incomplete.add(next)
                        val t = (failed[next] ?: 0) + 1
                        failed[next] = t
                        nextTry[next] = System.currentTimeMillis() + 3000L * t
                    }
                } catch (e: Stopped) {
                    throw e
                } catch (e: Throwable) {
                    if (closed) throw Stopped()
                    val t = (failed[next] ?: 0) + 1
                    failed[next] = t
                    nextTry[next] = System.currentTimeMillis() + minOf(30000L, 3000L * t)
                    host.log("❌ باتش " + (next + 1) + " فشل (" + t + "/" + MAX_TRIES + "): " + (e.message ?: e.javaClass.simpleName).take(160))
                    if (t >= MAX_TRIES) host.notice("❌ جروك: باتش " + (next + 1) + " فشل — ممكن تعيده من «المشاكل»")
                    if (e is GroqAuthError) fatal = e.message
                } finally {
                    inflight.remove(next)
                    host.changed()
                    persist(false)
                }
            }
        } finally {
            try { src.close() } catch (_: Throwable) {}
        }
    }

    // ===== حالة الباتشات =====

    override fun coveredSec(): Double {
        val d = dur()
        var s = 0.0
        for (i in done) s += maxOf(0.0, cEnd(i, d) - cStart(i))
        return s
    }

    override fun pendingCount(): Int = 0
    override fun coverageSegs(): List<DoubleArray> = Coverage.spans(subs, 2.0)
    override fun pendingSegs(): List<DoubleArray> = emptyList()
    override fun inflightSegs(): List<DoubleArray> {
        val d = dur()
        return inflight.map { doubleArrayOf(cStart(it), cEnd(it, d)) }
    }

    private fun markOf(i: Int): String = when {
        i in inflight -> "⏳"
        (failed[i] ?: 0) >= MAX_TRIES -> "❌"
        i in incomplete -> "⚠"
        i in done -> "✅"
        (failed[i] ?: 0) > 0 -> "🔁"
        else -> "▫"
    }

    private fun countIn(i: Int, d: Double): Int {
        val a = cStart(i)
        val b = cEnd(i, d)
        return subs.count { it.start >= a && it.start < b }
    }

    override fun batches(): List<BatchInfo> {
        val d = dur()
        return (0 until chunkCount(d)).map { BatchInfo(it, cStart(it), cEnd(it, d), markOf(it), countIn(it, d)) }
    }

    override fun batchRows(): List<Pair<String, Boolean>> {
        val d = dur()
        val n = chunkCount(d)
        if (n == 0) return emptyList()
        val cur = chunkOfSec(host.position())
        val from = maxOf(0, cur - 1)
        val to = minOf(n - 1, cur + maxOf(1, conf.ahead) + 1)
        return (from..to).map { i ->
            val t = markOf(i) + " باتش " + (i + 1) + " · " + tm(cStart(i)) + "–" + tm(cEnd(i, d))
            Pair(t, i == cur)
        }
    }

    override fun problems(): List<BatchInfo> {
        val d = dur()
        return (0 until chunkCount(d)).filter { i -> i !in inflight && ((failed[i] ?: 0) >= MAX_TRIES || i in incomplete) }
            .map { BatchInfo(it, cStart(it), cEnd(it, d), markOf(it), countIn(it, d)) }
    }

    override fun failedCount(): Int {
        val d = dur()
        return (0 until chunkCount(d)).count { (failed[it] ?: 0) >= MAX_TRIES }
    }

    override fun fullyDone(): Boolean {
        val d = dur()
        val n = chunkCount(d)
        if (n <= 0) return false
        for (i in 0 until n) if (i !in done) return false
        return true
    }

    override fun chunkOfSec(sec: Double): Int = maxOf(0, (sec / len()).toInt())
    override fun chunkStartSec(i: Int): Double = cStart(i)

    // ===== أوامر المشغّل =====

    override fun translateFrom(sec: Double) {
        forcedCursor = chunkOfSec(sec)
        forcedSticky = false
    }

    override fun translateFromStart() {
        forcedCursor = 0
        forcedSticky = true
    }

    private fun clearChunk(i: Int, keep: Boolean, d: Double) {
        done.remove(i)
        failed.remove(i)
        incomplete.remove(i)
        nextTry.remove(i)
        if (!keep) replaceChunk(i, d, emptyList())
    }

    override fun redoAll(keep: Boolean) {
        val d = dur()
        for (i in 0 until maxOf(chunkCount(d), (done.maxOrNull() ?: -1) + 1)) clearChunk(i, keep, d)
        if (!keep) {
            synchronized(lock) { subs = if (imported) subs else emptyList() }
            try { onFreshRun?.invoke() } catch (_: Throwable) {}
        }
        host.changed()
    }

    override fun redoFrom(i: Int, keep: Boolean) {
        val d = dur()
        for (k in i until maxOf(chunkCount(d), (done.maxOrNull() ?: -1) + 1)) clearChunk(k, keep, d)
        forcedCursor = i
        host.changed()
    }

    override fun redoOnly(i: Int, keep: Boolean) {
        clearChunk(i, keep, dur())
        forcedCursor = i
        host.changed()
    }

    override fun setDialect(d: String) { convDialect = d }
    override fun adoptDialect(d: String) { convDialect = d }
    override fun applyConf(c: Conf) { conf = c }
    override fun saveNow() { persist(true) }

    override fun stop() {
        closed = true
        try { owner.cancel() } catch (_: Throwable) {}
        if (!running) stoppedFlag = true
    }

    override fun awaitStopped(ms: Long) {
        val end = System.currentTimeMillis() + ms
        while (!stoppedFlag && System.currentTimeMillis() < end) {
            try { Thread.sleep(50L) } catch (_: InterruptedException) { return }
        }
    }

    override fun reopen(): Boolean = false

    override fun importSubs(l: List<Sub>) {
        synchronized(lock) { subs = l }
        imported = true
        host.changed()
    }

    override fun markAllDone(lastEnd: Double) {
        val d = dur()
        val n = chunkCount(if (d > 0.0) d else lastEnd)
        for (i in 0 until n) if (cStart(i) < lastEnd) markDone(i)
    }

    override fun retryProblems(): Int {
        val d = dur()
        var n = 0
        for (i in 0 until chunkCount(d)) {
            if (i !in inflight && ((failed[i] ?: 0) >= MAX_TRIES || i in incomplete)) {
                failed.remove(i)
                nextTry.remove(i)
                n++
            }
        }
        return n
    }

    override fun retryFailed() { retryProblems() }

    override fun removeDuplicates(): Int {
        var removed = 0
        synchronized(lock) {
            val seen = HashSet<String>()
            val out = ArrayList<Sub>()
            for (s in subs) {
                val k = Math.round(s.start * 10.0).toString() + "|" + s.original
                if (seen.add(k)) out.add(s) else removed++
            }
            if (removed > 0) subs = out
        }
        if (removed > 0) host.changed()
        return removed
    }

    override fun saveVersion(name: String, dialect: String) {
        synchronized(lock) { vers.add(TrVersion(name, subs.toList(), dialect.ifBlank { convDialect })) }
    }

    override fun applyVersion(i: Int): Int {
        val v = synchronized(lock) { vers.getOrNull(i) } ?: return 0
        synchronized(lock) { subs = v.subs }
        persist(false)
        host.changed()
        return v.subs.size
    }

    // ===== مش مدعوم في جروك (بيتبلّغ بوضوح، مفيش تجاهل صامت) =====

    private fun unsupported(what: String, report: (String) -> Unit) {
        report("⚠ جروك مابيدعمش " + what + " — استخدم محرك تاني للميزة دي")
    }

    override fun charactersNow(): List<Chr> = emptyList()
    override fun analyzeCharsNow(report: (String) -> Unit, done: (List<Chr>) -> Unit) {
        unsupported("تحليل الشخصيات", report)
        done(emptyList())
    }
    override fun recap(upToSec: Double, report: (String) -> Unit, done: (String) -> Unit) {
        unsupported("الملخّص", report)
        done("")
    }
    override fun rewriteAll(label: String, instruction: String, fromSec: Double, report: (String) -> Unit, done: (Int) -> Unit) {
        unsupported("إعادة الصياغة", report)
        done(0)
    }
    override fun refineWholeNow(report: (String) -> Unit, done: (Int) -> Unit) {
        unsupported("التنقيح الشامل", report)
        done(0)
    }
    override fun correctPronounsNow(report: (String) -> Unit, done: (Int) -> Unit) {
        unsupported("تصحيح الضمائر", report)
        done(0)
    }
}
