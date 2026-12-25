package com.tttt.subtitler

import android.app.Application
import com.liskovsoft.mediaserviceinterfaces.data.MediaFormat
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

/**
 * (v1163) جودة يوتيوب على التلفزيون.
 *  - HARD = 720: أقصى جودة على التلفزيون في أي حالة (تلقائي أو يدوي من زرار الجودة) — مفيش 1080 / 2K / 4K.
 *  - التلفزيون بيفتح الفيديو لوحده على «tv_ytq» (الافتراضي 480): أعلى جودة ≤ القيمة دي، ولو مفيش ينزل لأقل واحدة.
 *  - tv_ytq مفتاح خاص بالتلفزيون (بادئة tv_ ما بتتزامنش مع yt_maxh بتاع الموبايل) — بيتعدّل من إعدادات التلفزيون، أو من الموبايل بسؤال «تثبيت للتلفزيون؟».
 */
object TvQ {
    const val HARD = 720
    const val DEF = 480
    const val KEY = "tv_ytq"
    fun auto(): Int = Cfg.int(KEY, DEF).coerceIn(144, HARD)
    /** أعلى ارتفاع ≤ auto() من الارتفاعات المتاحة، ولو كلها أعلى منه: أقل واحد */
    fun pickFrom(hs: List<Int>): Int {
        val a = auto()
        return hs.filter { it in 1..a }.maxOrNull() ?: (hs.filter { it > 0 }.minOrNull() ?: 0)
    }
    /** جودة الموبايل → جودة التلفزيون المثبّتة: أقل من 480 بتترفع لـ480، وأعلى منها (720 فما فوق / أعلى جودة) بتنزل لـ480 — ثابتة 480 */
    fun fromPhone(@Suppress("UNUSED_PARAMETER") phoneH: Int): Int = DEF

    /** على الموبايل بعد اختيار جودة يوتيوب: «تثبيت الجودة دي للتلفزيون؟» — أيوه ← تتبعت للتلفزيون، لأ ← التلفزيون يفضل على إعداده هو */
    fun askPin(act: android.app.Activity, phoneH: Int) {
        try {
            if (DeviceUi.realTvCached) return
            if (RemoteClient.pairedList().isEmpty()) return
            val v = fromPhone(phoneH)
            GAlert(act).setTitle("📺 تثبيت الجودة للتلفزيون؟")
                .setMessage("التلفزيون هيفتح يوتيوب على " + v + "p ثابتة (أقصى حاجة تقدر تفتحها بإيدك من زرار الجودة 720p، ومفيش 1080 ولا 2K ولا 4K).")
                .setPositiveButton("أيوه، ثبّتها") { _, _ ->
                    Thread {
                        var ok = false
                        try {
                            if (RemoteClient.ensureConnected(act, 6000L)) {
                                val (c, _) = RemoteClient.postJson("/look", org.json.JSONObject().put("set", org.json.JSONObject().put(KEY, v.toString())))
                                ok = c == 200
                            }
                        } catch (e: Throwable) { LogStore.err("TvQ:pin", e) }
                        act.runOnUiThread { Notice.show(act, (if (ok) "📺 جودة التلفزيون: " + v + "p" else "⚠ ما قدرتش أوصل للتلفزيون — غيّرها من إعدادات التلفزيون ← الفيديوهات").toString(), 2800L) }
                    }.also { it.isDaemon = true }.start()
                }
                .setNegativeButton("لأ", null)
                .show()
        } catch (e: Throwable) { LogStore.err("TvQ:ask", e) }
    }
}

/**
 * (v889) جلب روابط فيديو/صوت يوتيوب من محرك MeeTube نفسه (MediaServiceCore) — بدل طبقة الاستخراج القديمة بتاعت Joyboy
 * (YtNp/YtFast/YtExtract-clients اتمسحوا). بيتنده من خيط خلفي بس (الطلب متزامن).
 * بيطلّع نفس الأشكال اللي المشغّل والموسيقى والتحميل متعودين عليها: Got (url + صوت منفصل + قايمة الجودات JSON) و YtPick.
 */
object MtYt {
    /** بيتحط من JoyApp.onCreate */
    @Volatile var app: Application? = null

    /** نتيجة جاهزة للمشغّل: url (+ صوت منفصل لو فيه) + قايمة الجودات JSON
     *  (v1868) live = بث مباشر شغّال دلوقتي (الرابط HLS) — المشغّل بيعامله كـlive: من غير كاش ديسك ومن غير استكمال. */
    class Got(val url: String, val audio: String?, val ua: String, val title: String, val qlist: String, val by: String, val live: Boolean = false)

    private const val TTL = 90L * 60 * 1000L
    private val cache = ConcurrentHashMap<String, Pair<Long, MediaItemFormatInfo>>()
    private val warming = ConcurrentHashMap<String, Long>()
    @Volatile var lastWhy: String = ""

    fun clearCache() { cache.clear() }

    private fun boot() { app?.let { com.tttt.subtitler.mtui.MtEngine.boot(it); applyLocale(); applyGood() } }

    @Volatile private var goodApplied = false
    @Volatile private var recovering = false
    /** (v2230) أول تشغيل للمحرك: نرجّع آخر عميل نجح (صالح 12 ساعة) عشان الفيديو يفتح على طول */
    private fun applyGood() {
        if (goodApplied) return
        goodApplied = true
        val p = Cfg.str(GOOD_KEY, "").split('|')
        if (p.size == 2 && System.currentTimeMillis() - (p[1].toLongOrNull() ?: 0L) < 12L * 3600 * 1000) force(p[0]) else Cfg.put(GOOD_KEY, "")
    }

