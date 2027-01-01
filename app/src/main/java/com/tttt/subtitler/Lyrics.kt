package com.tttt.subtitler

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

/** سطر كلام متزامن: من start لـ end بالثواني */
class LyricLine(val start: Double, val end: Double, val text: String)

/** نتيجة كلمات أغنية. note = ملاحظة تتعرض فوق الكلمات (مثلًا «التوقيت تقريبي»). raw = سطور الكلمات من غير توقيت */
class LyricsResult(
    val title: String, val artist: String, val lines: List<LyricLine>,
    val complete: Boolean = true, val done: Int = 0, val total: Int = 0,
    val ok: Set<Int> = emptySet(), val note: String = "", val raw: List<String> = emptyList(),
    val synced: Boolean = true, val source: String = ""
)

/**
 * (v250) نسخة كلمات مرشّحة لأغنية (من أي مصدر). synced = نص LRC أو فاضي · plain = كلمات عادية أو فاضي · dur بالثواني (0 = مجهولة).
 * القايمة بتتحفظ على الجهاز مع الأغنية، واليوزر بيختار منها من «🎼 نسخ بديلة للكلمات».
 */
class LyrCand(val src: String, val id: String, val title: String, val artist: String,
              val synced: String, val plain: String, val dur: Double, val score: Double, val album: String = "") {
    fun key() = "$src:$id"
}

/**
 * (v242 · مرحلة 1) محرك الكلمات اتفضّى من الطريقتين القديمتين (ترانسكريبت الصوت · جلب المحرك بالاسم).
 * (v243) المصدر الأساسي: LRCLIB (من غير مفاتيح) بعد تطبيع الاسم العربي (LyricsNorm.kt) — LRC متزامن أو كلمات من غير توقيت.
 * (v250) إضافات:
 *   • مصادر جديدة من أداة lyrics-api (LyricsApi.kt): Musixmatch (متزامن) ← YouTube Music (عادي) قبل Lyrics.ovh
 *   • المحرك (من غير Google Search) بيقترح صيغ بديلة للاسم، وبنبحث بيها عن نسخ إضافية (تلقائي لو مفيش نتيجة، ويدوي من «🎼 نسخ بديلة»)
 *   • كل النسخ اللي اتلقت بتتحفظ محليًا والمستخدم يختار منها
 *   • ترجمة عربية للسطور الأجنبية بالمحرك (بتتحفظ محليًا، والكلمات الأصلية والسطور العربي بتفضل زي ما هي)
 */
object LyricsEngine {
    const val M_FULL = "full"
    /** مفيش أوضاع تانية دلوقتي — بنسيبها دالة عشان باقي الكود مايتغيّرش */
    fun mode(): String = M_FULL

    private fun dir(ctx: Context) = File(ctx.filesDir, "lyrics").apply { mkdirs() }
    private fun key(t: Track, m: String) = "t${t.id}_${t.durMs}" + (if (m == M_FULL) "_full" else "") + ".json"
    private fun candFile(ctx: Context, t: Track) = File(dir(ctx), "t${t.id}_${t.durMs}_cands.json")
    private fun trFile(ctx: Context, t: Track) = File(dir(ctx), "t${t.id}_${t.durMs}_tr.json")
    private val running = ConcurrentHashMap<String, Boolean>()
    private val trRun = ConcurrentHashMap<String, Boolean>()
    /** (v2397) جيل البحث لكل أغنية: لما الاسم يتغيّر، البحث القديم ما يحفظش ولا يعرض نتيجته */
    private val gens = ConcurrentHashMap<String, Int>()
    private val myGen = ThreadLocal<Int>()
    /** (v2397) التوقيت خلص بعد ما الكلمات ظهرت — الشاشة تعيد العرض */
    @Volatile var onSynced: ((Long) -> Unit)? = null
    @Volatile var version = 0; private set      // بيزيد مع كل حفظ — الشاشة بتقارنه عشان تعرف تحدّث

    /** (بند 27) أقصى مدة لطلب الكلمات كله قبل ما نقفل برسالة فشل */
    private const val LYRICS_DEADLINE_MS = 45000L
    /** (بند 27) بعد كده بنقول للمستخدم إننا بنجرّب مصادر تانية — عشان السبينر مايبقاش شكله واقف */
    private const val LYRICS_SLOW_MS = 5000L

    fun isRunning(t: Track, m: String) = running.containsKey(key(t, m))
    fun trRunning(t: Track) = trRun.containsKey("tr${t.id}_${t.durMs}")

    fun cached(ctx: Context, t: Track, m: String): LyricsResult? = try {
        val f = File(dir(ctx), key(t, m))
        val r = parse(JSONObject(f.readText()))
        // «ما لقيتش» بتتحفظ 12 ساعة بس عشان ما نضغطش على المصدر — بعدها بنجرّب تاني
        if (r.lines.isEmpty() && r.raw.isEmpty() && System.currentTimeMillis() - f.lastModified() > 12 * 3600_000L) null else r
    } catch (_: Throwable) { null }
    fun clear(ctx: Context, t: Track, m: String) { try { File(dir(ctx), key(t, m)).delete() } catch (_: Throwable) {}; version++ }
    /** مسح كل حاجة للأغنية (كلمات + النسخ المرشّحة + الترجمة) — لما الاسم نفسه بيتغيّر أو ريفريش كامل */
    fun clearAll(ctx: Context, t: Track) {
        val gk = key(t, M_FULL); gens[gk] = (gens[gk] ?: 0) + 1; running.remove(gk)
        clear(ctx, t, M_FULL)
        try { candFile(ctx, t).delete(); trFile(ctx, t).delete() } catch (_: Throwable) {}
        lastId.remove(key(t, M_FULL))
    }

    private fun parse(o: JSONObject): LyricsResult {
        val a = o.optJSONArray("lines") ?: JSONArray()
        val l = ArrayList<LyricLine>()
        for (i in 0 until a.length()) { val x = a.getJSONObject(i); l.add(LyricLine(x.getDouble("s"), x.getDouble("e"), x.getString("t"))) }
        val ok = HashSet<Int>(); val oa = o.optJSONArray("ok"); if (oa != null) for (i in 0 until oa.length()) ok.add(oa.getInt(i))
        val ra = o.optJSONArray("raw"); val raw = ArrayList<String>(); if (ra != null) for (i in 0 until ra.length()) { val x = ra.optString(i).trim(); if (x.isNotEmpty()) raw.add(x) }
        return LyricsResult(o.optString("title"), o.optString("artist"), l, o.optBoolean("complete", true), o.optInt("done", 0), o.optInt("total", 0), ok, o.optString("note"), raw, o.optBoolean("synced", true), o.optString("source"))
    }
    private fun save(ctx: Context, t: Track, m: String, r: LyricsResult) {
        val g = myGen.get()
        if (g != null && g != (gens[key(t, m)] ?: 0)) return
        val a = JSONArray(); for (x in r.lines) a.put(JSONObject().put("s", x.start).put("e", x.end).put("t", x.text))
        val oa = JSONArray(); for (i in r.ok.sorted()) oa.put(i)
        val ra = JSONArray(); for (x in r.raw) ra.put(x)
        try {
            File(dir(ctx), key(t, m)).writeText(JSONObject().put("title", r.title).put("artist", r.artist).put("lines", a)
                .put("complete", r.complete).put("done", r.done).put("total", r.total).put("ok", oa).put("note", r.note).put("raw", ra).put("synced", r.synced).put("source", r.source).put("v", 6).toString())
        } catch (_: Throwable) {}
        version++
    }

    // ===================== النسخ المرشّحة (محفوظة محليًا) =====================
    fun srcLabel(src: String): String = if (src.endsWith("+ai")) srcLabel(src.removeSuffix("+ai")) + " + توقيت ذكاء اصطناعي" else if (src.endsWith("+local")) srcLabel(src.removeSuffix("+local")) + " + توقيت محلي" else when (src) {
        "lrclib" -> "LRCLIB"; "musixmatch" -> "Musixmatch"; "youtube" -> "YouTube Music"; "netease" -> "NetEase"; "kugou" -> "Kugou"; "genius" -> "Genius"; "lyrics.ovh" -> "Lyrics.ovh"; else -> if (src == EngineRegistry.current().id) EngineRegistry.nm else if (src == EngineRegistry.current().id + "-audio") EngineRegistry.nm + " (من الصوت)" else src
    }

