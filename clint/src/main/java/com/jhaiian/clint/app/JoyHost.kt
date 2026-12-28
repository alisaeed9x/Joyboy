package com.jhaiian.clint.app

import android.app.Activity
import android.app.UiModeManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.webkit.CookieManager
import com.jhaiian.clint.browser.webview.GenericUserAgent
import com.jhaiian.clint.mediacapture.DetectedMedia
import com.jhaiian.clint.mediacapture.download.StreamRequestHeaders
import com.jhaiian.clint.mediacapture.resolveMediaPreviewUserAgent
import java.util.Locale
import androidx.media3.datasource.okhttp.OkHttpDataSource
import android.graphics.Color
import androidx.compose.ui.graphics.toArgb
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/**
 * (v1941) نقطة ربط Joyboy بالمتصفح: التطبيق بيسجّل هنا (من JoyApp):
 *  - bar: شريط الأدوات السفلي بتاع Joyboy (نفس شريط الميديا ويوتيوب) — بيتحط تحت صفحة المتصفح
 *  - onPanic: إجراء إضافي لما زرار الطوارئ الأحمر يتدوس (جانب Joyboy)
 */
object JoyHost {
    @JvmField var bar: ((Activity) -> View?)? = null
    @JvmField var onPanic: ((Activity) -> Unit)? = null
    /** (v2183) أول حاجة لحظة الضغط على 🚨 (سريعة بس): قفل المشغّل */
    @JvmField var panicQuick: (() -> Unit)? = null
    /** (v2105) 🔐 قبل أي مسح للطوارئ (نسخة الجلسة للمخزن) · هل فيه نسخة محفوظة · استرجاعها */
    @JvmField var beforePanic: ((Activity) -> Unit)? = null
    @JvmField var vaultAvailable: (() -> Boolean)? = null
    @JvmField var vaultRestore: ((Activity) -> Unit)? = null
    /** (v2001) موقع الصفحة اللي كانت مفتوحة لحظة الضغط على 🚨 — بيتحسب قبل الرجوع لجوجل وبيتقرا في onPanic (فاضي = اتعامل كأنه كل المواقع) */
    @JvmField @Volatile var panicHost: String = ""
    /** (v2056) بيتركّب في wrap: بيخفي/يظهر شريطين Joyboy والزرار العايم لما فيديو الموقع يدخل/يخرج من ملء الشاشة */
    @JvmField var fullscreenHook: ((Boolean) -> Unit)? = null
    /** (v2080) المقبض اتنقل لـCompose فوق شريط العنوان: بيبلّغ هنا يخفي/يظهر شريط أدوات المتصفح */
    @JvmField var toolbarHidden: ((Boolean) -> Unit)? = null
    /** (v2081) العنوان تحت: الكبسولتين عايمين فوق الصفحة (من غير صف أسود)؛ ارتفاعهم بيتبلّغ لـCompose عشان كبسولة العنوان تقعد فوقهم */
    @JvmField @Volatile var floatingBottom: Boolean = false
    @JvmField var onBarsHeight: ((Int) -> Unit)? = null
    /** (v2081) ألوان كبسولات Joyboy عشان كبسولة العنوان تبقى شبههم */
    @JvmField @Volatile var capsuleFill: Int = 0x8C202124.toInt()
    @JvmField @Volatile var capsuleStroke: Int = 0x33FFFFFF
    fun setFullscreen(on: Boolean) { try { fullscreenHook?.invoke(on) } catch (_: Throwable) {} }


    // ===== (v1946) ربط محرك ثيمات المتصفح بثيم البرنامج (اتجاهين) =====
    /** وضع البرنامج: 0 نظام · 1 فاتح · 2 داكن */
    @JvmField var appMode: (() -> Int)? = null
    @JvmField var setAppMode: ((Int) -> Unit)? = null
    /** لون التمييز اللي البرنامج مختاره (0 = الأصلي) للجانب الفاتح/الداكن */
    @JvmField var appAccent: ((Boolean) -> Int)? = null
    /** (لون فاتح، لون داكن) — 0,0 = رجّع الأصلي */
    @JvmField var setAppAccent: ((Int, Int) -> Unit)? = null
    /** تحميل خلص في مدير تحميل المتصفح: (context, اسم الملف, ملف محلي أو null, uri أو null, الرابط) */
    @JvmField var onDownloadDone: ((Context, String, java.io.File?, String?, String) -> Unit)? = null

    fun accentOverride(isLight: Boolean): Int = try { appAccent?.invoke(isLight) ?: 0 } catch (_: Throwable) { 0 }