    /** (v2077) بلد المحرك = بلد الموبايل (YtLocale.gl) · (v2186) ولغته = لغة التطبيق (YtLocale.hl) — كانت لغة الموبايل فالأسامي بتيجي إنجليزي.
     *  بنقارن بقيمة المحرك نفسه: invalidateCache بيعمل LocaleManager جديد بلغة الموبايل */
    private fun applyLocale() {
        try {
            val lm = com.liskovsoft.googlecommon.common.locale.LocaleManager.instance()
            val g = YtLocale.gl(); val h = YtLocale.hl()
            if (lm.country != g) lm.setCountry(g)
            if (lm.language != h) lm.setLanguage(h)
            dropOldLangCache(h)
        } catch (_: Throwable) {}
    }

    @Volatile private var hlSeen = ""
    /** (v2186) اللغة اتغيّرت: امسح قوايم يوتيوب المحفوظة باللغة القديمة (مرة واحدة) */
    private fun dropOldLangCache(h: String) {
        if (h == hlSeen) return
        val a = app ?: return
        if (Cfg.str("yt_hl_applied", "") != h) {
            for (n in listOf("yt_snap_1.json", "yt_home.json", "yt_mt_home.json", "yt_feed.json")) try { java.io.File(a.filesDir, n).delete() } catch (_: Throwable) {}
            cache.clear()
            Cfg.put("yt_hl_applied", h)
        }
        hlSeen = h
    }   // (v1111 Y6d) كان MobileMainApplication.boot

    /** (v1104 Y4) خدمة العناصر (لايك/اشتراك) — من خيط خلفي */
    fun itemSvc() = service()

    /** (v1103 Y1) تشغيل محرك MeeTube من برّه (شاشة دخول الكود) */
    fun ensureBoot() = boot()

    private fun service() = run { boot(); YouTubeServiceManager.instance().mediaItemService }

    /** معلومات الفورمات للفيديو (كاش 90 دقيقة). null لو فشل — والسبب في lastWhy. */
    fun info(id: String, fresh: Boolean = false): MediaItemFormatInfo? {
        if (!fresh) cache[id]?.takeIf { System.currentTimeMillis() - it.first < TTL }?.let { return it.second }
        val t0 = System.currentTimeMillis()
        return try {
            var fi = service().getFormatInfo(id)
            // (v2230) العميل المثبّت ما قدرش على الفيديو ده (عمر/أطفال…): نرجع لترتيب المحرك العادي
            if ((fi == null || fi.isUnplayable) && !recovering && Cfg.str(GOOD_KEY, "").isNotEmpty()) {
                force(null); Cfg.put(GOOD_KEY, "")
                fi = service().getFormatInfo(id)
            }
            if (fi == null) { lastWhy = "MeeTube مرجّعش معلومات للفيديو"; return null }
            if (fi.isUnplayable) { lastWhy = fi.playabilityReason ?: "الفيديو مش متاح"; return null }
            cache[id] = Pair(System.currentTimeMillis(), fi)
            lastWhy = ""
            LogStore.add("⏱ MeeTube $id: " + (System.currentTimeMillis() - t0) + "ms")
            fi
        } catch (e: Throwable) {
            lastWhy = e.javaClass.simpleName + ": " + (e.message ?: "")
            LogStore.err("MtYt:info", e); null
        }
    }

    /** تسخين: أول ما صباعك يلمس فيديو نبدأ نجيب معلوماته في الخلفية */
    fun warm(id: String) {
        if (id.length != 11 || cache.containsKey(id)) return
        val now = System.currentTimeMillis()
        val prev = warming[id]
        if (prev != null && now - prev < 60_000L) return
        warming[id] = now
        if (warming.size > 40) warming.entries.removeAll { now - it.value > 120_000L }
        try { warmExec.execute { try { info(id) } catch (_: Throwable) {} } } catch (_: Throwable) {}   // (v1785 — تدقيق4-ب) مسبح ثابت بدل خيط لكل فيديو
    }

    /** (v1785 — تدقيق4-ب) تسخين يوتيوب: خيطين daemon بس وقايمة 8 بترمي الأقدم — سكرول سريع ما يعملش 100 طلب */
    private val warmExec = java.util.concurrent.ThreadPoolExecutor(2, 2, 30L, java.util.concurrent.TimeUnit.SECONDS,
        java.util.concurrent.LinkedBlockingQueue(8), java.util.concurrent.ThreadFactory { r -> Thread(r).apply { isDaemon = true } },
        java.util.concurrent.ThreadPoolExecutor.DiscardOldestPolicy())

    fun warmOnTouch(v: android.view.View, id: () -> String) {
        v.setOnTouchListener { _, e -> if (e.actionMasked == android.view.MotionEvent.ACTION_DOWN) warm(id()); false }
    }

    private val CHROME = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"