    fun candidates(ctx: Context, t: Track): List<LyrCand> = try {
        val a = JSONObject(candFile(ctx, t).readText()).optJSONArray("list") ?: JSONArray()
        val out = ArrayList<LyrCand>()
        for (i in 0 until a.length()) {
            val x = a.optJSONObject(i) ?: continue
            out.add(LyrCand(x.optString("s"), x.optString("i"), x.optString("t"), x.optString("a"), x.optString("sy"), x.optString("pl"), x.optDouble("d", 0.0), x.optDouble("sc", 0.0), x.optString("al")))
        }
        out
    } catch (_: Throwable) { emptyList() }

    /** مفتاح النسخة المختارة حاليًا («المصدر:الرقم») أو "" */
    fun pickedId(ctx: Context, t: Track): String = try { JSONObject(candFile(ctx, t).readText()).optString("picked") } catch (_: Throwable) { "" }

    private fun saveCands(ctx: Context, t: Track, list: List<LyrCand>, picked: String) {
        try {
            val a = JSONArray()
            for (c in list.sortedByDescending { it.score }.take(14)) a.put(JSONObject().put("s", c.src).put("i", c.id).put("t", c.title).put("a", c.artist)
                .put("sy", c.synced).put("pl", c.plain).put("d", c.dur).put("sc", c.score).put("al", c.album))
            candFile(ctx, t).writeText(JSONObject().put("picked", picked).put("list", a).toString())
        } catch (_: Throwable) {}
    }

    /** عدد سطور النسخة (للعرض في قايمة النسخ) */
    fun lineCount(t: Track, c: LyrCand): Int =
        if (c.synced.isNotBlank()) parseLrc(c.synced, t.durMs / 1000.0).size
        else c.plain.lines().count { it.isNotBlank() }

    /** يخلّي نسخة معيّنة هي الكلمات الحالية للأغنية (وبتتحفظ محليًا مع علامة «المختارة») */
    fun applyCand(ctx: Context, t: Track, hint: Pair<String, String>?, c: LyrCand): LyricsResult? {
        val app = ctx.applicationContext
        val name = (hint?.first ?: "").ifBlank { t.title }
        val by = (hint?.second ?: "").ifBlank { t.artist }
        val res = build(t, name, by, c) ?: return null
        save(app, t, M_FULL, res)
        lastId[key(t, M_FULL)] = c.key()
        saveCands(app, t, candidates(app, t), c.key())
        if (c.album.isNotBlank() && SongId.albumOf(t.id).isBlank()) SongId.saveAlbum(t.id, c.album)
        return res
    }

    // ===================== LRCLIB + باقي المصادر =====================
    private const val API = "https://lrclib.net/api/"
    private const val UA = "Subtitler/2.50 (Android; lyrics client)"
    private val lastId = ConcurrentHashMap<String, String>()   // آخر نسخة اتعرضت لكل أغنية — «الكلمات غلط» بتتخطاها

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    /** GET → نص الرد، أو null لو 404 (مفيش نتيجة). أي خطأ شبكة/سيرفر بيطلع استثناء */
    private fun httpGet(u: String): String? {
        val c = URL(u).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 4000; c.readTimeout = 5000   // (بند 27) مصدر بطيء ماياكلش ميزانية الطلب كله
            c.setRequestProperty("User-Agent", UA); c.setRequestProperty("Accept", "application/json")
            val code = c.responseCode
            if (code == 404) return null
            if (code !in 200..299) throw java.io.IOException("HTTP $code")
            return c.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally { c.disconnect() }
    }

    private fun str(o: JSONObject, k: String): String = if (o.isNull(k)) "" else o.optString(k, "")

    /**
     * درجة تطابق نتيجة: الاسم (أي واحد من الأسماء المطلوبة) + الفنان + المدة. null لو مش نفس الأغنية.
     * maxDiff = أقصى فرق مدة بالثواني (10 في الجلب العادي، أوسع لما بندوّر على نسخ تانية).
     */
    private fun rate(title: String, artist: String, dur: Double, hasSyn: Boolean, t: Track, wantT: List<String>, wantA: String, maxDiff: Double): Double? {
        val have = t.durMs > 0 && dur > 0
        val diff = if (have) Math.abs(dur - t.durMs / 1000.0) else 0.0
        if (have && diff > maxDiff) return null
        val durOk = have && diff <= 4.0
        val tsim = wantT.maxOfOrNull { ArNorm.sim(it, title) } ?: 0.0
        val asim = if (wantA.isBlank() || artist.isBlank()) 0.0 else ArNorm.sim(wantA, artist)
        if (tsim < 0.5 && !(durOk && asim >= 0.5)) return null
        val score = tsim * 2 + asim + (if (durOk) 1.5 else 0.0) + (if (hasSyn) 0.3 else 0.0)
        return if (score < 2.0) null else score
    }

    private fun lrcCand(o: JSONObject, x: Ctx): LyrCand? {
        if (o.optBoolean("instrumental", false)) return null
        val syn = str(o, "syncedLyrics"); val plain = str(o, "plainLyrics")
        if (syn.isBlank() && plain.isBlank()) return null
        val title = str(o, "trackName").ifBlank { str(o, "name") }; val artist = str(o, "artistName")
        val dur = o.optDouble("duration", 0.0)
        val sc = rate(title, artist, dur, syn.isNotBlank(), x.t, x.wantT, x.wantA, x.maxDiff) ?: return null
        return LyrCand("lrclib", o.optLong("id", 0L).toString(), title, artist, syn, plain, dur, sc, str(o, "albumName"))
    }

    /** سياق بحث واحد: النتايج المتجمّعة، وهل أي مصدر رد فعلًا (عشان نفرّق «مفيش نتيجة» عن «مفيش نت») */
    private class Ctx(val t: Track, val wantA: String, val maxDiff: Double, first: List<String>) {
        val wantT = ArrayList<String>(first)
        val found = ArrayList<LyrCand>()
        var answered = false
        var lastErr = ""
        @Volatile var closed = false
        fun add(c: LyrCand?) { if (c != null && found.none { it.key() == c.key() }) found.add(c) }
        fun addWant(s: String) { if (s.isNotBlank() && wantT.none { it == s }) wantT.add(s) }
    }

    /** (v2397) صيغ البحث: بالمغني، من غيره، ولو اسم الملف «مغني - أغنية» بالترتيبين */
    private fun searchPairs(name: String, by: String, vars: List<Pair<String, String>>): List<Pair<String, String>> {
        val out = LinkedHashMap<String, Pair<String, String>>()
        fun add(t: String, a: String) {
            val tt = t.trim(); val aa = if (SongId.looksLikeSite(a) || a.contains("unknown", true)) "" else a.trim()
            if (tt.length >= 2) out.putIfAbsent(ArNorm.fold("$tt|$aa"), tt to aa)
        }
        vars.take(2).forEach { add(it.first, it.second) }
        val clean = SongId.cleanHint(name)
        val parts = clean.split(Regex("\\s+[-–—|]\\s+")).filter { it.isNotBlank() }
        if (parts.size >= 2) { add(parts[1], parts[0]); add(parts[0], parts[1]) }
        add(clean, "")
        vars.take(1).forEach { add(it.first, "") }
        return out.values.take(4)
    }

    /** (v2397) كل المصادر بالتوازي. بيقف بدري أول ما تيجي نسخة متزامنة (أو أي نسخة بعد ٣ث) */
    private fun fanOut(x: Ctx, pairs: List<Pair<String, String>>, found: () -> Boolean) {
        pairs.forEach { x.addWant(it.first) }
        val names = ArrayList(x.wantT)
        val pool = java.util.concurrent.Executors.newFixedThreadPool(10)
        val lock = Any()
        var left = 0
        fun task(block: (Ctx) -> Unit) {
            synchronized(lock) { left++ }
            pool.execute {
                val y = Ctx(x.t, x.wantA, x.maxDiff, names)
                try { block(y) } catch (e: Throwable) { y.lastErr = e.message ?: e.javaClass.simpleName }
                synchronized(lock) {
                    if (!x.closed) y.found.forEach { x.add(it) }
                    if (y.answered) x.answered = true
                    if (y.lastErr.isNotBlank()) x.lastErr = y.lastErr
                    left--
                }
            }
        }
        fun extra(y: Ctx, list: List<LyricsApi.Extra>) {
            y.answered = true
            for (h in list) rate(h.title, h.artist, h.dur, h.synced.isNotBlank(), y.t, y.wantT, y.wantA, y.maxDiff)?.let {
                y.add(LyrCand(h.src, h.id, h.title, h.artist, h.synced, h.plain, h.dur, it))
            }
        }
        fun ok(y: Ctx): (String, String, Double) -> Boolean = { ti, ar, d -> rate(ti, ar, d, true, y.t, y.wantT, y.wantA, y.maxDiff) != null }
        for ((tt, aa) in pairs) {
            task { lrclibRound(it, tt, aa) }
            task { y -> val s = httpGet(API + "search?q=" + enc("$tt $aa".trim())); y.answered = true
                if (s != null) { val a = JSONArray(s); for (i in 0 until minOf(a.length(), 20)) y.add(lrcCand(a.getJSONObject(i), y)) } }
            task { y -> extra(y, LyricsApi.netease(tt, aa, ok(y))) }
        }
        for ((tt, aa) in pairs.take(2)) {
            task { mxmRound(it, tt, aa) }
            task { y -> extra(y, LyricsApi.kugou(tt, aa, y.t.durMs, ok(y))) }
            task { y -> extra(y, LyricsApi.genius(tt, aa, ok(y))) }
            task { ytRound(it, tt, aa) }
            if (aa.isNotBlank()) task { ovhRound(it, tt, aa) }
        }
        pool.shutdown()
        val t0 = System.currentTimeMillis()
        var firstAt = 0L
        while (true) {
            val now = System.currentTimeMillis()
            val done = synchronized(lock) {
                val any = found()
                if (any && firstAt == 0L) firstAt = now
                val syn = x.found.any { it.synced.isNotBlank() }
                left == 0 || (syn && now - firstAt >= 800L) || (any && now - firstAt >= 3000L) || (any && now - t0 >= 12000L) || now - t0 >= 20000L
            }
            if (done) break
            try { Thread.sleep(100L) } catch (_: InterruptedException) { break }
        }
        // المتأخرين بيكمّلوا لوحدهم؛ نقفل القايمة على اللي وصل عشان محدّش يعدّل فيها بعد كده
        synchronized(lock) { x.closed = true }
    }

