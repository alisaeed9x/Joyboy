package com.tttt.subtitler

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Dialog
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.widget.FrameLayout
import android.media.MediaMetadataRetriever
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import org.json.JSONObject
import org.json.JSONTokener
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/** فيديو اتلقط من لينك في الكليبورد. playUrl فاضي = مفيش رابط مباشر لسه (يوتيوب أو صفحة): الشغل بيتم بشاشة الصيد */
class ClipVideo(val url: String, val title: String, val thumb: Bitmap?, val playUrl: String, val kind: String, val ref: String = "", val ua: String = "")

/** فحص لينكات الكليبورد في الخلفية أول ما البرنامج يتفتح، وتحديد اللي فيه فيديو (من غير UI) */
object ClipWatch {
    private val URL_RX = Regex("https?://[^\\s<>\"']+")
    private const val UA = "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
    @Volatile var busy = false

    fun extract(t: String): List<String> =
        URL_RX.findAll(t).map { it.value.trimEnd('.', ',', ')', ']', '}', '!', '؟', '،', ';') }.filter { it.length > 10 }.distinct().take(5).toList()

    /** (v2046) صورة مصغّرة سريعة للينك يوتيوب من i.ytimg.com — من غير أي مكتبة جديدة، وبتلحق الـ٥ ثواني */
    private val YT_ID = Regex("(?:[?&]v=|youtu\\.be/|/shorts/|/embed/|/live/)([A-Za-z0-9_-]{11})")
    fun thumbFast(u: String): Bitmap? = try {
        val id = YT_ID.find(u)?.groupValues?.get(1)
        if (id.isNullOrEmpty()) null else bitmap("https://i.ytimg.com/vi/" + id + "/hqdefault.jpg")
    } catch (_: Throwable) { null }

    fun markSeen(ctx: Context, text: String) { try { ctx.getSharedPreferences("p", 0).edit().putString("clip_seen", text.trim()).apply() } catch (_: Throwable) {} }
    fun isSeen(ctx: Context, text: String) = try { ctx.getSharedPreferences("p", 0).getString("clip_seen", "") == text.trim() } catch (_: Throwable) { false }

    private fun decodeEnt(s: String) = s.replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'").replace("&#x27;", "'").replace("&lt;", "<").replace("&gt;", ">")
    private fun attr(tag: String, name: String): String? {
        val m = Regex("\\b" + name + "\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)')", RegexOption.IGNORE_CASE).find(tag) ?: return null
        return decodeEnt(m.groupValues[1].ifEmpty { m.groupValues[2] })
    }
    private fun abs(base: String, x: String): String? = try { URL(URL(base), x).toString() } catch (_: Throwable) { null }

    private class Http(val ctype: String, val body: ByteArray?, val finalUrl: String)
    private fun http(u: String, maxBytes: Int, ref: String = ""): Http? = try {
        val c = URL(u).openConnection() as HttpURLConnection
        c.connectTimeout = 7000; c.readTimeout = 8000; c.instanceFollowRedirects = true
        c.setRequestProperty("User-Agent", UA); c.setRequestProperty("Accept-Language", "ar,en;q=0.8")
        if (ref.isNotEmpty()) c.setRequestProperty("Referer", ref)   // (v851) المشغّلات الخارجية بترفض من غير Referer
        c.connect()
        val ct = (c.contentType ?: "").lowercase(); val fin = c.url.toString()
        if (ct.startsWith("video/") || ct.contains("mpegurl")) { c.disconnect(); Http(ct, null, fin) }
        else {
            val out = java.io.ByteArrayOutputStream(); val buf = ByteArray(16384)
            c.inputStream.use { ins -> while (out.size() < maxBytes) { val n = ins.read(buf); if (n < 0) break; out.write(buf, 0, n) } }
            c.disconnect(); Http(ct, out.toByteArray(), fin)
        }
    } catch (_: Throwable) { null }