    private fun uaFor(fi: MediaItemFormatInfo): String {
        val ci = try { fi.clientInfo } catch (_: Throwable) { null } ?: return CHROME
        // (v2230) هوية العميل الحقيقية من المحرك (AppClient داخلي في المكتبة فبنقراها بالريفلكشن)
        try { (ci.javaClass.getMethod("getUserAgent").invoke(ci) as? String)?.takeIf { it.isNotBlank() }?.let { return it } } catch (_: Throwable) {}
        val n = ci.clientName ?: ""; val v = ci.clientVersion ?: ""
        val os = ci.osVersion ?: ""
        return when {
            n.startsWith("ANDROID_VR") -> "com.google.android.apps.youtube.vr.oculus/$v (Linux; U; Android ${os.ifBlank { "12L" }}; eureka-user Build/SQ3A.220605.009.A1) gzip"
            n.startsWith("ANDROID") -> "com.google.android.youtube/$v (Linux; U; Android ${os.ifBlank { "14" }}) gzip"
            n.startsWith("IOS") -> "com.google.ios.youtube/$v (iPhone16,2; U; CPU iOS ${os.replace('.', '_').ifBlank { "17_5" }} like Mac OS X;)"
            else -> CHROME
        }
    }

    private fun hasUrl(f: MediaFormat) = !f.url.isNullOrEmpty()
    private fun isMp4(f: MediaFormat) = (f.mimeType ?: "").contains("mp4", true)
    private fun bitrate(f: MediaFormat) = f.bitrate?.toLongOrNull() ?: 0L

    /** أحسن صوت: m4a أولًا (يشتغل في كل مكان) وأعلى بتريت، ومن مسار الصوت الأصلي لو الفيديو متعدد اللغات */
    private fun bestAudio(fs: List<MediaFormat>): MediaFormat? {
        val au = fs.filter { (it.mimeType ?: "").startsWith("audio/") && hasUrl(it) && !it.isDrc }
        if (au.isEmpty()) return null
        val orig = au.filter { val t = it.audioTrackId ?: ""; t.isEmpty() || t.contains("original", true) || t.endsWith(".4") }
        val pool = if (orig.isNotEmpty()) orig else au
        val pm = pool.filter { isMp4(it) }.ifEmpty { pool }
        return pm.maxByOrNull { bitrate(it) }
    }

    /** (v1921) ترتيب الكودك على التلفزيون: H.264 الأول (كل الأجهزة بتفكه بالهاردوير)، بعده HEVC، بعده VP9، وAV1 آخر حاجة.
     *  السبب: AV1/VP9 على بعض التلفزيونات الصوت بيشتغل والصورة سودا (مفيش ديكودر) ولما الجودة بتتغيّر بيجي كودك تاني فالصورة ترجع. */
    private fun codecRank(f: MediaFormat): Int {
        val m = (f.mimeType ?: "").lowercase()
        return when {
            m.contains("avc") -> 0
            m.contains("hev") || m.contains("hvc") -> 1
            m.contains("vp9") || m.contains("vp09") -> 2
            m.contains("av01") || m.contains("av1") -> 3
            else -> 1
        }
    }

    /** أحسن ملف فيديو لارتفاع واحد: التلفزيون ← أضمن كودك الأول ثم mp4 ثم أعلى بتريت، غير كده زي ما كان (mp4 ثم أعلى بتريت) */
    private fun pickVideo(g: List<MediaFormat>): MediaFormat? {
        if (!DeviceUi.realTvCached) return g.filter { isMp4(it) }.ifEmpty { g }.maxByOrNull { bitrate(it) }
        val best = g.minOfOrNull { codecRank(it) } ?: return null
        val pool = g.filter { codecRank(it) == best }
        return pool.filter { isMp4(it) }.ifEmpty { pool }.maxByOrNull { bitrate(it) }
    }

    private class Q(val label: String, val url: String, val audio: String?, val h: Int)

    private fun build(fi: MediaItemFormatInfo, maxH: Int): Pair<List<Q>, String?> {
        val adaptive = try { fi.adaptiveFormats ?: emptyList() } catch (_: Throwable) { emptyList<MediaFormat>() }
        val muxed = try { fi.urlFormats ?: emptyList() } catch (_: Throwable) { emptyList<MediaFormat>() }
        val audio = bestAudio(adaptive)
        val out = ArrayList<Q>()
        // فيديو منفصل (+ الصوت المنفصل): أحسن ملف لكل ارتفاع، mp4 أولًا
        val vids = adaptive.filter { (it.mimeType ?: "").startsWith("video/") && hasUrl(it) && it.height > 0 }
        if (audio != null) {
            for ((h, g) in vids.groupBy { it.height }) {
                val pick = pickVideo(g) ?: continue
                out.add(Q(h.toString() + "p", pick.url, audio.url, h))
            }
        }
        // ملفات متدمجة (فيديو+صوت في ملف واحد، غالبًا 360p/720p)
        for (m in muxed) {
            if (!hasUrl(m) || m.height <= 0) continue
            if (out.any { it.h == m.height }) continue
            out.add(Q(m.height.toString() + "p", m.url, null, m.height))
        }
        out.sortByDescending { it.h }
        // (v1163) التلفزيون: القايمة (اللي بتتختار منها بإيدك) سقفها 720 ثابت — مفيش 1080/2K/4K خالص. الجودة اللي بيفتح بيها لوحده في video() (TvQ.auto)
        val capH = if (DeviceUi.realTvCached) TvQ.HARD else maxH
        // (v2180) الموبايل: القايمة كاملة دايمًا — yt_maxh بيحدد جودة البداية بس (كان بيقص القايمة فاللي يختار 144 مرة يتحبس عليها)
        val capped = if (capH > 0 && DeviceUi.realTvCached) out.filter { it.h <= capH }.ifEmpty { out.takeLast(1) } else out
        return Pair(capped, audio?.url)
    }