    private fun lrclibRound(x: Ctx, tt: String, aa: String) {
        try {
            if (aa.isNotBlank() && x.t.durMs > 0) {
                val g = httpGet(API + "get?artist_name=" + enc(aa) + "&track_name=" + enc(tt) + "&duration=" + Math.round(x.t.durMs / 1000.0))
                x.answered = true
                if (g != null) x.add(lrcCand(JSONObject(g), x))
            }
            val q = "track_name=" + enc(tt) + (if (aa.isNotBlank()) "&artist_name=" + enc(aa) else "")
            val s = httpGet(API + "search?" + q)
            x.answered = true
            if (s != null) { val a = JSONArray(s); for (i in 0 until minOf(a.length(), 20)) x.add(lrcCand(a.getJSONObject(i), x)) }
        } catch (e: Throwable) { x.lastErr = e.message ?: e.javaClass.simpleName }
    }

    private fun mxmRound(x: Ctx, tt: String, aa: String) {
        try {
            val hits = LyricsApi.mxmFind(tt, aa) { ti, ar, d -> rate(ti, ar, d, true, x.t, x.wantT, x.wantA, x.maxDiff) != null }
            x.answered = true
            for (h in hits) {
                val sc = rate(h.title, h.artist, h.dur, h.synced.isNotBlank(), x.t, x.wantT, x.wantA, x.maxDiff) ?: continue
                x.add(LyrCand(h.src, h.id, h.title, h.artist, h.synced, h.plain, h.dur, sc))
            }
        } catch (e: Throwable) { x.lastErr = e.message ?: e.javaClass.simpleName }
    }

    private fun ytRound(x: Ctx, tt: String, aa: String) {
        try {
            val h = LyricsApi.ytFind(tt, aa) { text -> x.wantT.any { ArNorm.sim(it, text) >= 0.5 } }
            x.answered = true
            if (h != null) x.add(LyrCand(h.src, h.id, h.title, h.artist.ifBlank { aa }, "", h.plain, 0.0, 2.1))
        } catch (e: Throwable) { x.lastErr = e.message ?: e.javaClass.simpleName }
    }

    private fun ovhRound(x: Ctx, tt: String, aa: String) {
        try {
            val r = httpGet("https://api.lyrics.ovh/v1/" + enc(aa).replace("+", "%20") + "/" + enc(tt).replace("+", "%20"))
            x.answered = true
            if (r != null) {
                var ly = str(JSONObject(r), "lyrics").replace("\r", "").trim()
                if (ly.startsWith("Paroles de la chanson")) ly = ly.lines().drop(1).joinToString("\n").trim()   // سطر دعائي بيبدأ بيه Lyrics.ovh أحيانًا
                if (ly.lines().count { it.isNotBlank() } >= 4) x.add(LyrCand("lyrics.ovh", "0", tt, aa, "", ly, 0.0, 2.0))
            }
        } catch (e: Throwable) { x.lastErr = e.message ?: e.javaClass.simpleName }
    }

    // ===================== المحرك: صيغ بديلة للاسم (من غير Google Search) =====================
    private fun cleanJson(s: String) = s.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()

    /**
     * (v250) بيسأل المحرك من معرفته هو بس (من غير أداة البحث/Grounding) عن صيغ تانية للاسم والفنان بتتسجّل بيها الأغنية في قواعد الكلمات:
     * الاسم الأصلي، الكتابة بالحروف اللاتينية/العربية، تهجئات الفنان… مفيش مفاتيح = قايمة فاضية.
     */
    fun altNames(name: String, by: String, skip: Collection<String>): List<Pair<String, String>> {
        val llm = EngineRegistry.llm() ?: return emptyList()
        val keys = llm.keys()
        if (keys.isEmpty()) return emptyList()
        val pr = buildString {
            append("You help find song lyrics in lyrics databases (LRCLIB, Musixmatch). Song title: \"$name\"")
            if (by.isNotBlank()) append(", artist: \"$by\"")
            append(". The title/artist may be misspelled, transliterated (Arabic <-> Latin), shortened, or contain junk like (Official Video). ")
            append("Using ONLY your own knowledge (no web browsing), suggest up to 6 alternative title/artist forms under which this same song is likely listed: ")
            append("the original-language title, the Latin-script and Arabic-script spellings, the official title, common alternate spellings of the artist, and the original song if this looks like a cover or remix. ")
            append("Do not invent songs. If you do not recognize it, return only a cleaned-up title. ")
            append("Return JSON only: {\"alts\":[{\"title\":\"\",\"artist\":\"\"}]}")
        }
        val seen = HashSet<String>(); skip.forEach { seen.add(ArNorm.fold(it)) }
        for (k in 0 until keys.size.coerceAtMost(3)) {
            try {
                val r = llm.call(keys[k % keys.size], LlmReq(pr, null, 1024, 0.3, json = true))
                val a = JSONObject(cleanJson(r.text)).optJSONArray("alts") ?: continue
                val out = ArrayList<Pair<String, String>>()
                for (i in 0 until a.length()) {
                    val o = a.optJSONObject(i) ?: continue
                    val tt = o.optString("title").trim(); val aa = o.optString("artist").trim()
                    if (tt.isEmpty() || !seen.add(ArNorm.fold(tt + " " + aa))) continue
                    out.add(tt to aa)
                    if (out.size >= 6) break
                }
                return out
            } catch (e: Throwable) { LogStore.err("lyrics-altnames", e) }
        }
        return emptyList()
    }

    // ===================== LRC → سطور =====================
    /** LRC → سطور بتوقيت. السطر الفاضي بيقفل السطر اللي قبله (فجوات الموسيقى) */
    fun parseLrc(text: String, totalSec: Double): List<LyricLine> {
        val re = Regex("\\[(\\d{1,3}):(\\d{1,2})(?:[.:](\\d{1,3}))?\\]")
        val pts = ArrayList<Pair<Double, String>>()
        for (raw in text.lines()) {
            val ms = re.findAll(raw).toList()
            if (ms.isEmpty()) continue
            val tx = re.replace(raw, "").replace("\u200e", "").replace("\u200f", "").trim()
            for (m in ms) {
                val fr = m.groupValues[3]
                val f = if (fr.isEmpty()) 0.0 else ("0." + fr).toDouble()
                pts.add((m.groupValues[1].toInt() * 60 + m.groupValues[2].toInt() + f) to tx)
            }
        }
        pts.sortBy { it.first }
        val res = ArrayList<LyricLine>()
        for (i in pts.indices) {
            val (st, tx) = pts[i]
            if (tx.isEmpty()) continue
            val nx = if (i + 1 < pts.size) pts[i + 1].first else (if (totalSec > st) totalSec else st + 6.0)
            res.add(LyricLine(st, maxOf(nx, st + 0.5), tx))
        }
        return res
    }