    /** بيتنده في أول كل شاشة متصفح: وضع الثيم يتبع البرنامج، وأول مرة بس الأكسنت = joyboy والصبغة = بدون */
    fun syncIn(ctx: Context) {
        val get = appMode ?: return
        try {
            val prefs = androidx.preference.PreferenceManager.getDefaultSharedPreferences(ctx)
            val e = prefs.edit(); var ch = false
            val want = when (get()) { 1 -> "light"; 2 -> "dark"; else -> "system" }
            if (prefs.getString("app_theme", null) != want) { e.putString("app_theme", want); ch = true }
            if (!prefs.getBoolean("joy_theme_mig_v1946", false)) {
                e.putBoolean("joy_theme_mig_v1946", true)
                e.putString("accent_color", "joyboy"); e.putString("surface_intensity", "no_tint"); ch = true
            }
            if (ch) { e.commit(); ClintHost.applyNightMode(ctx) }
        } catch (_: Throwable) {}
    }

    fun themeChanged(newTheme: String) { try { setAppMode?.invoke(when (newTheme) { "light" -> 1; "dark" -> 2; else -> 0 }) } catch (_: Throwable) {} }

    fun accentChanged(ctx: Context, newAccent: String) {
        val cb = setAppAccent ?: return
        try {
            if (newAccent == "joyboy") { cb(0, 0); return }
            val inten = androidx.preference.PreferenceManager.getDefaultSharedPreferences(ctx).let { it.getString("surface_intensity", null) }
                ?.let { k -> com.jhaiian.clint.ui.theme.SurfaceIntensity.entries.firstOrNull { it.key == k } } ?: com.jhaiian.clint.ui.theme.SurfaceIntensity.NO_TINT
            val l = com.jhaiian.clint.ui.theme.resolveClintColors(ctx, true, newAccent, inten).primary.toArgb()
            val d = com.jhaiian.clint.ui.theme.resolveClintColors(ctx, false, newAccent, inten).primary.toArgb()
            cb(l, d)
        } catch (_: Throwable) {}
    }

    private const val PLAYER_CLASS = "com.tttt.subtitler.PlayerActivity"
    /** (v2136) اسم أكتيفيتي المشغّل المختار في إعدادات «المشغّلات» (التطبيق بيسجّله)؛ من غيره بيفتح الأساسي */
    @JvmField var playerClass: (() -> String)? = null

    private fun isTv(c: Context): Boolean = try {
        (c.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager)?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
    } catch (_: Throwable) { false }