    private fun qlistJson(qs: List<Q>): String {
        val a = JSONArray()
        for (q in qs) a.put(JSONObject().put("l", q.label).put("u", q.url).put("a", q.audio ?: "").put("h", q.h))
        return a.toString()
    }

    /** فيديو للمشغّل بأعلى جودة ≤ maxH (0 = الأعلى) — null لو فشل (السبب في lastWhy) */
    fun video(id: String, maxH: Int, fresh: Boolean = false): Got? {
        val fi = info(id, fresh) ?: return null
        val ua = uaFor(fi)
        val title = YtTitles.of(id, fi.title ?: "")
        // (v1868 — بطلب علي) البث المباشر: روابط الفورمات العادية بتدّي أول جزء من البث بس، فالمشغّل كان بيقف على صورة ستاتيك.
        // البث بيتشغّل من hlsManifestUrl (ExoPlayer بيفهمه كـlive) وبيتعلم live عشان المشغّل ما يعملوش كاش ديسك ولا استكمال من مكان قديم.
        val live = try { fi.isLive() } catch (_: Throwable) { false }
        val hls0 = try { fi.hlsManifestUrl } catch (_: Throwable) { null }
        if (live && !hls0.isNullOrEmpty()) return Got(hls0, null, ua, title, "", "MeeTube·Live", live = true)
        val (qs, _) = build(fi, maxH)
        try { for (q in qs) { NetCache.bindStable(q.url, stableKey(id, q.url)); q.audio?.takeIf { it.isNotEmpty() }?.let { a -> NetCache.bindStable(a, stableKey(id, a)) } } } catch (_: Throwable) {}   // (v2100) كل الجودات (مش الأعلى بس): تبديل الجودة كان بيكتب الكاش بمفتاح اللينك وبيضيع بعد القفل
        val top = if (DeviceUi.realTvCached) TvQ.pickFrom(qs.map { it.h }).let { h -> qs.firstOrNull { it.h == h } ?: qs.firstOrNull() } else if (maxH > 0) qs.firstOrNull { it.h <= maxH } ?: qs.lastOrNull() else qs.firstOrNull()   // (v1163)(v2180)
        val cn = try { (fi.clientInfo as? Enum<*>)?.name ?: fi.clientInfo?.clientName } catch (_: Throwable) { null }
        LogStore.add("🎞 $id جودات: " + qs.joinToString("/") { it.h.toString() } + " · البداية " + (top?.h ?: 0) + " · عميل " + (cn ?: "؟"))
        if (top != null) {
            val g = Got(top.url, top.audio, ua, title, qlistJson(qs), "MeeTube", live)
            try { bindKeys(id, g); saveOffline(id, g) } catch (_: Throwable) {}   // (v2099) مفتاح كاش ثابت + نسخة محفوظة للتشغيل أوفلاين
            return g
        }
        if (!hls0.isNullOrEmpty()) return Got(hls0, null, ua, title, "", "MeeTube·HLS", live)
        lastWhy = if (live) "البث المباشر مش بيدّي رابط HLS من التطبيق" else if (fi.containsSabrFormats()) "الفيديو ده SABR بس (من غير روابط مباشرة)" else "مفيش روابط مباشرة للفيديو"
        return null
    }

    /** (v2099) مفتاح كاش ثابت لملف يوتيوب: الفيديو + itag (+ xtags لمسارات الصوت المتعددة) — مش اللينك */
    private fun stableKey(id: String, url: String): String {
        val u = android.net.Uri.parse(url)
        return "yt:" + id + ":" + (u.getQueryParameter("itag") ?: "x") + ":" + (u.getQueryParameter("xtags") ?: "") + ":" + (u.getQueryParameter("clen") ?: "")   // (v2100) + الحجم: نفس الـitag من عميل تاني ممكن يبقى ملف مختلف — ماينفعش يتخلط في كاش واحد
    }
    private fun bindKeys(id: String, g: Got) {
        if (g.live) return
        NetCache.bindStable(g.url, stableKey(id, g.url))
        g.audio?.takeIf { it.isNotEmpty() }?.let { NetCache.bindStable(it, stableKey(id, it)) }
    }
    private fun offPrefs() = app?.getSharedPreferences("yt_off_v1", android.content.Context.MODE_PRIVATE)
    private fun saveOffline(id: String, g: Got) {
        if (g.live) return
        val p = offPrefs() ?: return
        val o = JSONObject().put("t", System.currentTimeMillis()).put("u", g.url).put("a", g.audio ?: "").put("ua", g.ua).put("ti", g.title).put("q", g.qlist)
        val ed = p.edit().putString(id, o.toString())
        val all = p.all
        if (all.size > 30) all.entries.sortedBy { e -> try { JSONObject(e.value as String).optLong("t") } catch (_: Throwable) { 0L } }.take(all.size - 30).forEach { e -> ed.remove(e.key) }
        ed.apply()
    }
    /** (v2099) الفيديو اللي اتشغّل قبل كده وليه جزء في الكاش: بيتشغّل من القرص حتى من غير نت (اللينك القديم + مفتاح الكاش الثابت). null لو مفيش كاش كفاية */
    fun offline(id: String): Got? = try {
        val ctx = app ?: return null
        val s = offPrefs()?.getString(id, null) ?: return null
        val o = JSONObject(s)
        val ql = o.optString("q")
        val cands = ArrayList<Pair<String, String?>>()   // (فيديو، صوت)
        cands.add(Pair(o.getString("u"), o.optString("a").ifEmpty { null }))
        try { val qa = JSONArray(ql); for (i in 0 until qa.length()) { val q = qa.getJSONObject(i); val u = q.optString("u"); if (u.isNotEmpty() && cands.none { c -> c.first == u }) cands.add(Pair(u, q.optString("a").ifEmpty { null })) } } catch (_: Throwable) {}
        var best: Pair<String, String?>? = null; var bestN = 0L
        for (c in cands) {   // (v2100) أي جودة اتحمّل منها جزء — مش الأعلى بس
            val k = stableKey(id, c.first)
            NetCache.bindStable(c.first, k)
            c.second?.let { a -> NetCache.bindStable(a, stableKey(id, a)) }
            val n = NetCache.cachedStable(ctx, k)
            if (n >= 256L * 1024 && n > bestN) { best = c; bestN = n }
        }
        best?.let { c -> Got(c.first, c.second, o.optString("ua"), o.optString("ti"), ql, "MeeTube·Cache") }
    } catch (_: Throwable) { null }
    /** (v2099) الطوارئ: مسح النسخ المحفوظة (روابط/عناوين الفيديوهات) */
    fun wipeOffline() { try { offPrefs()?.edit()?.clear()?.apply() } catch (_: Throwable) {} }