    private fun bitmap(u: String?): Bitmap? {
        if (u.isNullOrEmpty()) return null
        val h = http(u, 2_000_000) ?: return null
        val b = h.body ?: return null
        return try {
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }; BitmapFactory.decodeByteArray(b, 0, b.size, o)
            var s = 1; while (o.outWidth / (s * 2) >= 640) s *= 2
            BitmapFactory.decodeByteArray(b, 0, b.size, BitmapFactory.Options().apply { inSampleSize = s })
        } catch (_: Throwable) { null }
    }
    /** لقطة من أول ثانية في ملف فيديو مباشر (بمهلة، عشان ما تعلّقش الفحص) */
    private fun frame(u: String): Bitmap? {
        if (Sniff.kindOf(u) == "HLS") return null
        var r: Bitmap? = null
        val t = Thread {
            try { val m = MediaMetadataRetriever(); m.setDataSource(u, HashMap<String, String>()); r = m.getFrameAtTime(1_000_000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC); m.release() } catch (_: Throwable) {}
        }.apply { isDaemon = true }
        t.start(); t.join(9000)
        return r
    }
    private fun niceName(u: String) = try { java.net.URLDecoder.decode(Sniff.nameOf(u), "UTF-8") } catch (_: Throwable) { Sniff.nameOf(u) }

    /** يشتغل على thread خلفي. بيرجّع null لو اللينك مفيهوش فيديو */
    fun resolve(act: Context, u: String, ref: String = ""): ClipVideo? {
        if (Sniff.isDirect(u)) return ClipVideo(u, niceName(u), frame(u), u, Sniff.kindOf(u))
        YtExtract.videoId(u)?.let { id ->
            val h = http("https://www.youtube.com/oembed?format=json&url=" + java.net.URLEncoder.encode("https://www.youtube.com/watch?v=$id", "UTF-8"), 100_000)
            val j = try { JSONObject(String(h?.body ?: return null)) } catch (_: Throwable) { return null }   // خاص/محذوف/مش فيديو
            return ClipVideo(u, j.optString("title").ifEmpty { "فيديو يوتيوب" }, bitmap(j.optString("thumbnail_url").ifEmpty { "https://i.ytimg.com/vi/$id/hqdefault.jpg" }), "", "YT")
        }
        val h = http(u, 400_000, ref) ?: return deep(act, u, ref)   // (v851) رفض/خطأ: جرّب الصيّاد + المتصفح المخفي بـReferer
        if (h.body == null) return ClipVideo(u, niceName(h.finalUrl), null, h.finalUrl, Sniff.kindOf(h.finalUrl))   // الرابط نفسه بيرجّع فيديو من غير امتداد
        val html = String(h.body, Charsets.UTF_8)
        val metas = Regex("<meta\\s[^>]*>", RegexOption.IGNORE_CASE).findAll(html).map { it.value }.toList()
        fun meta(vararg names: String): String? { for (m in metas) { val k = (attr(m, "property") ?: attr(m, "name") ?: "").lowercase(); if (k in names) attr(m, "content")?.takeIf { it.isNotBlank() }?.let { return it } }; return null }
        val title = meta("og:title", "twitter:title") ?: Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)).find(html)?.groupValues?.get(1)?.let { decodeEnt(it).trim() } ?: ""
        val img = meta("og:image", "og:image:url", "twitter:image")?.let { abs(h.finalUrl, it) }
        val cands = ArrayList<String>()
        for (n in listOf("og:video", "og:video:url", "og:video:secure_url", "twitter:player:stream")) meta(n)?.let { cands.add(it) }
        Regex("<(?:video|source)\\s[^>]*>", RegexOption.IGNORE_CASE).findAll(html).forEach { m -> attr(m.value, "src")?.let { cands.add(it) } }
        Regex("https?:\\\\?/\\\\?/[^\"'\\s<>]+?\\.(?:mp4|m3u8|webm)[^\"'\\s<>]*", RegexOption.IGNORE_CASE).findAll(html).take(8).forEach { cands.add(it.value.replace("\\/", "/").replace("\\u0026", "&")) }
        val direct = cands.mapNotNull { abs(h.finalUrl, decodeEnt(it)) }.firstNotNullOfOrNull { Sniff.accept(it) }
        val hasVid = direct != null || meta("og:video", "og:video:url", "og:video:secure_url", "twitter:player") != null || (meta("og:type") ?: "").startsWith("video")
        if (hasVid) return ClipVideo(u, title.ifEmpty { Sniff.nameOf(u) }, bitmap(img) ?: (direct?.let { frame(it) }), direct ?: "", if (direct != null) Sniff.kindOf(direct) else "WEB", if (direct != null) h.finalUrl else "", UA)
        return deep(act, u, ref)   // مفيش دليل ثابت في الـ HTML: نفحص الجافا + المشغّلات الخارجية، وبعدين متصفح مخفي
    }

    /** (v851) الجافا بتاعت الصفحة + المشغّلات الخارجية (HTTP، سريع) ← لو مفيش: متصفح مخفي بيضغط تشغيل ويستنى أي طلب فيديو */
    private fun deep(act: Context, u: String, ref: String): ClipVideo? {
        try {
            val r = StreamHunt.hunt(u, UA, startRef = ref)
            r.hits.firstOrNull()?.let { x -> return ClipVideo(u, niceName(x.url), null, x.url, Sniff.kindOf(x.url), x.ref, UA) }
        } catch (_: Throwable) {}
        return probe(act, u, ref)
    }

    /** متصفح مخفي: بيحمّل الصفحة ويستنى أي طلب فيديو (بيشتغل مع المواقع اللي بتشغّل الفيديو أوتوماتيك) */
    @SuppressLint("SetJavaScriptEnabled")
    private fun probe(act: Context, u: String, ref: String = ""): ClipVideo? {
        val onData = DataMeter.isCell(act)
        val latch = CountDownLatch(1); val found = AtomicReference<String?>(null); val info = AtomicReference("")
        val wref = AtomicReference<WebView?>(null); val ua = AtomicReference(UA)
        val kindRef = AtomicReference<String?>(null); val frameRef = AtomicReference<String?>(null)   // (v977) نوع/إطار اللقطة لو جت من صيّاد الجافا
        val hh = Handler(Looper.getMainLooper())
        hh.post {
            try {
                val wv = WebView(act); wref.set(wv); WebMute.register(wv); WebMute.mute(wv)
                VidHook.install(wv) { hu, hk, hf, _ -> Sniff.acceptHooked(hu)?.let { a -> if (found.compareAndSet(null, a)) { kindRef.set(when (hk) { "hls" -> "HLS"; "dash" -> "DASH"; else -> Sniff.kindOf(a) }); frameRef.set(hf.takeIf { it.startsWith("http", true) }); hh.post { grab(wv, info) } }; hh.postDelayed({ latch.countDown() }, 700) } }   // (v977)
                wv.settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    mediaPlaybackRequiresUserGesture = onData
                    mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                    blockNetworkImage = onData
                }
                ua.set(wv.settings.userAgentString ?: UA)
                wv.webViewClient = object : WebViewClient() {
                    override fun onRenderProcessGone(v: WebView, d: android.webkit.RenderProcessGoneDetail): Boolean = true   // (v1049)
                    override fun shouldInterceptRequest(v: WebView, r: WebResourceRequest): WebResourceResponse? {
                        val x = r.url.toString()
                        WebMute.mute(v)
                        Sniff.accept(x)?.let { a -> if (found.compareAndSet(null, a)) hh.post { grab(wv, info); } ; hh.postDelayed({ latch.countDown() }, 700) }
                        if (AdBlock.blocked(x)) return WebResourceResponse("text/plain", "utf-8", java.io.ByteArrayInputStream(ByteArray(0)))
                        return null
                    }
                    override fun onPageStarted(v: WebView, url: String?, f: android.graphics.Bitmap?) { WebMute.mute(v) }
                    override fun onPageFinished(v: WebView, url: String?) {
                        WebMute.mute(v); grab(v, info)
                        // (v981) على الداتا: مفيش تشغيل تلقائي — DOM + VidHook بس
                        if (!onData) {
                            for (d in longArrayOf(500L, 2200L, 4500L)) hh.postDelayed({ try { v.evaluateJavascript(PageScan.PLAY_JS, null) } catch (_: Throwable) {} }, d)   // (v851) مشغّلات محتاجة دوسة تشغيل
                        }
                    }
                }
                hh.postDelayed({ latch.countDown() }, if (onData) 4000L else 10000L)
                if (ref.isNotEmpty()) wv.loadUrl(u, mapOf("Referer" to ref)) else wv.loadUrl(u)
            } catch (_: Throwable) { latch.countDown() }
        }
        latch.await(if (onData) 4L else 11L, TimeUnit.SECONDS)
        val f = found.get()
        val j = try { JSONObject(info.get()) } catch (_: Throwable) { JSONObject() }
        hh.post { try { wref.get()?.stopLoading(); wref.get()?.destroy() } catch (_: Throwable) {} }
        if (f == null) return null
        val img = j.optString("i").takeIf { it.startsWith("http") }
        return ClipVideo(u, j.optString("t").ifEmpty { Sniff.nameOf(u) }, bitmap(img) ?: (if (kindRef.get() == "HLS" || kindRef.get() == "DASH") null else frame(f)), f, kindRef.get() ?: Sniff.kindOf(f), frameRef.get() ?: u, ua.get())
    }
    private fun grab(v: WebView, info: AtomicReference<String>) {
        try {
            v.evaluateJavascript("(function(){var m=document.querySelector('meta[property=\"og:image\"]');var t=document.querySelector('meta[property=\"og:title\"]');return JSON.stringify({t:(t&&t.content)||document.title||'',i:(m&&m.content)||''})})()") { r ->
                try { (JSONTokener(r ?: "").nextValue() as? String)?.let { if (it.isNotEmpty()) info.set(it) } } catch (_: Throwable) {}
            }
        } catch (_: Throwable) {}
    }
}