    /**
     * (v342) توقيت محلي من غير شبكة ولا المحرك: بنحلّل طاقة الصوت (Karaoke.envelope)، نحدد مساحة الغنا (أول/آخر صوت متواصل)،
     * ونوزّع السطور عليها بنسبة طول كل سطر بس على الفريمات «النشطة» (يعني الصمت/الفواصل ما بتاخدش وقت)، وبعدين نشدّ كل بداية لأقرب بداية صوت.
     * النتيجة تقريبية (مش بتسمع الكلام) — ومتعلّمة كده في الملاحظة. null لو الصوت ما اتحلّلش.
     */
    /** (v357) بيقرا مصفوفة أوقات البداية من رد المحرك: لازم العدد يطابق عدد السطور، ومن 0 لأقل من مدة الأغنية؛ المتساوي بيتزاح شوية عشان الترتيب يفضل تصاعدي */
    private fun parseStarts(txt: String, n: Int, tot: Double): DoubleArray? {
        val a = txt.indexOf('['); val b = txt.lastIndexOf(']'); if (a < 0 || b <= a) return null
        val js = try { JSONArray(txt.substring(a, b + 1)) } catch (_: Throwable) { return null }
        if (js.length() != n) return null
        val st = DoubleArray(n)
        for (k in 0 until n) { val v = js.optDouble(k, Double.NaN); if (v.isNaN() || v < 0.0) return null; st[k] = v }
        for (k in 1 until n) { if (st[k] < st[k - 1]) return null; if (st[k] - st[k - 1] < 0.4) st[k] = st[k - 1] + 0.4 }
        if (st[n - 1] >= tot) return null
        return st
    }
    /**
     * (v357) توقيت بالذكاء الاصطناعي من غير ما الأغنية تتبعت: المحرك بياخد النص واسم الأغنية والمغني والمدة بس (نص من غير أي صوت)،
     * ويقدّر وقت بداية كل سطر من معرفته بالتسجيل الحقيقي (طول المقدمة، المذهب المتكرر، الفواصل الموسيقية). النتيجة تقريبية وممكن تتزحلق.
     * null لو مفيش مفتاح أو الرد مش صالح — وساعتها بنكمّل بالتوقيت المحلي/الموزّع زي الأول.
     */
    private fun aiTextSync(name: String, by: String, raw: List<String>, src: String, tot: Double): LyricsResult? {
        if (tot < 30.0 || raw.size < 4 || raw.size > 220) return null
        val llm = EngineRegistry.llm() ?: return null
        val keys = SongId.textKeys(); if (keys.isEmpty()) return null
        val p = buildString {
            append("You are a lyrics timing expert. Estimate when each line of this song's lyrics starts, WITHOUT hearing the audio: use your knowledge of the real recording ")
            append("(length of the intro, verse/chorus structure, instrumental breaks, tempo, repeated choruses) together with the lyric text itself.\n\n")
            append("Song: \"").append(name).append("\"\nArtist: \"").append(by).append("\"\nTotal duration: ").append(Math.round(tot)).append(" seconds\n\nLINES (numbered):\n")
            raw.forEachIndexed { i, l -> append(i + 1).append(". ").append(l).append('\n') }
            append("\nRULES:\n- Return the START time in seconds (one decimal) of EVERY line, in order: exactly ").append(raw.size).append(" numbers.\n")
            append("- Increasing order; the first line starts after the real intro; the last start must be below ").append(Math.round(tot)).append(".\n")
            append("- A sung line of normal tempo lasts roughly 2-6 seconds; leave a longer gap only for an instrumental break, a long intro/outro or a held note. A repeated chorus is sung at the same pace each time.\n")
            append("- If unsure, distribute the lines using the song structure and the length of each line instead of refusing.\n")
            append("OUTPUT: one JSON array of numbers only, no markdown, e.g. [12.5,16.0,19.8]")
        }
        var st: DoubleArray? = null
        loop@ for (k in keys.take(3)) {
            for (useSearch in booleanArrayOf(true, false)) {
                try {
                    val r = llm.call(k, LlmReq(p, null, 4000, 0.1, json = true, search = useSearch, light = true))
                    st = parseStarts(r.text, raw.size, tot); if (st != null) break@loop
                } catch (e: LlmErr) { if (e.code == 429) continue@loop } catch (_: Throwable) {}
            }
        }
        val s = st ?: return null
        val lines = raw.mapIndexed { i, tx ->
            val en = if (i + 1 < raw.size) minOf(s[i + 1], s[i] + 8.0) else minOf(tot, s[i] + 6.0)
            LyricLine(s[i], maxOf(en, s[i] + 0.5), tx)
        }
        return LyricsResult(name, by, lines, true, 1, 1, emptySet(), "توقيت تقريبي بالذكاء الاصطناعي (من غير سماع الصوت — ممكن يتزحلق)", raw, true, src + "+ai")
    }

    /** (v345) توقيت تقريبي من غير أي سماع: السطور بتتوزّع على مدة الأغنية بنسبة طول كل سطر (بعد مقدمة ~6% وقبل نهاية ~4%) */
    private fun evenSync(name: String, by: String, raw: List<String>, src: String, tot: Double): LyricsResult? {
        if (tot < 20.0 || raw.size < 2) return null
        val a0 = tot * 0.06; val span = tot * 0.90
        val w = raw.map { maxOf(6, it.replace(" ", "").length).toDouble() }; val sw = w.sum()
        var acc = 0.0; val starts = ArrayList<Double>()
        for (i in raw.indices) { starts.add(a0 + acc / sw * span); acc += w[i] }
        val lines = raw.mapIndexed { i, tx ->
            val st = starts[i].coerceAtMost(tot - 1.0)
            val en = if (i + 1 < raw.size) maxOf(starts[i + 1], st + 0.5) else minOf(tot, st + 4.0)
            LyricLine(st, en, tx)
        }
        return LyricsResult(name, by, lines, true, 1, 1, emptySet(), "توقيت تقريبي (موزّع على مدة الأغنية)", raw, true, src + "+local")
    }

    private fun localSync(app: Context, t: Track, name: String, by: String, raw: List<String>, src: String): LyricsResult? {
        val tot = t.durMs / 1000.0
        if (tot < 20.0 || raw.size < 4) return null
        val env0 = try { Karaoke.envelope(app, t) } catch (_: Throwable) { null }
        if (env0 == null || env0.size < 60) return evenSync(name, by, raw, src, tot)   // (v345) صوت من النت/مفيش تحليل محلي: توزيع على المدة من غير سماع
        val env = env0
        val hop = 0.05   // نفس HOP بتاع Karaoke (إطار كل 50ms)
        val sorted = env.sortedArray()
        val thr = sorted[(sorted.size * 0.90).toInt().coerceAtMost(sorted.size - 1)] * 0.12f
        val act = BooleanArray(env.size) { env[it] > thr }
        // مساحة الغنا: أول وآخر 1.2 ثانية متواصلة نشطة
        val need = (1.2 / hop).toInt().coerceAtLeast(3)
        fun runAt(i: Int): Boolean { if (i + need > act.size) return false; for (k in i until i + need) if (!act[k]) return false; return true }
        var a = 0; while (a < act.size && !runAt(a)) a++
        var b = act.size - 1; while (b > a && !runAt(maxOf(0, b - need + 1))) b--
        if (b - a < need * 4) return evenSync(name, by, raw, src, tot)
        val cum = IntArray(b - a + 2)   // cum[i] = عدد الفريمات النشطة قبل a+i
        for (i in 0..(b - a)) cum[i + 1] = cum[i] + (if (act[a + i]) 1 else 0)
        val totalAct = cum[b - a + 1]
        if (totalAct < need * 4) return evenSync(name, by, raw, src, tot)
        val w = raw.map { maxOf(6, it.replace(" ", "").length).toDouble() }
        val sw = w.sum()
        var acc = 0.0
        val starts = ArrayList<Double>()
        for (i in raw.indices) {
            val target = (acc / sw * totalAct).toInt()
            var lo = 0; var hi = b - a   // أول فريم cum[f] >= target
            while (lo < hi) { val m = (lo + hi) / 2; if (cum[m + 1] > target) hi = m else lo = m + 1 }
            var st = (a + lo) * hop
            st = Karaoke.snapOnset(env, st, 0.8)
            if (starts.isNotEmpty() && st < starts.last() + 1.0) st = starts.last() + 1.0
            starts.add(st); acc += w[i]
        }
        val lines = raw.mapIndexed { i, tx ->
            val st = starts[i].coerceAtMost(tot - 1.0)
            val en = if (i + 1 < raw.size) maxOf(starts[i + 1], st + 0.5) else minOf(tot, st + 4.0)
            LyricLine(st, en, tx)
        }
        return LyricsResult(name, by, lines, true, 1, 1, emptySet(), "توقيت تقريبي من الصوت على الجهاز", raw, true, src + "+local")
    }