    /** رابط الصوت بس (m4a) */
    fun audio(id: String, @Suppress("UNUSED_PARAMETER") maxH: Int = 0): YtPick? {
        val fi = info(id) ?: return null
        val adaptive = try { fi.adaptiveFormats ?: emptyList() } catch (_: Throwable) { emptyList<MediaFormat>() }
        val au = bestAudio(adaptive)
        val dur = (fi.lengthSeconds?.toLongOrNull() ?: 0L) * 1000L
        val ua = uaFor(fi)
        if (au != null) return YtPick(au.url, null, ua, fi.title ?: "", 0, "", dur)
        // مفيش صوت منفصل: نستخدم أصغر ملف متدمج (الصوت بيتفك منه)
        val muxed = try { fi.urlFormats ?: emptyList() } catch (_: Throwable) { emptyList<MediaFormat>() }
        val m = muxed.filter { hasUrl(it) }.minByOrNull { if (it.height > 0) it.height else Int.MAX_VALUE } ?: run { lastWhy = "مفيش رابط صوت"; return null }
        return YtPick(m.url, null, ua, fi.title ?: "", 0, "", dur)
    }

    /** نفس الدالة بشكل YtPick للتحميل/الهاند-أوف: أحسن جودة ≤ maxH */
    fun pick(id: String, maxH: Int): YtPick? {
        val g = video(id, maxH) ?: return null
        val h = try { val qa = JSONArray(g.qlist); var r = qa.optJSONObject(0)?.optInt("h") ?: 0; for (i in 0 until qa.length()) { val o = qa.optJSONObject(i); if (o != null && o.optString("u") == g.url) { r = o.optInt("h"); break } }; r } catch (_: Throwable) { 0 }   // (v1163) التلفزيون: المختار مش دايمًا الأول
        val dur = (info(id)?.lengthSeconds?.toLongOrNull() ?: 0L) * 1000L
        return YtPick(g.url, g.audio, g.ua, g.title, h, g.qlist, dur)
    }

    /** (v2230) هل اللينك بيدّي داتا من نص الملف؟ نفس طلب المشغّل (Range مفتوح) — أول الملف ساعات بيعدّي والباقي مرفوض */
    private fun deepOk(url: String, ua: String): Boolean {
        if (url.contains(".m3u8", true)) return true
        return try {
            val clen = android.net.Uri.parse(url).getQueryParameter("clen")?.toLongOrNull() ?: 0L
            val c = java.net.URL(url).openConnection() as java.net.HttpURLConnection
            c.connectTimeout = 4000; c.readTimeout = 4000
            c.setRequestProperty("User-Agent", ua)
            c.setRequestProperty("Referer", "https://www.youtube.com/")
            c.setRequestProperty("Range", "bytes=" + (clen * 6 / 10) + "-")
            val ok = c.responseCode in 200..299 && c.inputStream.read(ByteArray(1024)) > 0
            c.disconnect()
            ok
        } catch (_: Throwable) { false }
    }

    /** (v2230) العملاء الاحتياطيين بالترتيب (أسماء AppClient في المحرك) */
    private val FALLBACKS = listOf("TV_TIZEN", "TV_SIMPLY", "WEB_EMBED", "ANDROID_REEL", "ANDROID_VR", "IOS")