/**
 * (v358) دايرة اللينك العايمة — بديل إشعار «تم التقاط لينك» اللي كان بيظهر فوق.
 * زي دايرة مشغّل الموسيقى: حلقة زجاجية، في نصها صورة الفيديو (أو 🔗 لحد ما تتحمّل)، ونقطة صغيرة بتلف حوالين الحلقة
 * وقوس بيقصر مع الوقت. لما المهلة تخلص بتختفي لوحدها. لمسة = روح للفيديو، ضغطة طويلة = اللينك اللي بعده (أو إخفاء).
 */
class ClipOrb(ctx: Context) : View(ctx) {
    var accent: Int = Themes.current().primary
    var count = 1
    var showCount = false   // (v852) يرسم الرقم حتى لو 1 (دايرة المتصفح: «1» فيديو واحد، «2» فيديوهين)
    var countColor = 0xFFE53935.toInt()   // (v1291) لون دايرة الرقم — المتصفح بيخلّيها زرقا لما يلقط فيديو
    var found = false
        set(v) { if (field != v) { field = v; invalidate() } }
    /** (v716) علامة مخصّصة في النص (المتصفح: 🔍 وهو بيدوّر) */
    var glyph: String? = null
        set(v) { if (field != v) { field = v; invalidate() } }
    /** (v838) عدّاد الملفات/البرامج الحقيقية (📦) وروابط الرفع الحقيقية (🔗) اللي اتلقطت أوتوماتيك في المتصفح */
    var files = 0
        set(v) { if (field != v) { field = v; invalidate() } }
    var links = 0
        set(v) { if (field != v) { field = v; invalidate() } }
    var thumb: Bitmap? = null
        set(v) { field = v; shader = null; invalidate() }
    /** 0 → 1 مع الوقت؛ القوس بيتحسب منه */
    var elapsed = 0f
        set(v) { field = v.coerceIn(0f, 1f) }
    /** (v1584) النقطة اللي بتلف = «لسه بيفحص». أول ما الفحص يخلص بتقف والحلقة تثبت (كانت بتفضل «ترعش» لحد ما تتداس) */
    var spinning = true
        set(v) { if (field != v) { field = v; if (!v) { running = false; removeCallbacks(tick) }; invalidate() } }
    private var shader: BitmapShader? = null
    private val d = resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val box = RectF()
    private val mx = Matrix()
    private val t0 = System.nanoTime()
    private var running = false
    private val tick = object : Runnable { override fun run() { invalidate(); if (running && isAttachedToWindow && isShown) postOnAnimation(this) else running = false } }
    override fun onAttachedToWindow() { super.onAttachedToWindow(); if (!running) { running = true; postOnAnimation(tick) } }
    /** (v716) الدايرة في المتصفح بتتخفي وتظهر: الأنيميشن بيقف وهي مخفية وبيرجع لما تظهر */
    override fun onVisibilityChanged(changedView: View, visibility: Int) { super.onVisibilityChanged(changedView, visibility); if (visibility == View.VISIBLE && isAttachedToWindow && !running) { running = true; postOnAnimation(tick) } }
    override fun onDetachedFromWindow() { running = false; removeCallbacks(tick); super.onDetachedFromWindow() }