    /** نسخة مرشّحة → نتيجة كلمات (متزامنة لو فيها LRC سليم، وإلا سطور من غير توقيت). null لو فاضية */
    private fun build(t: Track, name: String, by: String, b: LyrCand): LyricsResult? {
        val tot = t.durMs / 1000.0
        val lines = if (b.synced.isNotBlank()) parseLrc(b.synced, tot) else emptyList()
        if (lines.size >= 2) return LyricsResult(name, by, lines, true, 1, 1, emptySet(), "", lines.map { it.text }, true, b.src)
        val tagRe = Regex("\\[\\d{1,3}:\\d{1,2}(?:[.:]\\d{1,3})?\\]")   // (v246) لو بنرجع للنص المتزامن كنص عادي نشيل علامات الوقت
        val pl = (if (b.plain.isNotBlank()) b.plain else b.synced).lines().map { tagRe.replace(it, "").trim() }.filter { it.isNotEmpty() }
        if (pl.isEmpty()) return null
        return LyricsResult(name, by, pl.map { LyricLine(0.0, 0.0, it) }, true, 1, 1, emptySet(), "من غير توقيت", pl, false, b.src)
    }

    /**
     * جلب الكلمات. الترتيب: LRCLIB (صيغ الاسم المطبّعة بالترتيب) ← Musixmatch (لو مفيش نسخة متزامنة) ← YouTube Music ← Lyrics.ovh
     * ← وأخيرًا المحرك يقترح صيغ بديلة للاسم ونعيد البحث بيها. كل النسخ اللي اتلقت بتتحفظ محليًا، وأحسن واحدة هي المعروضة.
     * بيرفض أي نتيجة مدتها بعيدة أو اسمها مش قريب. فشل الشبكة ما بيتحفظش كـ«مفيش كلمات»؛ «مفيش نتيجة» بتتحفظ 12 ساعة.
     */
    fun start(ctx: Context, t: Track, mode: String, hint: Pair<String, String>?, retry: Boolean, fresh: Boolean, allowAi: Boolean, onStage: (String) -> Unit, onDone: (LyricsResult?, String) -> Unit, ai: Boolean = false) {
        val app = ctx.applicationContext
        val k = key(t, M_FULL)
        if (running.putIfAbsent(k, true) != null) { onDone(null, "بتتجاب دلوقتي"); return }
        // (بند 27) سقف زمني للطلب كله: لو المصادر اتأخرت، بنقفل بالرد مرة واحدة بدل سبينر مفتوح للأبد.
        val once = java.util.concurrent.atomic.AtomicBoolean(false)
        val ui = android.os.Handler(android.os.Looper.getMainLooper())
        val gen = gens[k] ?: 0
        fun live() = (gens[k] ?: 0) == gen
        fun done1(r: LyricsResult?, m: String) { if (live() && once.compareAndSet(false, true)) { try { onDone(r, m) } catch (e: Throwable) { LogStore.err("lyrics-done", e) } } }
        val wd = Runnable { if (live() && once.compareAndSet(false, true)) { running.remove(k); try { onDone(null, "⏱ المصادر اتأخرت — جرّب تاني") } catch (e: Throwable) { LogStore.err("lyrics-wd", e) } } }
        ui.postDelayed(wd, LYRICS_DEADLINE_MS)
        val slow = Runnable { if (!once.get()) { try { onStage("لسه بدوّر… الكلمات هتظهر أول ما توصل") } catch (e: Throwable) { LogStore.err("lyrics-slow", e) } } }
        ui.postDelayed(slow, LYRICS_SLOW_MS)
        Thread {
            myGen.set(gen)
            try { fetch(app, t, hint, retry, fresh, onStage, { r, m -> done1(r, m) }, allowAi, ai) }
            catch (e: Throwable) { LogStore.err("lyrics-fetch", e); done1(null, "فشل: " + (e.message ?: e.javaClass.simpleName).replace('\n', ' ').take(110)) }
            finally { if (live()) running.remove(k); try { ui.removeCallbacks(wd); ui.removeCallbacks(slow) } catch (_: Throwable) {} }
        }.apply { isDaemon = true }.start()
    }

    /**
     * (v331) بحث LRCLIB بالألبوم والمغني كل واحد لوحده (بعد ما بحث الاسم وحده فشل): اسم+ألبوم · مغني+اسم · ألبوم+اسم · المغني بس (والنتايج بتتقيّم بالاسم/المدة).
     * [done] = لقينا نتيجة كويسة خلاص؛ بنوقف أول ما تتحقق. أقصى 12 طلب.
     */
    private fun lrclibExtra(x: Ctx, names: List<String>, artists: List<String>, albums: List<String>, onStage: (String) -> Unit, done: () -> Boolean) {
        var calls = 0
        fun get(q: String, lbl: String) {
            if (calls >= 12 || done()) return
            calls++
            onStage("🔎 [$lbl] بدوّر في LRCLIB…")
            try {
                val s = httpGet(API + "search?" + q)
                x.answered = true
                if (s != null) { val a = JSONArray(s); for (i in 0 until minOf(a.length(), 20)) x.add(lrcCand(a.getJSONObject(i), x)) }
            } catch (e: Throwable) { x.lastErr = e.message ?: e.javaClass.simpleName }
        }
        val ns = names.filter { it.isNotBlank() }.distinct().take(4)
        val ars = artists.filter { it.isNotBlank() }.distinct().take(2)
        val als = albums.filter { it.isNotBlank() }.distinct().take(2)
        for (al in als) for (tt in ns) get("track_name=" + enc(tt) + "&album_name=" + enc(al), "الألبوم")
        for (ar in ars) for (tt in ns) get("q=" + enc(ar + " " + tt), "المغني")
        for (al in als) for (tt in ns) get("q=" + enc(al + " " + tt), "الألبوم")
        for (ar in ars) get("artist_name=" + enc(ar), "المغني لوحده")
    }

    private class Fixed(val title: String, val artist: String, val album: String, val strong: Boolean)

    /** (v2355) الاسم الصح من غير ذكاء اصطناعي: Deezer وiTunes بالاسم المنضّف، والمدة هي الحَكَم */
    private fun resolveName(t: Track, name: String, by: String): Fixed? {
        val dur = t.durMs / 1000.0
        if (dur <= 0) return null
        val tt = SongId.cleanHint(name).ifBlank { ArNorm.clean(name) }
        if (tt.length < 2) return null
        val ar = if (SongId.looksLikeSite(by) || by.equals("<unknown>", true) || by.equals("unknown", true)) "" else ArNorm.clean(by)
        val q = (ArNorm.clean(tt) + " " + ar).trim()
        var best: Fixed? = null; var top = 0.0
        fun offer(title: String, artist: String, album: String, d: Double) {
            val diff = Math.abs(d - dur)
            if (title.isBlank() || d <= 0 || diff > 3.0) return
            val sim = maxOf(ArNorm.sim(tt, title), ArNorm.sim(q, "$title $artist"))
            if (sim < 0.5 || sim - diff * 0.05 <= top) return
            top = sim - diff * 0.05; best = Fixed(title, artist, album, diff <= 2.0 && sim >= 0.6)
        }
        try {
            httpGet("https://api.deezer.com/search?limit=10&q=" + enc(q))?.let { s -> val a = JSONObject(s).optJSONArray("data") ?: return@let
                for (i in 0 until a.length()) { val o = a.getJSONObject(i)
                    offer(o.optString("title"), o.optJSONObject("artist")?.optString("name") ?: "", o.optJSONObject("album")?.optString("title") ?: "", o.optDouble("duration", 0.0)) } }
        } catch (e: Throwable) { LogStore.add("🎵 تصحيح الاسم (Deezer): " + (e.message ?: "")) }
        try {
            httpGet("https://itunes.apple.com/search?entity=song&limit=10&country=eg&term=" + enc(q))?.let { s -> val a = JSONObject(s).optJSONArray("results") ?: return@let
                for (i in 0 until a.length()) { val o = a.getJSONObject(i)
                    offer(o.optString("trackName"), o.optString("artistName"), o.optString("collectionName"), o.optDouble("trackTimeMillis", 0.0) / 1000.0) } }
        } catch (e: Throwable) { LogStore.add("🎵 تصحيح الاسم (iTunes): " + (e.message ?: "")) }
        return best
    }