    /** (v2230 — طلب علي) بعد رفض اللينك: نجرّب عميل عميل، وأول واحد لينكه يعدّي الفحص بنثبّت عليه (الفيديوهات الجاية بتفتح بيه على طول). من خيط خلفي بس. */
    @Synchronized
    fun recover(id: String, maxH: Int): Got? {
        boot()
        val failed = Cfg.str(GOOD_KEY, "").substringBefore('|')
        recovering = true
        try {
        val until = System.currentTimeMillis() + 25_000L   // (v2232) سقف لوقت التجربة
        for (name in FALLBACKS) {
            if (System.currentTimeMillis() > until) break
            if (name == failed) continue
            if (!force(name)) continue
            val g = video(id, maxH, true)
            val ok = g != null && deepOk(g.url, g.ua) && (g.audio.isNullOrEmpty() || deepOk(g.audio, g.ua))
            LogStore.add("🔀 (v2230) يوتيوب $id · عميل $name: " + (if (ok) "✅ شغال" else if (g == null) "❌ مفيش لينك (" + lastWhy + ")" else "❌ اللينك مرفوض"))
            if (ok) { Cfg.put(GOOD_KEY, name + "|" + System.currentTimeMillis()); cache.keys.removeAll { it != id }; return g }
        }
        force(null); Cfg.put(GOOD_KEY, ""); cache.remove(id)
        return null
        } finally { recovering = false }
    }

    private const val GOOD_KEY = "yt_good_client"

    /** يثبّت عميل بعينه في المحرك (null = ترتيب المحرك العادي) ويمسح كاش المحرك */
    private fun force(name: String?): Boolean = try {
        val ok = com.liskovsoft.youtubeapi.videoinfo.V2.VideoInfoService.setDebugForcedClient(name)
        (YouTubeServiceManager.instance().mediaItemService as? com.liskovsoft.youtubeapi.service.YouTubeMediaItemService)?.invalidateCache()
        ok
    } catch (t: Throwable) { LogStore.err("MtYt:force", t); false }

    /** (v2076) سيرفر الميديا رجّع 403 للرابط (غالبًا طريق TV للحساب المسجّل بيدّي رابط من غير PO token): بنبلّغ المحرك يحرق الطريق ده ويجرّب عميل تاني، ونمسح كاش الفيديو عشان الرابط الجاي يتجاب فريش */
    fun mediaForbidden(id: String) {
        try { com.liskovsoft.youtubeapi.videoinfo.V2.VideoInfoService.instance().markCurrentPlaybackRouteForbidden() } catch (_: Throwable) {}
        try { YouTubeServiceManager.instance().applyNoPlaybackFix() } catch (_: Throwable) {}
        cache.remove(id)
    }

    fun watchUrl(id: String) = "https://www.youtube.com/watch?v=$id"

    private val relRe = Regex("^(\\d+)\\s+(second|minute|hour|day|week|month|year)s?\\s+ago$", RegexOption.IGNORE_CASE)

    private fun relToArabic(seg: String): String? {
        val t = seg.trim().removePrefix("Streamed ").trim()
        if (t.startsWith("منذ") || t.startsWith("قبل")) return t
        val m = relRe.find(t) ?: return null
        val n = m.groupValues[1].toLongOrNull() ?: return null
        if (m.groupValues[2].equals("second", true)) return "الآن"
        val forms = when (m.groupValues[2].lowercase()) {
            "minute" -> arrayOf("دقيقة", "دقيقتين", "دقائق", "دقيقة")
            "hour" -> arrayOf("ساعة", "ساعتين", "ساعات", "ساعة")
            "day" -> arrayOf("يوم", "يومين", "أيام", "يومًا")
            "week" -> arrayOf("أسبوع", "أسبوعين", "أسابيع", "أسبوع")
            "month" -> arrayOf("شهر", "شهرين", "شهور", "شهرًا")
            else -> arrayOf("سنة", "سنتين", "سنين", "سنة")
        }
        val word = when {
            n == 1L -> forms[0]
            n == 2L -> forms[1]
            n in 3L..10L -> "$n ${forms[2]}"
            else -> "$n ${forms[3]}"
        }
        return "منذ $word"
    }

    /** (v1422 — بطلب علي) عدد المشاهدات من السطر التاني (قناة • مشاهدات • عمر) — كان -1 دايمًا فمكانتش بتظهر في كروت الرئيسية/الاشتراكات */
    private fun viewsSeg(parts: List<String>): Long {
        for (p in parts) {
            val s0 = p.trim().lowercase()
            if (!s0.contains("مشاهد") && !s0.contains("view")) continue
            val num = Regex("[0-9]+(?:[.,٫][0-9]+)?").find(s0)?.value?.replace('٫', '.') ?: continue
            val base = num.toDoubleOrNull() ?: continue
            val mult = when {
                s0.contains("مليار") || Regex("[0-9]\\s*b").containsMatchIn(s0) -> 1_000_000_000.0
                s0.contains("مليون") || Regex("[0-9]\\s*m").containsMatchIn(s0) -> 1_000_000.0
                s0.contains("ألف") || s0.contains("الف") || Regex("[0-9]\\s*k").containsMatchIn(s0) -> 1_000.0
                else -> 1.0
            }
            return (base * mult).toLong()
        }
        return -1L
    }