    override fun onDraw(c: Canvas) {
        val cx = width / 2f; val cy = height / 2f
        // (v975) الحلقة + النقطة اللي بتلف كانت بتتقص من حدود الـView (مربع جوه دايرة جوه مربع): نصف القطر بقى بيسيب مكان للنقطة (1dp + نص قطرها 6.5dp)
        val rc = minOf(width, height) * 0.46f   // مرساة العلامات الصغيرة (📦 🔗 العدّاد 🎬) زي الأول
        val ro = (minOf(width, height) / 2f - 8.5f * d).coerceAtLeast(minOf(width, height) * 0.30f)
        val ra = ro * 0.70f; val rt = ro * 0.86f
        val col = if (found) 0xFF34C759.toInt() else accent
        // زجاج
        p.reset(); p.isAntiAlias = true; p.style = Paint.Style.FILL; p.color = 0x66101418
        c.drawCircle(cx, cy, ro, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.5f * d; p.color = 0x99FFFFFF.toInt()
        c.drawCircle(cx, cy, ro, p)
        // غلاف/صورة في النص
        val b = thumb
        if (b != null && !b.isRecycled) {
            val sh = shader ?: BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).also { shader = it }
            val sc = maxOf(2 * ra / b.width, 2 * ra / b.height)
            mx.reset(); mx.setScale(sc, sc); mx.postTranslate(cx - b.width * sc / 2f, cy - b.height * sc / 2f); sh.setLocalMatrix(mx)
            p.reset(); p.isAntiAlias = true; p.shader = sh; c.drawCircle(cx, cy, ra, p); p.shader = null
        } else {
            p.reset(); p.isAntiAlias = true; p.style = Paint.Style.FILL; p.color = (col and 0x00FFFFFF) or 0x55000000
            c.drawCircle(cx, cy, ra, p)
            p.color = Color.WHITE; p.textAlign = Paint.Align.CENTER; p.textSize = ra * 1.0f
            c.drawText(glyph ?: (if (found) "🎬" else "🔗"), cx, cy + ra * 0.34f, p)
        }
        // مسار رفيع + قوس الوقت المتبقي
        box.set(cx - rt, cy - rt, cx + rt, cy + rt)
        p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE; p.strokeWidth = 2.2f * d; p.color = 0x33FFFFFF
        c.drawOval(box, p)
        p.color = col; p.strokeCap = Paint.Cap.ROUND
        c.drawArc(box, -90f, 360f * (1f - elapsed), false, p)
        // النقطة الصغيرة اللي بتلف حوالين الحلقة (بتقف لما الفحص يخلص)
        if (spinning) {
            val ang = Math.toRadians(((System.nanoTime() - t0) / 1e9 * 220.0) % 360.0 - 90.0)
            val ox = cx + (ro + 1f * d) * Math.cos(ang).toFloat(); val oy = cy + (ro + 1f * d) * Math.sin(ang).toFloat()
            p.reset(); p.isAntiAlias = true; p.style = Paint.Style.FILL; p.color = (col and 0x00FFFFFF) or 0x55000000
            c.drawCircle(ox, oy, 6.5f * d, p)
            p.color = col; c.drawCircle(ox, oy, 4f * d, p)
            p.color = Color.WHITE; c.drawCircle(ox, oy, 1.6f * d, p)
        }
        // (v708) لقى فيديو والصورة ظاهرة: علامة 🎬 صغيرة تحت الشمال
        if (found && b != null && !b.isRecycled) {
            val bx = cx - rc * 0.68f; val by = cy + rc * 0.68f
            p.reset(); p.isAntiAlias = true; p.style = Paint.Style.FILL; p.color = 0xFF34C759.toInt(); c.drawCircle(bx, by, 9f * d, p)
            p.color = Color.WHITE; p.textAlign = Paint.Align.CENTER; p.textSize = 10f * d
            c.drawText("🎬", bx, by + 3.6f * d, p)
        }
        // عدّاد لو فيه أكتر من لينك
        if (count > 1 || showCount) {
            val bx = cx + rc * 0.72f; val by = cy - rc * 0.72f
            p.reset(); p.isAntiAlias = true; p.style = Paint.Style.FILL; p.color = countColor; c.drawCircle(bx, by, 8f * d, p)
            p.color = Color.WHITE; p.textAlign = Paint.Align.CENTER; p.textSize = 10f * d; p.typeface = android.graphics.Typeface.DEFAULT_BOLD
            c.drawText(count.toString(), bx, by + 3.6f * d, p)
        }
        // (v838) 📦 ملفات/برامج (فوق الشمال) · 🔗 روابط رفع (تحت اليمين)
        fun chip(txt: String, fill: Int, ax: Float, ay: Float) {
            p.reset(); p.isAntiAlias = true; p.textSize = 9.5f * d; p.typeface = android.graphics.Typeface.DEFAULT_BOLD; p.textAlign = Paint.Align.CENTER
            val w = p.measureText(txt) + 9f * d; val hg = 15f * d
            val l = (ax - w / 2f).coerceIn(0f, (width - w).coerceAtLeast(0f)); val tp = (ay - hg / 2f).coerceIn(0f, (height - hg).coerceAtLeast(0f))
            box.set(l, tp, l + w, tp + hg)
            p.style = Paint.Style.FILL; p.color = fill; c.drawRoundRect(box, hg / 2f, hg / 2f, p)
            p.style = Paint.Style.STROKE; p.strokeWidth = 1f * d; p.color = 0x99FFFFFF.toInt(); c.drawRoundRect(box, hg / 2f, hg / 2f, p)
            p.style = Paint.Style.FILL; p.color = Color.WHITE; c.drawText(txt, l + w / 2f, tp + hg / 2f + 3.4f * d, p)
        }
        if (files > 0) chip("📦" + (if (files > 9) "9+" else files.toString()), 0xFF8B6B50.toInt(), cx - rc * 0.78f, cy - rc * 0.78f)
        if (links > 0) chip("🔗" + (if (links > 9) "9+" else links.toString()), 0xFFEF6C00.toInt(), cx + rc * 0.78f, cy + rc * 0.78f)
    }
}