    private fun fetch(app: Context, t: Track, hint: Pair<String, String>?, retry: Boolean, fresh: Boolean, onStage: (String) -> Unit, onDone: (LyricsResult?, String) -> Unit, allowAi: Boolean = true, gem: Boolean = false) {
        val k = key(t, M_FULL)
        val hasKeys = EngineRegistry.llm()?.keys()?.isNotEmpty() == true
        // (v2396) مفيش أي سؤال: المحرك بيشتغل في الكلمات بس لو اتطلب صراحةً من زرار المحرك
        fun mayWrite(): Boolean = gem && hasKeys
        if (!fresh && !retry) {
            val c = cached(app, t, M_FULL)
            if (c != null && c.lines.isNotEmpty() && c.complete) { onDone(c, ""); return }   // (v331) نتيجة جزئية قديمة (التطبيق اتقفل في النص) بتتكمّل من الأول
        }
        val name = (hint?.first ?: "").ifBlank { t.title }
        val by = (hint?.second ?: "").ifBlank { t.artist }
        // (v298) مجموعات الأسماء: العربي لوحده والإنجليزي لوحده (لو التعرّف جاب الصيغتين) — كل مجموعة بتعدّي على كل المصادر قبل اللي بعدها
        val hasAr = { s: String -> Regex("[\\u0600-\\u06FF]").containsMatchIn(s) }
        val groups = ArrayList<Pair<String, List<Pair<String, String>>>>()
        groups.add((if (hasAr(name + by)) "عربي" else "إنجليزي") to ArNorm.variants(name, by))
        SongId.alt(t.id)?.let { (an, aa) ->
            val n2 = an.ifBlank { name }; val b2 = aa.ifBlank { by }
            if (ArNorm.fold(n2 + " " + b2) != ArNorm.fold(name + " " + by)) groups.add((if (hasAr(n2 + b2)) "عربي" else "إنجليزي") to ArNorm.variants(n2, b2))
        }
        val vars = groups.flatMap { it.second }.distinct()
        val skip: String? = if (retry) (lastId[k] ?: pickedId(app, t).ifBlank { null }) else null
        val x = Ctx(t, by, 10.0, listOf(name))
        for (p in vars) x.addWant(p.first)   // (v298) أسماء المجموعتين كلها مقبولة في مطابقة النتايج (عربي/إنجليزي)
        if (retry) for (c in candidates(app, t)) x.add(c)   // «الكلمات غلط»: النسخ المحفوظة قبل كده (من أي مصدر) بتدخل في الاختيار من غير ما نستنى الشبكة
        fun best(): LyrCand? = x.found.filter { it.key() != skip }.maxByOrNull { it.score }
        fun runChain(vars: List<Pair<String, String>>, lbl: String) {

            // 1) LRCLIB
            var n = 0
            for ((tt, aa) in vars) {
                n++
                onStage("🔎 [$lbl] بدوّر في LRCLIB ($n/${vars.size})…")
                lrclibRound(x, tt, aa)
                if (best() != null) break
            }
            if (best() == null && x.answered) {
                onStage("🔎 [$lbl] بحث حر في LRCLIB…")
                try {
                    val s = httpGet(API + "search?q=" + enc((ArNorm.clean(vars.firstOrNull()?.first ?: name) + " " + ArNorm.clean(vars.firstOrNull()?.second ?: by)).trim()))
                    if (s != null) { val a = JSONArray(s); for (i in 0 until minOf(a.length(), 20)) x.add(lrcCand(a.getJSONObject(i), x)) }
                } catch (e: Throwable) { x.lastErr = e.message ?: e.javaClass.simpleName }
            }

            // 2) Musixmatch (من أداة lyrics-api): لو مفيش نسخة متزامنة لسه
            fun hasSynced() = x.found.any { it.synced.isNotBlank() && it.key() != skip }
            if (!hasSynced()) {
                var n2 = 0
                for ((tt, aa) in vars) {
                    if (++n2 > 3) break
                    onStage("🔎 بدوّر في Musixmatch ($n2)…")
                    mxmRound(x, tt, aa)
                    if (hasSynced()) break
                }
            }

            // 3) YouTube Music (كلمات عادية) — لو لسه مفيش حاجة
            if (best() == null) {
                var n3 = 0
                for ((tt, aa) in vars) {
                    if (++n3 > 2) break
                    onStage("🔎 بدوّر في YouTube Music ($n3)…")
                    ytRound(x, tt, aa)
                    if (best() != null) break
                }
            }

            // 4) Lyrics.ovh — كلمات عادية، ومحتاج فنان معروف
            if (best() == null && !(retry && skip != null && skip.startsWith("lyrics.ovh"))) {
                var n4 = 0
                for ((tt, aa) in vars) {
                    if (aa.isBlank()) continue
                    if (++n4 > 3) break
                    onStage("🔎 بدوّر في مصدر احتياطي ($n4)…")
                    ovhRound(x, tt, aa)
                    if (best() != null) break
                }
            }

        }
        // (v2397) الأول: كل المصادر مع بعض، بالمغني ومن غيره — مفيش مصدر بيستنى التاني
        if (!retry) {
            onStage("🔎 بدوّر في كل المصادر مع بعض…")
            fanOut(x, searchPairs(name, by, vars)) { best() != null }
        }
        for ((lbl, gv) in groups) { if (best() != null) break; runChain(gv, lbl) }

        // (v2355) مفيش نتيجة: نصحّح الاسم من فهارس الأغاني وندوّر بيه تاني
        if (best() == null) {
            onStage("🔎 بصحّح اسم الأغنية…")
            resolveName(t, name, by)?.let { r ->
                x.addWant(r.title)
                if (r.strong && SongId.override(t.id) == null && !SongId.verified(t.id) && !SongId.tagsLookGood(t.title, t.artist))
                    SongId.saveOverride(t.id, SongMatch(r.title, r.artist, r.album))
                runChain(ArNorm.variants(r.title, r.artist), "الاسم المصحّح")
            }
        }

        // (v331) بحث بالمغني والألبوم كل واحد لوحده (عربي وإنجليزي)
        if (best() == null && x.answered) {
            val alt = SongId.alt(t.id)
            lrclibExtra(x, listOf(name, alt?.first ?: "", ArNorm.clean(name)), listOf(by, alt?.second ?: ""),
                listOf(SongId.albumOf(t.id), SongId.albumLat(t.id)), onStage) { best() != null }
        }

        if (best() == null && !allowAi) {   // (v331) لسه بيتعرّف على الأغنية: ما نحفظش «مفيش كلمات» ولا نشغّل المحرك — الكلمات هتتجاب تاني أول ما الاسم يتحدّد
            onDone(null, "بستنى التعرّف على الأغنية (الاسم/المغني/الألبوم) قبل ما أكمّل الكلمات"); return
        }

        // 5) المحرك يقترح صيغ بديلة للاسم (من غير Google Search) ونعيد البحث بيها
        if (best() == null && x.answered && mayWrite()) {
            onStage("🤖 ${EngineRegistry.nm} بيقترح صيغ تانية للاسم…")
            val alts = altNames(name, by, vars.map { it.first + " " + it.second })
            var n5 = 0
            for ((tt, aa) in alts) {
                if (++n5 > 4) break
                x.addWant(tt)
                onStage("🔎 بجرّب «$tt»…")
                lrclibRound(x, tt, aa)
                if (best() == null) mxmRound(x, tt, aa)
                if (best() != null) break
            }
        }

        // (v345) اتشال: تفريغ/كتابة الكلمات بالمحرك من سماع الصوت — الكلمات من المصادر بس، ولو من غير توقيت بتتوقّت محليًا
        var aiMsg = ""

        var b = best()
        if (b == null) {
            if (!x.answered) { onDone(null, "مفيش اتصال بالمصدر (" + x.lastErr.take(60) + ") — جرّب تاني"); return }
            // فيه مصدر ما ردّش (نت قطع/مهلة): ما نحفظش «ما لقيتش»
            if (x.lastErr.isNotBlank()) { onDone(null, "ما لقيتش الكلمات — وفي مصدر ما ردّش، ممكن تجرّب تاني"); return }
            save(app, t, M_FULL, LyricsResult(name, by, emptyList(), true, 1, 1, emptySet(), "", emptyList(), true, "lrclib"))
            val tail = if (aiMsg.isNotBlank()) " · ${EngineRegistry.nm}: $aiMsg" else ""
            onDone(null, (if (retry) "ما لقيتش نتيجة تانية — جرّب 🎼 نسخ بديلة أو ✍ كلمات يدوي" else "ما لقيتش الأغنية دي (٧ مصادر) — جرّب 🎼 نسخ بديلة أو ✍ كلمات يدوي") + tail)
            return
        }
        val bf: LyrCand = b
        var res = build(t, name, by, bf)
        if (res == null) { onDone(null, "النتيجة فاضية"); return }
        if (myGen.get() != (gens[k] ?: 0)) return
        lastId[k] = bf.key()
        val merged = ArrayList<LyrCand>(x.found)
        for (c in candidates(app, t)) if (merged.none { it.key() == c.key() }) merged.add(c)   // النسخ اللي اتلقت قبل كده (نسخ بديلة) ما بتضيعش
        saveCands(app, t, merged, bf.key())
        if (bf.album.isNotBlank() && SongId.albumOf(t.id).isBlank()) SongId.saveAlbum(t.id, bf.album)   // (v1337) الألبوم بيتملّى من LRCLIB مع الكلمات — البوستر والبحث بالألبوم بيستخدموه
        save(app, t, M_FULL, res); onDone(res, "")
        // (v2397) الكلمات ظهرت خلاص؛ لو من غير توقيت نظبطه على الجهاز بعدها
        if (!res.synced && res.raw.size >= 4 && !retry) {
            val loc = try { localSync(app, t, name, by, res.raw, bf.src) } catch (e: Throwable) { LogStore.err("lyrics-localsync", e); null }
            if (loc != null && myGen.get() == (gens[k] ?: 0)) { save(app, t, M_FULL, loc); onSynced?.invoke(t.id) }
        }
    }