    /**
     * (v2025 — عطل علي: كبسولة العمر ناقصة في الرئيسية والاشتراكات · الكود ده بتاعنا مش بتاع MeeTube)
     * السبب: في شكل «tile» بتاع الرئيسية، التاريخ مش حقل لوحده — `Metadata` في المحرك بيرجّع
     * `getPublishedTime() = null` بنص التعليق «views and dates is combined»، وبيلزق المشاهدات والتاريخ
     * في سطر واحد بمسافة (`ServiceHelper.combineItems(" ", …)`) فبيطلع «١٣٧ ألف مشاهدة قبل ٣ أيام» كجزء واحد.
     * المطابقة القديمة كانت بتشترط إن الجزء **يبدأ** بـ«قبل/منذ» أو يطابق نمط إنجليزي كامل، فكانت بتفشل.
     * هنا بنستخرج الجزء الخاص بالعمر من جوه السطر — وبنقبل بس اللي شكله عمر فعلاً، وإلا نرجّع فاضي.
     */
    private val ageEnRe = Regex("(\\d+\\s+(?:second|minute|hour|day|week|month|year)s?\\s+ago)", RegexOption.IGNORE_CASE)
    private val ageArRe = Regex("((?:قبل|منذ)\\s+(?:[^\\d]{0,12}\\d+[^\\d]{0,14}|يومين|ساعتين|دقيقتين|شهرين|سنتين|أسبوعين))")
    private val ageArUnit = Regex("ثانية|ثواني|دقيقة|دقائق|ساعة|ساعات|يوم|أيام|أسبوع|أسابيع|شهر|شهور|سنة|سنين|ساعتين|يومين|شهرين|سنتين|أسبوعين")

    private fun ageSeg(parts: List<String>): String {
        for (p in parts.asReversed()) {
            val a = relToArabic(p)
            if (a != null) return a
            // (v2025) العمر ملزوق بالمشاهدات في نفس الجزء: نطلّعه لوحده
            ageEnRe.find(p)?.let { m -> relToArabic(m.groupValues[1])?.let { return it } }
            val ar = ageArRe.find(p)?.groupValues?.get(1)?.trim()
            if (ar != null && ageArUnit.containsMatchIn(ar)) return ar.replaceFirst("قبل", "من").replaceFirst("منذ", "من")
        }
        return ""
    }

    fun toItem(m: com.liskovsoft.mediaserviceinterfaces.data.MediaItem): NpItem? {
        val vid = m.videoId ?: return null
        if (vid.length != 11) return null
        val sub = m.secondTitle?.toString() ?: ""
        val parts = sub.split(" • ", "·", "•").map { it.trim() }.filter { it.isNotEmpty() }
        val thumb = m.cardImageUrl?.takeIf { it.isNotBlank() } ?: "https://i.ytimg.com/vi/$vid/mqdefault.jpg"
        val age = YtAge.ar(m.productionDate?.takeIf { it.isNotBlank() } ?: ageSeg(parts).takeIf { it.isNotBlank() } ?: YtAge.ageOf(m.publishedDate.coerceAtLeast(0L)))   // (v1855) العمر الإنجليزي بيتحوّل عربي من مكان واحد
        YtTitles.remember(vid, m.title ?: "")
        return NpItem(vid, m.title ?: "", parts.firstOrNull() ?: "", "", thumb, (m.durationMs / 1000L).coerceAtLeast(0L), viewsSeg(parts),
            age, 0, watchUrl(vid), m.publishedDate.coerceAtLeast(0L), channelId = m.channelId ?: "")
    }

    private fun flatten(groups: List<com.liskovsoft.mediaserviceinterfaces.data.MediaGroup>?): List<NpItem> {
        val out = ArrayList<NpItem>()
        for (g in groups ?: emptyList()) for (m in g.mediaItems ?: emptyList()) toItem(m)?.let { out.add(it) }
        return out.distinctBy { it.id }
    }

    /** (v1106) نفس flatten للاستخدام من برّه (YtMtFeed: مشي الرئيسية صفحة صفحة) */
    fun flattenGroups(groups: List<com.liskovsoft.mediaserviceinterfaces.data.MediaGroup>?): List<NpItem> = flatten(groups)

    /** بحث فيديوهات (من محرك MeeTube) — من خيط خلفي */
    fun search(q: String): List<NpItem> {
        if (q.isBlank()) return emptyList()
        return try { boot(); flatten(YouTubeServiceManager.instance().contentService.getSearch(q)) }
        catch (e: Throwable) { LogStore.err("MtYt:search", e); emptyList() }
    }

    /**
     * (v1900) بحث مختلط: يوتيوب بيرجّع فيديوهات + قنوات + قوايم لنفس الكلمة،
     * و`search` القديم كان بيرمي كل حاجة مش فيديو (toItem بيرجّع null لو مفيش videoId).
     * دي بتحافظ على الكل، وعلم `isChannel` هو اللي بيفرّقهم في العرض.
     */
    fun searchMixed(q: String): List<NpItem> {
        if (q.isBlank()) return emptyList()
        val groups = try { boot(); YouTubeServiceManager.instance().contentService.getSearch(q) } catch (e: Throwable) { LogStore.err("MtYt:searchMixed", e); return emptyList() }
        val out = ArrayList<NpItem>()
        for (g in groups ?: emptyList()) for (m in g.mediaItems ?: emptyList()) {
            val t = try { m.type } catch (_: Throwable) { -1 }
            if (t == 2) {   // MediaItem.TYPE_CHANNEL
                val cid = try { m.channelId } catch (_: Throwable) { null }
                val title = try { m.title } catch (_: Throwable) { null } ?: continue
                val sub = try { m.secondTitle?.toString() } catch (_: Throwable) { null } ?: ""
                val thumb = try { m.cardImageUrl } catch (_: Throwable) { null } ?: ""
                out.add(
                    NpItem(
                        id = cid ?: title, title = title, channel = sub, channelUrl = "",
                        thumb = thumb, dur = 0L, count = 0L, age = "", kind = 2,
                        url = if (cid != null) "https://www.youtube.com/channel/$cid" else "",
                        channelId = cid ?: "", isChannel = true
                    )
                )
            } else if (t == 3) {   // MediaItem.TYPE_PLAYLIST
                val pid = try { m.playlistId } catch (_: Throwable) { null }
                val title = try { m.title } catch (_: Throwable) { null } ?: continue
                val sub = try { m.secondTitle?.toString() } catch (_: Throwable) { null } ?: ""
                val thumb = try { m.cardImageUrl } catch (_: Throwable) { null } ?: ""
                out.add(
                    NpItem(
                        id = pid ?: title, title = title, channel = sub, channelUrl = "",
                        thumb = thumb, dur = 0L, count = 0L, age = "", kind = 3,
                        url = if (pid != null) "https://www.youtube.com/playlist?list=$pid" else "",
                        isPlaylist = true
                    )
                )
            } else {
                toItem(m)?.let { out.add(it) }
            }
        }
        return out.distinctBy { it.id }
    }