    private fun playerIntent(c: Context): Intent {
        val i = Intent().setClassName(c.packageName, try { playerClass?.invoke()?.takeIf { it.isNotEmpty() } } catch (_: Throwable) { null } ?: PLAYER_CLASS)
        if (!isTv(c)) i.addFlags(Intent.FLAG_ACTIVITY_NEW_DOCUMENT or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
        if (c !is Activity) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return i
    }

    /** (v1948) لوج Joyboy (📜) — التطبيق بيسجّل هنا LogStore.add */
    @JvmField var log: ((String) -> Unit)? = null
    /** (v2039) انتقال خروج المتصفح: التطبيق بيطبّق حركة الصفحات الموحّدة بعد finish (المتصفح بقى في نفس التاسك مش تاسك لوحده) */
    @JvmField var pageExit: ((Activity) -> Unit)? = null
    /** (v1948) بلور حي: (النشاط، المحتوى، الشريطين) ← عنصر بيلف المحتوى في مصدر الزجاج، أو null */
    @JvmField var glassSource: ((Activity, View, List<View>) -> View?)? = null

    private fun launch(c: Context, i: Intent): Boolean = try { c.startActivity(i); true } catch (t: Throwable) { try { log?.invoke("🌐❌ Joyboy: فتح المشغّل فشل — " + t.javaClass.simpleName + ": " + t.message) } catch (_: Throwable) {}; false }

    /** (v1945) وضع التلفزيون: لو شغّال التطبيق بيبعت الفيديو للتلفزيون بدل ما يفتحه محلي. (act, url, title, ref, ua, cookie, audioUrl, translate) ← true لو اتبعت */
    @JvmField var tvPlay: ((Activity, String, String?, String, String, String, String?, Boolean) -> Boolean)? = null

    /** (v1973) شيت الاختيار الموحّد «تلفزيون ولا موبايل؟» بتاع البرنامج (TvDl.tvChoice = GAlert). (context, title, onTv, onPhone) ← true لو اتعرض */
    @JvmField var tvChoice: ((Context, CharSequence, () -> Unit, () -> Unit) -> Boolean)? = null

    fun showTvChoice(c: Context, title: CharSequence, onTv: () -> Unit, onPhone: () -> Unit): Boolean {
        val f = tvChoice ?: return false
        return try { f(c, title, onTv, onPhone) } catch (_: Throwable) { false }
    }

    /** (v1971) شريط التنقل الأساسي بتاع البرنامج (BottomNav — نفسه اللي في الميديا/يوتيوب/المتصفح) لأي شاشة جوه Clint.
     *  (act, active) ← View، أو null. active = -1 يعني مفيش بوابة نشطة. مفيش نسخة تانية من الشريط: ده نفس المكوّن. */
    @JvmField var appNavBar: ((Activity, Int) -> View?)? = null

    /** (v1969) «اعرضه على التلفزيون» من شيت الالتقاط: (context, url, title, headers) ← true لو الإرسال بدأ.
     *  بيروح لنفس مسار الإرسال بتاع قايمة الميديا في التطبيق (PlayTarget) — مفيش أي نقل جديد هنا. */
    /** (v1989) إعدادات الترجمة بتاعة المشغّل؛ onStart بيتنده لما المستخدم يختار «ابدأ» */
    @JvmField var trSettings: ((Activity, () -> Unit) -> Unit)? = null

    @JvmField var tvShow: ((Context, String, String?, Map<String, String>) -> Boolean)? = null

    /** (v1969) فيديو مصطاد ← التلفزيون بنفس Referer/Cookie/UA بتاع الصفحة (زي playMedia). false = البرنامج مسجّلش الربط */
    fun showOnTv(c: Context, media: DetectedMedia, audio: DetectedMedia?, title: String?): Boolean {
        val f = tvShow ?: return false
        val format = media.format.uppercase(Locale.ROOT)
        val isHls = format == "HLS" || media.isHlsPlaylist
        // نفس اختيار الرابط اللي في playMedia: DASH/ماستر HLS من غير صوت ← المجموعة، عشان التلفزيون ياخد مسار كامل
        val url = when {
            format == "DASH" -> media.groupUrl ?: media.url
            isHls && media.hasAudio == false -> media.groupUrl ?: media.url
            else -> media.url
        }
        val fallbackAgent = try { GenericUserAgent.resolve(c) } catch (_: Throwable) { "" }
        val ua = resolveMediaPreviewUserAgent(media, fallbackAgent)
        val ref = headerOf(media, "Referer").ifBlank { media.pageUrl }
        val ck = headerOf(media, "Cookie").ifBlank { try { CookieManager.getInstance().getCookie(url).orEmpty() } catch (_: Throwable) { "" } }
        val name = title?.takeIf { it.isNotBlank() } ?: media.label
        val hd = mapOf("ref" to ref, "ua" to ua, "cookie" to ck)
        return try { f(c, url, name, hd) } catch (t: Throwable) { try { log?.invoke("🌐❌ Joyboy: إرسال للتلفزيون فشل — " + t.message) } catch (_: Throwable) {}; false }
    }

    /** (v1943) تشغيل أي لينك فيديو في مشغّل Joyboy (بنفس Referer/UA/Cookie) بدل مشغّل Clint أو Lucky */
    fun playStream(
        c: Context, url: String, title: String?, ua: String, ref: String, cookie: String,
        audioUrl: String? = null, hls: Boolean = false, page: String = "", translate: Boolean = false,
        headers: Map<String, String> = emptyMap(), dash: Boolean = false, live: Boolean = false, alts: Array<String>? = null
    ): Boolean {
        if (url.isBlank()) { try { log?.invoke("🌐❌ Joyboy: الرابط فاضي") } catch (_: Throwable) {}; return false }
        try { log?.invoke("🌐 Joyboy ← متصفح: " + (try { Uri.parse(url).host } catch (_: Throwable) { null }) + " · hls=" + hls + " dash=" + dash + " صوت-منفصل=" + !audioUrl.isNullOrBlank() + " · هيدرز=" + headers.keys.joinToString(",")) } catch (_: Throwable) {}
        if (c is Activity) { val h = tvPlay; if (h != null && try { h(c, url, title, ref, ua, cookie, audioUrl, translate) } catch (_: Throwable) { false }) return true }
        val i = playerIntent(c).putExtra("url", url).putExtra("title", title.orEmpty())
            .putExtra("ref", ref).putExtra("ua", ua).putExtra("cookie", cookie).putExtra("autotr", translate)
            // (v1996 — إصلاح رجوع زر النظام) المشغّل بيتفتح في Task لوحده (NEW_DOCUMENT) — من غير العلامة دي
            // `Player.returnToOrigin()` مكانش بيعرف يرجّع المتصفح، فالتاسك بتاع المشغّل كان بيتقفل والتطبيق يطلع بره.
            .putExtra("ret", "browser")
        if (page.isNotBlank()) i.putExtra("page", page)
        if (!audioUrl.isNullOrBlank()) i.putExtra("aurl", audioUrl)
        if (hls) i.putExtra("hls", true)
        if (dash) i.putExtra("dash", true)
        if (alts != null) i.putExtra("alts", alts)   // (v2084) [اسم الجودة, رابط, رابط صوت]×N
        if (live) i.putExtra("live", true)   // (v1954) بث مباشر: المشغّل يشغّله لايف من غير كاش ولا تنزيل
        // (v1947) هيدرز الطلب الأصلي زي مشغّل المتصفح بالظبط
        if (headers.isNotEmpty()) {
            i.putExtra("hdrs", headers.entries.flatMap { listOf(it.key, it.value) }.toTypedArray()).putExtra("browserhdrs", true)
        }
        return launch(c, i)
    }

    /** (v1948) نفس محرّك الشبكة اللي مشغّل المتصفح الأصلي بيستخدمه (OkHttp بتاع Clint) عشان الفيديو الملقوط يتحمّل من المواقع اللي بترفض HttpURLConnection.
     *  بيتنده من Player لما الفيديو جاي من المتصفح (browserhdrs). null = استخدم المصدر العادي. */
    fun okDsf(c: Context, hdr: Map<String, String>, tl: androidx.media3.datasource.TransferListener?): androidx.media3.datasource.DataSource.Factory? = try {
        val ua = hdr.entries.firstOrNull { it.key.equals("User-Agent", ignoreCase = true) }?.value
        val rest = hdr.filterKeys { !it.equals("User-Agent", ignoreCase = true) }
        val f = OkHttpDataSource.Factory(com.jhaiian.clint.downloads.ClintDownloadManager.httpClient)
        if (!ua.isNullOrBlank()) f.setUserAgent(ua)
        f.setDefaultRequestProperties(rest)
        if (tl != null) f.setTransferListener(tl)
        f
    } catch (_: Throwable) { null }

    private val SKIP_HEADERS = setOf(
        "range", "if-range", "host", "content-length", "connection", "accept-encoding",
        "if-modified-since", "if-none-match", "transfer-encoding", "upgrade"
    )

    private fun headerOf(media: DetectedMedia, name: String): String =
        media.requestHeaders.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value.orEmpty()

    /** (v1943) فيديو مصطاد (وصوت منفصل لو موجود) ← مشغّل Joyboy. preferGroup: لو HLS يفتح الماستر عشان الجودة تتغيّر لوحدها */
    fun playMedia(
        c: Context, media: DetectedMedia, audio: DetectedMedia?, title: String?,
        translate: Boolean = false, preferGroup: Boolean = false
    ): Boolean {
        val format = media.format.uppercase(Locale.ROOT)
        val isHls = format == "HLS" || media.isHlsPlaylist
        val sepAudio = audio != null && audio.url != media.url
        var url = media.url
        var aurl: String? = null
        when {
            format == "DASH" -> url = media.groupUrl ?: media.url
            isHls && preferGroup && media.groupUrl != null -> url = media.groupUrl
            sepAudio -> aurl = audio?.url
            isHls && media.hasAudio == false -> url = media.groupUrl ?: media.url
        }
        val fallbackAgent = try { GenericUserAgent.resolve(c) } catch (_: Throwable) { "" }
        val ua = resolveMediaPreviewUserAgent(media, fallbackAgent)
        val ref = headerOf(media, "Referer").ifBlank { media.pageUrl }
        val ck = headerOf(media, "Cookie").ifBlank { try { CookieManager.getInstance().getCookie(url).orEmpty() } catch (_: Throwable) { "" } }
        val name = title?.takeIf { it.isNotBlank() } ?: media.label
        // (v1947) كل هيدرز الطلب الملقوط (من غير Range وأخواتها لأن المشغّل بيحطها بنفسه)
        val headers = if (media.requestHeaders.isEmpty()) emptyMap() else try {
            StreamRequestHeaders.buildMap(url, media.pageUrl, "", "", media.requestHeaders)
                .filter { (k, v) -> v.isNotBlank() && k.lowercase(Locale.ROOT) !in SKIP_HEADERS && !k.startsWith(":") }
        } catch (_: Throwable) { emptyMap() }
        // (v2084) جودات نفس الفيديو (من شاشة الوسائط) ← المشغّل يبدّل بينهم جوه المشغّل من غير رجوع
        val sib = com.jhaiian.clint.mediacapture.MediaPlayAlts.pending
        com.jhaiian.clint.mediacapture.MediaPlayAlts.pending = emptyList()
        fun resolve(m: DetectedMedia, a: DetectedMedia?): Pair<String, String> {
            val f = m.format.uppercase(Locale.ROOT); val h = f == "HLS" || m.isHlsPlaylist; val sp = a != null && a.url != m.url
            return when {
                f == "DASH" -> (m.groupUrl ?: m.url) to ""
                h && preferGroup && m.groupUrl != null -> (m.groupUrl ?: m.url) to ""
                sp -> m.url to (a?.url ?: "")
                h && m.hasAudio == false -> (m.groupUrl ?: m.url) to ""
                else -> m.url to ""
            }
        }
        val alts = ArrayList<String>()
        try {
            val seen = HashSet<String>()
            for (o in sib) {
                val (u, au) = resolve(o.video, o.audio)
                if (!seen.add(u + "|" + au)) continue
                val q = com.jhaiian.clint.mediacapture.mediaQualityName(o.video) ?: "؟"
                val sz = com.jhaiian.clint.mediacapture.optionEstimatedBytes(o)?.takeIf { it > 0L }?.let { " · ≈" + com.jhaiian.clint.util.formatFileSize(it) }.orEmpty()
                alts.add(q + sz); alts.add(u); alts.add(au)
            }
        } catch (_: Throwable) { alts.clear() }
        return playStream(c, url, name, ua, ref, ck, aurl, isHls, media.pageUrl, translate, headers, format == "DASH", media.isLive || (isHls && media.durationSeconds == null && media.estimate == null), if (alts.size >= 6) alts.toTypedArray() else null)
    }

    /** (v1943) ملف متحمّل (محلي) ← مشغّل Joyboy */
    fun playFile(c: Context, uri: Uri, title: String?): Boolean {
        // (v1953) أندرويد بيرفض file:// في فتح النشاط ← نحوّله content://
        val safe = if (uri.scheme == "file") try { androidx.core.content.FileProvider.getUriForFile(c, c.packageName + ".fileprovider", java.io.File(uri.path.orEmpty())) } catch (_: Throwable) { uri } else uri
        val i = playerIntent(c).apply {
            data = safe
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            putExtra("title", title.orEmpty())
        }
        return launch(c, i)
    }

    /** (v1944) أوامر المتصفح اللي شريط المتصفح الجديد بينده عليها (MainActivity هي اللي بتنفّذها) */
    interface BrowserOps {
        fun captureCount(): Int
        fun openCapture()
        fun panic()
        fun back()
        fun forward()
        fun canGoBack(): Boolean
        fun canGoForward(): Boolean
        fun reload()
        fun isIncognito(): Boolean
        fun toggleIncognito()
        fun isDesktop(): Boolean
        fun toggleDesktop()
        fun find()
        fun exit()
        fun adblockOn(): Boolean
        fun toggleAdblock()
        fun popupOn(): Boolean
        fun togglePopup()
        fun popupBlockedCount(): Int
        /** (v2072) تبويب جديد (عادي أو خفي حسب الوضع الحالي) */
        fun newTab()
        /** (v2285) خانة البحث/اللينك */
        fun openSearch()
        /** (v2072) إعدادات المتصفح */
        fun openSettings()
    }

    /** (v2094) بداية الجلسة اللي الطوارئ 🚨 بيمسح منها = آخر مرة اتدوس فيها الأحمر (متخزّنة على القرص). قبل كده كانت وقت تشغيل العملية فقط، فأي فيديو اتشاف قبل إعادة تشغيل التطبيق (تحديث/قفل) كان بيفضل بعد الأحمر. أول مرة بتبدأ من وقت تشغيل العملية */
    @Volatile @JvmField var sessionStartMs: Long = try {
        System.currentTimeMillis() - (android.os.SystemClock.elapsedRealtime() - android.os.Process.getStartElapsedRealtime())
    } catch (_: Throwable) { System.currentTimeMillis() }

    private const val ANCHOR_PREFS = "joy_panic_anchor"
    /** (v2094) بيتنده من JoyApp أول ما التطبيق يشتغل: بيرجّع المرساة المحفوظة (لو أقدم من العملية الحالية) */
    fun loadSessionAnchor(ctx: android.content.Context) {
        try {
            val sp = ctx.applicationContext.getSharedPreferences(ANCHOR_PREFS, android.content.Context.MODE_PRIVATE)
            // (v2184) الجلسة = من آخر دخول. المرساة المحفوظة بتتقري بس بعد استرجاع (keep) عشان الأحمر يمسح اللي رجع
            val saved = sp.getLong("since", 0L)
            if (sp.getBoolean("keep", false) && saved in 1L until sessionStartMs) sessionStartMs = saved
            sp.edit().remove("keep").putLong("since", sessionStartMs).apply()
        } catch (_: Throwable) {}
    }
    /** (v2094) بعد ما مسحات الطوارئ تخلص: المرساة الجديدة = لحظة الضغط */
    private fun commitSessionAnchor(ctx: android.content.Context, ms: Long) {
        try {
            sessionStartMs = ms
            ctx.applicationContext.getSharedPreferences(ANCHOR_PREFS, android.content.Context.MODE_PRIVATE).edit().putLong("since", ms).apply()
        } catch (_: Throwable) {}
    }
    /** (v2184) رجوع للتطبيق بعد غياب = جلسة جديدة */
    fun newSession(ctx: android.content.Context) { commitSessionAnchor(ctx, System.currentTimeMillis()) }
    /** (v2184) المتصفح فيه صفحات/بحث من الجلسة دي؟ (نسخة الاسترجاع بتعتمد عليه) */
    @Volatile @JvmField var browserActivity: Boolean = false
    /** (v2105) الاسترجاع بيرجّع المرساة لبداية الجلسة الأصلية (عشان الأحمر بعده يمسحها كمان) */
    fun setSessionAnchor(ctx: android.content.Context, ms: Long) { commitSessionAnchor(ctx, ms) }
    /** (v2108) نطاقات محركات البحث (جوجل بكل دومينات الدول زي google.com.eg، بينج، دك دك جو، ياهو، ياندكس، بريف…) */
    private val SEARCH_HOST = Regex("(^|\\.)(google\\.[a-z.]+|bing\\.com|duckduckgo\\.com|yahoo\\.com|yandex\\.[a-z.]+|search\\.brave\\.com|ecosia\\.org|startpage\\.com|qwant\\.com)$")
    private fun isSearchOrigin(o: String): Boolean = try { SEARCH_HOST.containsMatchIn((android.net.Uri.parse(o).host ?: "").lowercase()) } catch (_: Throwable) { false }
    /** (v2094) آخر عمليات البحث اللي المحرك بيحفظها جوه صفحته (تخزين الموقع) مش في سجل كلينت.
     *  (v2108) بقت بتمسح تخزين كل محركات البحث (مش google.com بس) — بنعدّي على كل الأصول المحفوظة فعلًا وبنمسح اللي نطاقه محرك بحث. من غير ما نلمس الكوكيز فتسجيل الدخول بيفضل */
    private fun clearGoogleWebData(webView: android.webkit.WebView?) {
        val ws = try { android.webkit.WebStorage.getInstance() } catch (_: Throwable) { return }
        val origins = LinkedHashSet<String>()
        for (h in listOf("google.com", "www.google.com", "google.com.eg", "www.google.com.eg", "bing.com", "www.bing.com", "duckduckgo.com", "search.yahoo.com", "yandex.com", "search.brave.com")) origins.add("https://" + h)
        try {
            val u = android.net.Uri.parse(webView?.url ?: "")
            val host = u.host ?: ""
            if (isSearchOrigin("https://" + host)) origins.add((u.scheme ?: "https") + "://" + host)
        } catch (_: Throwable) {}
        for (o in origins) { try { ws.deleteOrigin(o) } catch (_: Throwable) {} }
        try {   // (v2109) كوكيز التخصيص بتاعة محركات البحث (اللي بتطلّع الاقتراحات القديمة) — من غير ما نلمس كوكيز تسجيل الدخول
            val cm = android.webkit.CookieManager.getInstance()
            val names = listOf("NID", "1P_JAR", "AEC", "ANID", "DV", "OTZ", "SIDCC")
            for (o in origins) {
                val host = o.substringAfter("://")
                val bare = host.removePrefix("www.")
                for (nm in names) for (dom in listOf(bare, "." + bare, host)) { try { cm.setCookie(o + "/", nm + "=; Max-Age=0; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Path=/; Domain=" + dom) } catch (_: Throwable) {} }
            }
            cm.flush()
        } catch (_: Throwable) {}
        try {
            ws.getOrigins { m ->
                try { for (k in (m as? Map<*, *>)?.keys ?: emptySet<Any?>()) { val o = k as? String ?: continue; if (isSearchOrigin(o)) { try { ws.deleteOrigin(o) } catch (_: Throwable) {} } } } catch (_: Throwable) {}
            }
        } catch (_: Throwable) {}
    }

    /** (v2072) بيفتح شاشة إعدادات المتصفح الجديدة جوه Joyboy (بيتسجّل من JoyApp) */
    @JvmField var openAppSettings: ((Activity) -> Unit)? = null

    /** (v2279) أعلى خانة العنوان السفلية في المتصفح (بكسل في النافذة)، 0 = مش تحت */
    @JvmField var addrBarTop: Int = 0

    /** (v1944) شريط خاص بالمتصفح (بنفس ستايل الشريط الأساسي) بيتحط فوق شريط Joyboy */
    @JvmField var browserBar: ((Activity, BrowserOps) -> View?)? = null

    private fun dp(a: Activity, v: Int): Int = (v * a.resources.displayMetrics.density + 0.5f).toInt()

    /** بيلف صفحة المتصفح: [المحتوى] + شريطين Joyboy + زرار الطوارئ الأحمر عايم.
     *  (v1948) لو شريط العنوان فوق: الشريطين بيطفوا فوق الصفحة (الصفحة بتعدّي تحتهم) بدل صف مصمت تحتها. غير كده: الصف القديم عشان مايغطّيش أدوات المتصفح. */
    fun wrap(act: Activity, content: View, ops: BrowserOps?, setAddrHidden: ((Boolean) -> Unit)? = null, panic: () -> Unit): View {
        val joyBar = try { bar?.invoke(act) } catch (_: Throwable) { null }
        val brBar = try { if (ops != null) browserBar?.invoke(act, ops) else null } catch (_: Throwable) { null }
        var sosV: View? = null
        var fs = false; var imeUp = false; var userHid = false
        val addrTop = try { androidx.preference.PreferenceManager.getDefaultSharedPreferences(act).getString("address_bar_position", "top") == "top" } catch (_: Throwable) { true }
        // (v2081) الكبسولتين بتتخبّى مع الكيبورد (كانت بتحجز ~340px فراغ فوقه) ومع ملء الشاشة ومع زرار الإخفاء
        fun applyVis() {
            val base = fs || imeUp
            brBar?.visibility = if (base || userHid) View.GONE else View.VISIBLE
            joyBar?.visibility = if (base || (userHid && !addrTop)) View.GONE else View.VISIBLE
            sosV?.visibility = if (fs) View.GONE else View.VISIBLE
        }
        fullscreenHook = { on -> fs = on; applyVis() }
        floatingBottom = !addrTop && (brBar != null || joyBar != null)
        // (v2081 — طلب علي) كل الكبسولات عايمة فوق الصفحة (فوق وتحت) من غير صف أسود ورا
        val barsBox = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; clipChildren = false }
        // (v2078 — طلب علي) مقبض صغير فوق شريط أدوات المتصفح: بيخفي/يظهر شريط الأدوات وشريط العنوان (اللينك) مع بعض
        toolbarHidden = { h -> userHid = h; applyVis() }
        if (brBar != null && setAddrHidden != null && addrTop) {   // (v2080) لو العنوان تحت زرار الإخفاء جوه كبسولة العنوان (Compose)
            var hid = false
            val pill = TextView(act).apply {
                text = "⌄"; textSize = 14f; gravity = Gravity.CENTER; setTextColor(Color.parseColor("#E6D8C5"))
                background = GradientDrawable().apply { setColor(Color.parseColor("#F2161616")); setStroke(dp(act, 1), Color.parseColor("#2A2A2A")); cornerRadius = dp(act, 10).toFloat() }
                contentDescription = "إخفاء/إظهار الشريطين"
                setOnClickListener {
                    hid = !hid
                    userHid = hid; applyVis()
                    text = if (hid) "⌃" else "⌄"
                    try { setAddrHidden(hid) } catch (_: Throwable) {}
                }
            }
            val box = FrameLayout(act).apply { addView(pill, FrameLayout.LayoutParams(dp(act, 64), dp(act, 20), Gravity.CENTER)) }
            barsBox.addView(box, LinearLayout.LayoutParams(-1, dp(act, 22)))
        }
        // (v1946) الشريطين كبسولتين عايمتين زي صفحة الميديا (هوامش + أطراف مدوّرة)
        // (v1979 — بطلب علي) نفس مقاسات Bars بتاع البرنامج (clint مش شايف كلاسات :app): ارتفاع 56dp · جنب 12dp · بين الشريطين 6dp
        if (brBar != null) barsBox.addView(brBar, LinearLayout.LayoutParams(-2, -2).apply { gravity = Gravity.CENTER_HORIZONTAL; setMargins(dp(act, 30), 0, dp(act, 30), dp(act, if (joyBar != null) 2 else 6)) })
        if (joyBar != null) barsBox.addView(joyBar, LinearLayout.LayoutParams(-1, dp(act, 56)).apply { setMargins(dp(act, 10), 0, dp(act, 10), dp(act, 6)) })
        // (v1988) نفس مستوى باقي الشاشات: فوق مساحة شريط النظام
        (joyBar ?: brBar)?.let { low ->
            androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(low) { v, ins ->
                val nb = ins.getInsets(androidx.core.view.WindowInsetsCompat.Type.navigationBars()).bottom
                (v.layoutParams as? android.view.ViewGroup.MarginLayoutParams)?.let { lp ->
                    if (lp.bottomMargin != dp(act, 6) + nb) { lp.bottomMargin = dp(act, 6) + nb; v.layoutParams = lp }
                }
                ins
            }
        }
        val root = FrameLayout(act)
        val host = try { glassSource?.invoke(act, content, listOfNotNull(brBar, joyBar)) } catch (t: Throwable) { try { log?.invoke("browserGlass: " + t.message) } catch (_: Throwable) {}; null }
        val top = if (host != null && host.parent == null) host else { (content.parent as? android.view.ViewGroup)?.removeView(content); content }
        root.addView(top, FrameLayout.LayoutParams(-1, -1))
        root.addView(barsBox, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(root) { _, ins ->
            val up = ins.isVisible(androidx.core.view.WindowInsetsCompat.Type.ime())
            if (up != imeUp) { imeUp = up; applyVis() }
            ins
        }
        var lastH = -1
        barsBox.addOnLayoutChangeListener { _, _, t, _, b, _, _, _, _ ->
            val h = if (floatingBottom) (b - t).coerceAtLeast(0) else 0
            if (h != lastH) { lastH = h; try { onBarsHeight?.invoke(h) } catch (_: Throwable) {} }
        }
        if (brBar != null) return root   // (v1944) الطوارئ جوه شريط المتصفح الجديد
        val sos = TextView(act).apply {
            text = "🚨"; textSize = 19f; gravity = Gravity.CENTER
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#E53935")); setStroke(dp(act, 2), Color.WHITE) }
            elevation = dp(act, 6).toFloat(); alpha = 0.92f
            contentDescription = "طوارئ"
            setOnClickListener { try { panic() } catch (_: Throwable) {} }
        }
        sosV = sos
        root.addView(sos, FrameLayout.LayoutParams(dp(act, 44), dp(act, 44), Gravity.END or Gravity.CENTER_VERTICAL).apply { rightMargin = dp(act, 10); topMargin = dp(act, 150) })
        return root
    }

    /** زرار الطوارئ: وقّف أي ميديا في الصفحة، ارجع لجوجل، وبلّغ Joyboy */
    fun panic(act: Activity, webView: android.webkit.WebView?, landUrl: String = "https://www.google.com", snapshot: Boolean = true) {
        if (snapshot) try { beforePanic?.invoke(act) } catch (_: Throwable) {}   // (v2105)
        val pressMs = System.currentTimeMillis()
        try { android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ commitSessionAnchor(act, pressMs) }, 7000L) } catch (_: Throwable) {}   // (v2094) المسحات المتأخرة (+1.5ث/+3ث) لسه بتستخدم المرساة القديمة، وبعدها المرساة تتحرّك للحظة الضغط
        try { clearGoogleWebData(webView) } catch (_: Throwable) {}
        panicHost = try { android.net.Uri.parse(webView?.url ?: "").host ?: "" } catch (_: Throwable) { "" }
        try { webView?.evaluateJavascript("document.querySelectorAll('video,audio').forEach(function(m){try{m.pause()}catch(e){}})", null) } catch (_: Throwable) {}
        try { if (webView is com.jhaiian.clint.browser.webview.ClintWebView) webView.loadUrlReplacingHistory(landUrl) else webView?.loadUrl(landUrl) } catch (_: Throwable) {}   // (v2062) جوجل يبقى أول وآخر صفحة في السجل: الرجوع مايرجّعش للموقع القديم
        panicWipe(act)
        closeOtherTasks(act)
    }

    /** (v2095) الأحمر يقفل أي Task تاني للتطبيق (مشغّل فيديو في تاسك لوحده / نسخة متصفح قديمة) — كان بيفضل كارت في Recents بصفحة الفيديو القديمة */
    @Suppress("DEPRECATION")
    private fun closeOtherTasks(act: Activity) {
        try {
            val am = act.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager ?: return
            val mine = act.taskId
            for (t in am.appTasks) {
                val id = try { t.taskInfo?.id ?: -1 } catch (_: Throwable) { -1 }
                if (id != -1 && id != mine) { try { t.finishAndRemoveTask() } catch (_: Throwable) {} }
            }
        } catch (_: Throwable) {}
    }

    /** (v2056) مسح الطوارئ لوحده: سجل البحث + «الأخيرة» في الهوم + فيديوهات الميديا والسجل. بيتنده تاني بعد ثواني عشان أي حاجة اتسجّلت متأخر */
    fun panicWipe(act: Activity) {
        try { clearGoogleWebData(null) } catch (_: Throwable) {}   // (v2094)
        try { val app = act.applicationContext; Thread { try { com.jhaiian.clint.history.SearchHistoryManager.deleteSince(app, sessionStartMs) } catch (_: Throwable) {} }.also { it.isDaemon = true }.start() } catch (_: Throwable) {}
        try { com.jhaiian.clint.downloads.ClintDownloadManager.wipeSince(act.applicationContext, sessionStartMs) } catch (_: Throwable) {}   // (v2086) تحميلات الجلسة + ملفاتها
        try { onPanic?.invoke(act) } catch (_: Throwable) {}
    }
}