    /**
     * (v250) «🔎 دوّر على نسخ تانية»: المحرك يقترح صيغ بديلة للاسم (من غير Google Search) وندوّر بيها كلها في LRCLIB وMusixmatch
     * (بفرق مدة أوسع لحد 45ث عشان نلقط النسخ المختلفة: راديو/لايف/ريمكس). النسخ الجديدة بتتضاف للقايمة المحفوظة.
     * onDone(عدد النسخ الجديدة، رسالة).
     */
    fun moreVersions(ctx: Context, t: Track, hint: Pair<String, String>?, onStage: (String) -> Unit, onDone: (Int, String) -> Unit) {
        val app = ctx.applicationContext
        val k = key(t, M_FULL)
        if (running.putIfAbsent(k, true) != null) { onDone(0, "لسه شغّال… استنى شوية"); return }
        Thread {
            try {
                val name = (hint?.first ?: "").ifBlank { t.title }
                val by = (hint?.second ?: "").ifBlank { t.artist }
                val vars = ArNorm.variants(name, by)
                onStage("🤖 ${EngineRegistry.nm} بيقترح صيغ تانية للاسم…")
                val alts = altNames(name, by, vars.map { it.first + " " + it.second })
                val qs = LinkedHashMap<String, Pair<String, String>>()
                for (p in vars + alts) qs.putIfAbsent(ArNorm.fold(p.first + " " + p.second), p)
                val x = Ctx(t, by, 45.0, listOf(name))
                for (p in qs.values) x.addWant(p.first)
                var n = 0
                for (p in qs.values.take(8)) {
                    n++
                    onStage("🔎 بدوّر على نسخ تانية ($n/${minOf(qs.size, 8)})…")
                    lrclibRound(x, p.first, p.second)
                    if (n <= 5) mxmRound(x, p.first, p.second)
                }
                if (!x.answered) { onDone(0, "مفيش اتصال بالمصادر (" + x.lastErr.take(60) + ") — جرّب تاني"); return@Thread }
                val old = candidates(app, t)
                val merged = ArrayList<LyrCand>(old)
                var added = 0
                for (c in x.found) if (merged.none { it.key() == c.key() }) { merged.add(c); added++ }
                saveCands(app, t, merged, pickedId(app, t))
                onDone(added, if (added > 0) "لقيت $added نسخة جديدة" else "ما لقيتش نسخ جديدة")
            } catch (e: Throwable) {
                LogStore.err("lyrics-more", e); onDone(0, "فشل: " + (e.message ?: e.javaClass.simpleName).replace('\n', ' ').take(110))
            } finally { running.remove(k) }
        }.apply { isDaemon = true }.start()
    }



    /** السطر الشغّال دلوقتي عند الوقت ده (آخر سطر بدأ)، أو -1 قبل أول سطر */
    fun indexAt(lines: List<LyricLine>, sec: Double): Int {
        var lo = 0; var hi = lines.size - 1; var r = -1
        while (lo <= hi) { val m = (lo + hi) ushr 1; if (lines[m].start <= sec) { r = m; lo = m + 1 } else hi = m - 1 }
        return r
    }

    // ===================== (v250) ترجمة عربية للسطور الأجنبية =====================
    private fun sigOf(lines: List<LyricLine>): String = lines.size.toString() + ":" + lines.joinToString("\n") { it.text }.hashCode()

    private fun isArabicCh(ch: Char) = ch in '\u0600'..'\u06FF' || ch in '\u0750'..'\u077F' || ch in '\uFB50'..'\uFDFF' || ch in '\uFE70'..'\uFEFF'

    /** السطر أجنبي = حروفه غير العربية أكتر من العربية (السطور العربي والمخلوطة العربي-الغالب ما بتتترجمش) */
    fun isForeign(s: String): Boolean {
        var ar = 0; var ot = 0
        for (ch in s) { if (!Character.isLetter(ch)) continue; if (isArabicCh(ch)) ar++ else ot++ }
        return ot >= 2 && ot > ar
    }

    /** الترجمة المحفوظة لنفس الكلمات: قايمة بنفس ترتيب السطور، "" = السطر ما اتترجمش (عربي أصلًا). null = مفيش ترجمة محفوظة للكلمات دي */
    fun translation(ctx: Context, t: Track, r: LyricsResult): List<String>? = try {
        val o = JSONObject(trFile(ctx, t).readText())
        val a = o.getJSONArray("tr")
        if (o.optString("sig") != sigOf(r.lines) || a.length() != r.lines.size) null
        else List(a.length()) { a.optString(it, "") }
    } catch (_: Throwable) { null }


    /** بيترجم السطور الأجنبية بس (دفعات 40 سطر) بالمحرك من غير Google Search. onDone(نجح؟، رسالة). بيتحفظ كله أو ولا حاجة */
    fun translate(ctx: Context, t: Track, r: LyricsResult, onStage: (String) -> Unit, onDone: (Boolean, String) -> Unit) {
        val app = ctx.applicationContext
        val k = "tr${t.id}_${t.durMs}"
        if (trRun.putIfAbsent(k, true) != null) { onDone(false, "الترجمة شغّالة دلوقتي"); return }
        Thread {
            try { doTranslate(app, t, r, onStage, onDone) }
            catch (e: Throwable) { LogStore.err("lyrics-tr", e); onDone(false, "فشل: " + (e.message ?: e.javaClass.simpleName).replace('\n', ' ').take(110)) }
            finally { trRun.remove(k) }
        }.apply { isDaemon = true }.start()
    }

    private fun doTranslate(app: Context, t: Track, r: LyricsResult, onStage: (String) -> Unit, onDone: (Boolean, String) -> Unit) {
        val llm = EngineRegistry.llm()
        if (llm == null) { onDone(false, EngineRegistry.noLlmMsg()); return }
        val keys = llm.keys()
        if (keys.isEmpty()) { onDone(false, "الترجمة محتاجة مفتاح للمحرك الحالي"); return }
        val idx = r.lines.indices.filter { isForeign(r.lines[it].text) }
        val out = Array(r.lines.size) { "" }
        val batches = idx.chunked(40)
        var rot = 0
        var lastErr = ""
        for ((bi, b) in batches.withIndex()) {
            onStage("🌐 بترجم السطور الأجنبية (${bi + 1}/${batches.size})…")
            val pr = buildString {
                append("ترجم سطور كلمات الأغنية دي للعربية. الأغنية: \"${r.title}\"" + (if (r.artist.isNotBlank()) " — ${r.artist}" else "") + ".\n")
                append("القواعد: ترجمة سلسة ومفهومة بتحافظ على المعنى والإحساس، من غير شرح ولا تعليقات. ")
                append("ماتغيّرش الأرقام، ماتدمجش سطرين في سطر، وماتسيبش سطر من غير ترجمة. ")
                append("لو السطر أصوات من غير معنى (زي la la la أو oh oh) رجّعه زي ما هو. لو السطر عربي أصلًا رجّع \"\".\n")
                append("السطور (الرقم: النص):\n")
                for (i in b) append(i).append(": ").append(r.lines[i].text.replace('\n', ' ')).append('\n')
                append("رجّع JSON بس بالشكل ده: {\"t\":{\"<الرقم>\":\"<الترجمة>\"}}")
            }
            var ok = false
            for (a in 0 until keys.size.coerceAtMost(4)) {
                try {
                    val res = llm.call(keys[(rot + a) % keys.size], LlmReq(pr, null, 8192, 0.2, json = true))
                    val m = JSONObject(cleanJson(res.text)).optJSONObject("t") ?: throw java.io.IOException("رد غير مفهوم")
                    var got = 0
                    for (i in b) { val v = m.optString(i.toString(), "").trim(); if (v.isNotEmpty()) { out[i] = v; got++ } }
                    if (got == 0) throw java.io.IOException("الرد فاضي")
                    rot += a + 1; ok = true; break
                } catch (e: Throwable) { lastErr = e.message ?: e.javaClass.simpleName }
            }
            if (!ok) { onDone(false, "الترجمة ما كملتش (" + lastErr.replace('\n', ' ').take(70) + ") — جرّب تاني"); return }
        }
        try {
            val a = JSONArray(); for (s in out) a.put(s)
            trFile(app, t).writeText(JSONObject().put("sig", sigOf(r.lines)).put("tr", a).toString())
        } catch (e: Throwable) { onDone(false, "ما قدرتش أحفظ الترجمة"); return }
        version++
        onDone(true, "")
    }
}
/** (v1629) 🎵 كلمات الأغاني من الترجمة: الجمل المعلّمة isSong بتتجمّع ككلمات نضيفة — المنطق النقي بيختبره lyricstest. */
object Lyrics {
    /** أسطر الأغاني بالترتيب (الترجمة وإلا الأصل) — بيتجاهل الفاضي والمكرر ورا بعض */
    fun lines(subs: List<Sub>): List<String> {
        val out = ArrayList<String>()
        for (s in subs) {
            if (!s.isSong) continue
            val t = s.translated.ifBlank { s.original }.trim()
            if (t.isEmpty()) continue
            if (out.lastOrNull() == t) continue
            out.add(t)
        }
        return out
    }