    /** (v929) حساب MeeTube مسجّل دخول؟ */
    fun signedIn(): Boolean = try { boot(); YouTubeServiceManager.instance().signInService.isSigned() } catch (e: Throwable) { LogStore.err("MtYt:signed", e); false }

    /** (v1291) بيانات حساب يوتيوب المسجّل من كاش المحرك (مفيش شبكة) — لصفحة «أنت» */
    fun accountName(): String = try { boot(); YouTubeServiceManager.instance().signInService.selectedAccount?.name ?: "" } catch (_: Throwable) { "" }
    fun accountEmail(): String = try { boot(); YouTubeServiceManager.instance().signInService.selectedAccount?.email ?: "" } catch (_: Throwable) { "" }
    fun accountAvatar(): String = try { boot(); YouTubeServiceManager.instance().signInService.selectedAccount?.avatarImageUrl ?: "" } catch (_: Throwable) { "" }

    /** (v929) أحدث فيديوهات الاشتراكات (صفحة الاشتراكات في MeeTube) — من خيط خلفي */
    fun subscriptions(): List<NpItem> =
        try { boot(); flatten(listOfNotNull(YouTubeServiceManager.instance().contentService.getSubscriptions())) }
        catch (e: Throwable) { LogStore.err("MtYt:subs", e); emptyList() }

    /** (v929) فيديوهات الصفحة الرئيسية في MeeTube — من خيط خلفي */
    fun homeFeed(): List<NpItem> =
        try { boot(); flatten(YouTubeServiceManager.instance().contentService.getHome()) }
        catch (e: Throwable) { LogStore.err("MtYt:home", e); emptyList() }

    /** المقترحات بعد الفيديو (من محرك MeeTube) — من خيط خلفي */
    fun related(id: String): List<NpItem> {
        return try { flatten(service().getMetadata(id)?.suggestions).filter { it.id != id } }
        catch (e: Throwable) { LogStore.err("MtYt:related", e); emptyList() }
    }

    // ───────── (v1104 Y3) الرئيسية والاشتراكات بتحميل مفتوح (continueGroup) ─────────
    /** صفحة فيديوهات + المجموعة اللي منها نكمّل (null = خلصت). */
    class Feed(val items: List<NpItem>, val next: com.liskovsoft.mediaserviceinterfaces.data.MediaGroup?)

    private fun feedOf(g: com.liskovsoft.mediaserviceinterfaces.data.MediaGroup?): Feed {
        if (g == null) return Feed(emptyList(), null)
        val items = flatten(listOf(g))
        return Feed(items, if (g.nextPageKey != null) g else null)
    }

    /** أول صفحة اشتراكات (الأحدث أولًا) — من خيط خلفي */
    fun subsFirst(): Feed =
        try { boot(); val f = feedOf(YouTubeServiceManager.instance().contentService.getSubscriptions()); Feed(newestFirst(f.items), f.next) }
        catch (e: Throwable) { LogStore.err("MtYt:subsFirst", e); Feed(emptyList(), null) }

    /** أول صفحة رئيسية: كل الصفوف مدموجة، والتكملة من أول صف ليه صفحة تانية — من خيط خلفي */
    fun homeFirst(): Feed =
        try {
            boot()
            val groups = YouTubeServiceManager.instance().contentService.getHome() ?: emptyList()
            val items = flatten(groups)
            val next = groups.firstOrNull { it != null && it.nextPageKey != null && !it.mediaItems.isNullOrEmpty() }
            Feed(items, next)
        } catch (e: Throwable) { LogStore.err("MtYt:homeFirst", e); Feed(emptyList(), null) }

    /** الصفحة اللي بعد المجموعة دي */
    fun more(g: com.liskovsoft.mediaserviceinterfaces.data.MediaGroup): Feed =
        try { boot(); feedOf(YouTubeServiceManager.instance().contentService.continueGroup(g)) }
        catch (e: Throwable) { LogStore.err("MtYt:more", e); Feed(emptyList(), null) }

    /** ترتيب بالأحدث لو أغلب العناصر ليها وقت نشر (غير كده بنسيب ترتيب يوتيوب زي ما هو) */
    fun newestFirst(l: List<NpItem>): List<NpItem> {
        if (l.size < 2) return l
        val withTs = l.count { it.ts > 0L }
        return if (withTs * 10 >= l.size * 7) l.sortedByDescending { it.ts } else l
    }
}