/** (v708) دايرة زرار ملوّنة بعلامة في نصها — بتظهر تحت دايرة اللينك لما يتلقط فيديو */
class ClipDot(ctx: Context, private val glyph: String, private val fill: Int, private val glyphColor: Int = Color.WHITE) : View(ctx) {
    private val d = resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(c: Canvas) {
        val cx = width / 2f; val cy = height / 2f; val r = minOf(width, height) / 2f - 2f * d
        p.reset(); p.isAntiAlias = true; p.style = Paint.Style.FILL; p.color = fill
        c.drawCircle(cx, cy, r, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.5f * d; p.color = 0x99FFFFFF.toInt()
        c.drawCircle(cx, cy, r, p)
        p.reset(); p.isAntiAlias = true; p.style = Paint.Style.FILL; p.color = glyphColor; p.textAlign = Paint.Align.CENTER
        p.textSize = r * 0.95f; p.typeface = android.graphics.Typeface.DEFAULT_BOLD
        c.drawText(glyph, cx, cy + r * 0.33f, p)
    }
}


/**
 * أول ما البرنامج يفتح (أو يرجع له الفوكس): لو في الكليبورد لينك جديد، بتظهر دايرة عايمة صغيرة (ClipOrb) بدل الإشعار اللي فوق.
 * الفحص بيشتغل في الخلفية بالتوازي: أول ما الصورة تجهز بتظهر جوه الدايرة. المهلة 10 ثواني وبعدها تختفي لوحدها.
 * لمسة على الدايرة: فيديو مباشر يشتغل على طول، لينك يوتيوب بيفتح عن طريق يوتيوب، وغير كده بتفتح شاشة الصيد في المتصفح.
 * ضغطة طويلة: اللينك اللي بعده (لو فيه أكتر من واحد) أو إخفاء. مفيش بوب-أب ولا توست.
 */
fun Activity.checkClipboard(onPlay: (ClipVideo) -> Unit, onAct: (String, ClipVideo) -> Unit = { _, _ -> }) {
    if (ClipWatch.busy) return
    val text = try { (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).primaryClip?.getItemAt(0)?.coerceToText(this)?.toString() ?: "" } catch (_: Throwable) { "" }
    if (text.isBlank() || ClipWatch.isSeen(this, text)) return
    ClipWatch.markSeen(this, text)   // مرة واحدة لكل نسخة: ما يسألش تاني على نفس اللينك
    val links = ClipWatch.extract(text)
    if (links.isEmpty()) return
    if (Design.isNeo() && LinkHub.overlayOk(this)) {   // نيو: نفس دايرة «فوق التطبيقات»
        LinkHub.show(applicationContext, applicationContext.getSystemService(Context.WINDOW_SERVICE) as android.view.WindowManager, ClipOverlay.overlayType(), links, false)
        return
    }
    val root = findViewById<FrameLayout>(android.R.id.content) ?: return
    ClipWatch.busy = true
    val results = HashMap<String, ClipVideo?>()
    val doneSet = HashSet<String>()
    Thread {
        for (u in links) {
            val r = try { ClipWatch.resolve(this, u) } catch (_: Throwable) { null }
            synchronized(results) { results[u] = r; doneSet.add(u) }
        }
    }.apply { isDaemon = true }.start()

    val d = resources.displayMetrics.density
    val size = (64 * d).toInt()
    val sizeX = (72 * d).toInt()
    val main = Handler(Looper.getMainLooper())
    val life = 5_000L   // (v2046 — طلب علي) الدايرة بتعيش ٥ ثواني، والساعة دي هي اللي بتقفلها — مفيش مؤقّت تاني
    val orb = ClipOrb(this).apply { count = links.size }
    // (v2046 — شكل A) الدواير حوالين الدايرة (٣ شمال و٢ يمين) مش تحتها: العمود بقى صف أفقي، والصف كله بيتزحزح شمال عند الفتح
    val leftCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_VERTICAL; visibility = View.GONE }
    val rightCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_VERTICAL; visibility = View.GONE }
    val col = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = View.LAYOUT_DIRECTION_LTR; gravity = Gravity.CENTER_VERTICAL; elevation = 10 * d; alpha = 0f }
    col.addView(leftCol, LinearLayout.LayoutParams(-2, -2))
    col.addView(orb, LinearLayout.LayoutParams(size, size).apply { marginStart = (6 * d).toInt(); marginEnd = (6 * d).toInt() })
    col.addView(rightCol, LinearLayout.LayoutParams(-2, -2))
    root.addView(col, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.RIGHT).apply { rightMargin = (10 * d).toInt() })
    root.post {
        col.translationY = (root.height * 0.58f).coerceAtLeast(0f)
        col.scaleX = 0.4f; col.scaleY = 0.4f; col.pivotX = col.width.toFloat(); col.pivotY = 0f
        col.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(220).start()
    }
    var idx = 0; var t0 = System.currentTimeMillis(); var closed = false; var revealed = false
    var deadline = t0 + life
    lateinit var ticker: Runnable
    fun close() {
        if (closed) return; closed = true
        orb.spinning = false   // (v2034) الحركة تقف مع الإغلاق
        main.removeCallbacks(ticker); ClipWatch.busy = false
        col.animate().alpha(0f).scaleX(0.3f).scaleY(0.3f).setDuration(200).withEndAction { try { root.removeView(col) } catch (_: Throwable) {} }.start()
        main.postDelayed({ try { root.removeView(col) } catch (_: Throwable) {} }, 400L)   // (v1584) ضمان: لو أنيميشن الإخفاء اتلغى (سباق مع lift) الدايرة تتشال برضه — removeView على مش موجودة no-op
    }
    fun lift() {   // (v2046) الصف بيتزحزح ٥٦dp شمال وهو مفتوح (الدواير حوالين الدايرة) وبيرجع مكانه وهو مقفول — أنيميشن واحد للاتنين
        col.post {
            val y = minOf(root.height * 0.58f, root.height - col.height - 96 * d).coerceAtLeast(24 * d)
            col.animate().translationX(if (revealed) -(56 * d) else 0f).translationY(y).setDuration(220).start()
        }
    }
    val bs = (46 * d).toInt()
    /** (v2046) الدواير بقيت دواير بس (٤٦dp) من غير ليبل جنبها — الاسم بيظهر بالضغط المطوّل */
    fun addDot(label: String, glyph: String, fill: Int, gc: Int, act: String, into: LinearLayout) {
        val dot = ClipDot(this, glyph, fill, gc).apply { alpha = 0f; contentDescription = label }
        dot.setOnClickListener {
            val u = links.getOrNull(idx) ?: run { close(); return@setOnClickListener }
            val r = synchronized(results) { results[u] }
            close()
            if (act != "cancel" && u != null) onAct(act, r ?: ClipVideo(u, "", null, "", "WEB"))
        }
        dot.setOnLongClickListener { try { Notice.show(this, label, 1300L) } catch (_: Throwable) {}; true }
        into.addView(dot, LinearLayout.LayoutParams(bs, bs).apply { topMargin = (5 * d).toInt(); bottomMargin = (5 * d).toInt() })
    }
    addDot("مشاهدة ع التلفزيون", "📺", 0xFFE53935.toInt(), Color.WHITE, "tv", leftCol)
    addDot("تحميل", "⬇", 0xFF8B6B50.toInt(), Color.WHITE, "dl", leftCol)
    addDot("مشاهدة وترجمة", "🌐", 0xFF34C759.toInt(), Color.WHITE, "tr", leftCol)
    addDot("مشاهدة بس", "▶", 0xFFFFC107.toInt(), 0xFF202020.toInt(), "watch", rightCol)
    addDot("إلغاء", "✕", 0xFF757575.toInt(), Color.WHITE, "cancel", rightCol)
    /** (v2046 — شكل A) الفتح: الدواير تطلع حوالين الدايرة (٣ شمال · ٢ يمين)، الدايرة تكبر ٦٤←٧٢، والصف كله يزحزح ٥٦dp شمال */
    fun reveal() {
        if (revealed) return; revealed = true
        t0 = System.currentTimeMillis(); deadline = t0 + life   // نافذة ٥ ثواني جديدة من لحظة الفتح — نفس الساعة الوحيدة
        leftCol.visibility = View.VISIBLE; rightCol.visibility = View.VISIBLE
        var n = 0
        for (c in listOf(leftCol, rightCol)) for (i in 0 until c.childCount) {
            val v = c.getChildAt(i); v.translationX = (8 * d) * (if (c === leftCol) -1 else 1)
            v.animate().alpha(1f).translationX(0f).setStartDelay(45L * n).setDuration(160).start(); n++
        }
        try {
            orb.layoutParams = LinearLayout.LayoutParams(sizeX, sizeX).apply { marginStart = (6 * d).toInt(); marginEnd = (6 * d).toInt() }
            orb.requestLayout()
        } catch (_: Throwable) {}
        lift()
    }
    fun unreveal() {
        if (!revealed) return; revealed = false
        leftCol.visibility = View.GONE; rightCol.visibility = View.GONE
        for (c in listOf(leftCol, rightCol)) for (i in 0 until c.childCount) c.getChildAt(i).alpha = 0f
        try { orb.layoutParams = LinearLayout.LayoutParams(size, size).apply { marginStart = (6 * d).toInt(); marginEnd = (6 * d).toInt() }; orb.requestLayout() } catch (_: Throwable) {}
        lift()
        t0 = System.currentTimeMillis(); deadline = t0 + life
    }
    fun sync() {
        val u = links.getOrNull(idx) ?: return   // (v2034) حماية: قايمة فاضية كانت بترمي IndexOutOfBounds جوه التيكر
        val r = synchronized(results) { results[u] }
        val fin = synchronized(results) { u in doneSet }
        if (fin) {
            orb.spinning = false   // (v1584) الفحص خلص: النقطة تثبت — مفيش «رعشة» بعد النهاية
            orb.found = r != null
            if (r?.thumb != null && orb.thumb !== r.thumb) orb.thumb = r.thumb
            if (r == null && !revealed) {   // مفيش فيديو: علامة متصفح، والساعة تتقصّر لـ١.٥ ثانية من اكتمال الفحص
                orb.glyph = "🧭"
                val now = System.currentTimeMillis()
                if (deadline - now > 1_500L) deadline = now + 1_500L
            }
        }
        if (fin && r != null) reveal()
    }
    ticker = Runnable {
        if (closed) return@Runnable
        if (isFinishing || isDestroyed) { close(); return@Runnable }
        val now = System.currentTimeMillis()
        // (v2046) الساعة الوحيدة: ٥ ثواني من الظهور (أو من الفتح) وبعدها تقفل — مفيش استثناء ومفيش مؤقّت تاني
        if (now >= deadline) { close(); return@Runnable }
        orb.elapsed = ((now - t0).toFloat() / life).coerceIn(0f, 1f)
        // (v2034) أي استثناء جوه التيكر كان بيقتل إعادة الجدولة ويسيب الدايرة بتلف للأبد: بقى بيقفل بدل ما يموت في صمت
        try { sync() } catch (e: Throwable) { LogStore.err("ClipWatch:sync", e); close(); return@Runnable }
        main.postDelayed(ticker, 60L)
    }
    // (v2046) صورة الفيديو فورًا من i.ytimg.com للينكات يوتيوب — أسرع بكتير من مسار الـWebView فبتلحق الـ٥ ثواني
    Thread {
        val b = try { ClipWatch.thumbFast(links.getOrNull(0) ?: "") } catch (_: Throwable) { null }
        if (b != null) main.post { try { if (!closed) { orb.thumb = b; orb.spinning = false } } catch (_: Throwable) {} }
    }.apply { isDaemon = true }.start()
    main.postDelayed(ticker, 80L)
    orb.setOnClickListener {
        // (v2046 — طلب علي) دوسة على الدايرة بتفتحها (الدواير حوالينها)؛ دوسة تانية على الدايرة بتفتح الفيديو
        if (!revealed) { reveal(); return@setOnClickListener }
        val u = links.getOrNull(idx) ?: run { close(); return@setOnClickListener }
        val r = synchronized(results) { results[u] }
        close()
        onPlay(r ?: ClipVideo(u, u, null, "", "WEB"))   // لسه مش معروف/مفيش فيديو ثابت: playClip بيفتح شاشة الصيد (أو يوتيوب)
    }
    orb.setOnLongClickListener {
        if (idx + 1 < links.size) { unreveal(); idx++; orb.count = links.size - idx; orb.thumb = null; orb.found = false; orb.glyph = null; orb.spinning = true; t0 = System.currentTimeMillis(); deadline = t0 + life; orb.elapsed = 0f; sync() } else close()
        true
    }
}