    fun text(title: String, lines: List<String>): String = "🎵 «" + title.trim() + "»\n\n" + lines.joinToString("\n")
}

/**
 * (v1855 — بطلب علي) ميتاداتا الأغنية: الفنان والألبوم والغلاف.
 * نفس مصدر الكلمات (LRCLIB) + مصادر مجانية بدون مفتاح (Deezer ← iTunes).
 * كل حاجة بتتكاش على القرص (JSON + صورة) — الغلاف مش بيتحمّل كل مرة ومش بيستهلك داتا من غير داعي.
 */
object TrackMeta {
    class Meta(val artist: String, val album: String, val art: String)

    private const val UA = "Subtitler/2.55 (Android; music meta)"
    private val mem = ConcurrentHashMap<String, Meta>()
    private val busy = ConcurrentHashMap<String, Boolean>()

    private fun dir(ctx: Context) = File(ctx.filesDir, "trackmeta").apply { mkdirs() }
    fun keyOf(t: Track) = "t" + t.id + "_" + t.durMs
    fun coverFile(ctx: Context, t: Track) = File(dir(ctx), keyOf(t) + ".jpg")

    /** المحفوظ على الجهاز — أو null لو لسه ما اتجابش */
    fun cached(ctx: Context, t: Track): Meta? {
        val k = keyOf(t)
        mem[k]?.let { return it }
        return try {
            val f = File(dir(ctx), k + ".json")
            if (!f.exists()) null else JSONObject(f.readText()).let { o ->
                Meta(o.optString("artist", ""), o.optString("album", ""), o.optString("art", "")).also { mem[k] = it }
            }
        } catch (_: Throwable) { null }
    }

    private fun save(ctx: Context, t: Track, m: Meta) {
        try {
            File(dir(ctx), keyOf(t) + ".json").writeText(JSONObject().put("artist", m.artist).put("album", m.album).put("art", m.art).toString())
            mem[keyOf(t)] = m
        } catch (_: Throwable) {}
    }

    /** الغلاف محفوظ على القرص (Bitmap) — أو null */
    fun coverBitmap(ctx: Context, t: Track): android.graphics.Bitmap? = try {
        val f = coverFile(ctx, t)
        if (f.exists() && f.length() > 512) android.graphics.BitmapFactory.decodeFile(f.absolutePath) else null
    } catch (_: Throwable) { null }

    /** بديل مرتب لما مفيش غلاف: حرف أول الأغنية على لون هادي (مش صورة مكسورة) */
    fun letterBitmap(title: String, px: Int, bg: Int, fg: Int): android.graphics.Bitmap {
        val n = px.coerceIn(24, 512)
        val b = android.graphics.Bitmap.createBitmap(n, n, android.graphics.Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(b)
        c.drawColor(bg)
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        p.color = fg; p.textSize = n * 0.46f; p.textAlign = android.graphics.Paint.Align.CENTER
        p.typeface = android.graphics.Typeface.DEFAULT_BOLD
        val ch = title.trim().take(1).ifEmpty { "♪" }
        c.drawText(ch, n / 2f, n / 2f + p.textSize * 0.36f, p)   // (v1855) من غير fontMetrics — خط البيسلاين في النص بالتقريب
        return b
    }

    /** بيجيب الميتاداتا (كاش الأول) — بيتنادى من خيط خلفي */
    fun load(ctx: Context, t: Track, title: String, artist: String): Meta? {
        cached(ctx, t)?.let { if (it.artist.isNotBlank() || it.album.isNotBlank() || it.art.isNotBlank()) return it }
        val k = keyOf(t)
        if (busy.put(k, true) != null) return cached(ctx, t)
        try {
            val m = fetch(title, artist) ?: return null
            save(ctx, t, m)
            if (m.art.isNotBlank() && !coverFile(ctx, t).exists()) {
                try { val by = httpBytes(m.art); if (by != null && by.size > 512) coverFile(ctx, t).writeBytes(by) } catch (_: Throwable) {}
            }
            return m
        } catch (_: Throwable) { return null } finally { busy.remove(k) }
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private fun httpGet(u: String): String? = try {
        val c = URL(u).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 6000; c.readTimeout = 8000
            c.setRequestProperty("User-Agent", UA); c.setRequestProperty("Accept", "application/json")
            if (c.responseCode !in 200..299) null else c.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally { c.disconnect() }
    } catch (_: Throwable) { null }

    private fun httpBytes(u: String): ByteArray? = try {
        val c = URL(u).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 6000; c.readTimeout = 12000
            c.setRequestProperty("User-Agent", UA)
            if (c.responseCode !in 200..299) null else c.inputStream.use { it.readBytes() }
        } finally { c.disconnect() }
    } catch (_: Throwable) { null }

    /** Deezer (فنان + ألبوم + غلاف في طلب واحد) ← iTunes ← LRCLIB (فنان/ألبوم بس) */
    private fun fetch(title: String, artist: String): Meta? {
        if (title.isBlank()) return null
        val q = (title + " " + artist).trim()
        httpGet("https://api.deezer.com/search?q=" + enc(q) + "&limit=5")?.let { s ->
            try {
                val a = JSONObject(s).optJSONArray("data")
                if (a != null && a.length() > 0) {
                    var pick: JSONObject? = null; var best = -1.0
                    for (i in 0 until a.length()) {
                        val o = a.getJSONObject(i)
                        val sc = ArNorm.sim(title, o.optString("title", ""))
                        if (sc > best) { best = sc; pick = o }
                    }
                    val o = pick ?: a.getJSONObject(0)
                    val ar = o.optJSONObject("artist")?.optString("name", "") ?: ""
                    val al = o.optJSONObject("album")
                    val alb = al?.optString("title", "") ?: ""
                    var art = al?.optString("cover_xl", "") ?: ""
                    if (art.isBlank()) art = al?.optString("cover_big", "") ?: ""
                    if (ar.isNotBlank() || alb.isNotBlank() || art.isNotBlank()) return Meta(ar, alb, art)
                }
            } catch (_: Throwable) {}
        }
        httpGet("https://itunes.apple.com/search?term=" + enc(q) + "&entity=song&limit=3")?.let { s ->
            try {
                val a = JSONObject(s).optJSONArray("results")
                if (a != null && a.length() > 0) {
                    val o = a.getJSONObject(0)
                    val art = o.optString("artworkUrl100", "").replace("100x100", "600x600")
                    val ar = o.optString("artistName", ""); val alb = o.optString("collectionName", "")
                    if (ar.isNotBlank() || alb.isNotBlank() || art.isNotBlank()) return Meta(ar, alb, art)
                }
            } catch (_: Throwable) {}
        }
        httpGet("https://lrclib.net/api/search?track_name=" + enc(title) + (if (artist.isNotBlank()) "&artist_name=" + enc(artist) else ""))?.let { s ->
            try {
                val a = JSONArray(s)
                if (a.length() > 0) {
                    val o = a.getJSONObject(0)
                    return Meta(o.optString("artistName", ""), o.optString("albumName", ""), "")
                }
            } catch (_: Throwable) {}
        }
        return null
    }
}
