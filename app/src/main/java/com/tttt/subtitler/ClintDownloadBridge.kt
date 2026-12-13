package com.tttt.subtitler

import android.app.Activity
import com.jhaiian.clint.browser.webview.AdHandoff
import com.jhaiian.clint.browser.webview.LinkHandoff
import com.jhaiian.clint.downloads.DownloadHandoff
import com.jhaiian.clint.history.PrivacyHandoff
import com.jhaiian.clint.mediacapture.MediaCaptureHandoff
import com.jhaiian.clint.ui.theme.AppThemeHandoff

/**
 * (v1891) تحميلات المتصفح بقت تروح لمركز تحميلات Joyboy (نفس مسار الأداة القديمة):
 * المهمة بتظهر في مركز التحميلات وتقدر تتوقف/تكمّل/تتلغي وتتسترجع من هناك، بدل ما تتحفظ في قائمة المتصفح لوحده.
 */
internal object ClintDownloadBridge {
    private val adsBlocked = java.util.concurrent.atomic.AtomicInteger()
    /** مانع الإعلانات شغّال؟ (زرار 🛡 في المتصفح بيقلبه؛ الافتراضي شغّال) */
    private fun adsEnabled(): Boolean = try { Cfg.bool("web_adblock", true) } catch (_: Throwable) { true }

    private fun installActions() {
        com.jhaiian.clint.browser.webview.JoyActions.host = object : com.jhaiian.clint.browser.webview.JoyActions.Host {
            override fun tvConnected() = RemoteClient.current != null
            override fun mirrorOn() = CoSurf.on
            override fun toggleMirror(web: android.webkit.WebView) {
                try { if (CoSurf.toggle(web.context) && CoSurf.on) CoSurf.start(web, web.url.orEmpty()) } catch (e: Throwable) { LogStore.err("joyMirror", e) }
            }
            override fun nav(web: android.webkit.WebView, url: String) { if (CoSurf.on) CoSurf.nav(url, web.settings.userAgentString ?: "") }
            override fun pageDone(url: String) { if (CoSurf.on) CoSurf.pageDone(url) }
            override fun scrolled(web: android.webkit.WebView) { if (CoSurf.on) CoSurf.scrolled(web) }
            override fun touch(web: android.webkit.WebView, event: android.view.MotionEvent) { if (CoSurf.on) CoSurf.touch(web, event) }
            override fun emergency(context: android.content.Context) {
                val app = context.applicationContext
                try { PlayerActivity.panicClose() } catch (e: Throwable) { LogStore.err("joyPanic:player", e) }
                try { CoSurf.panic() } catch (e: Throwable) { LogStore.err("joyPanic:mirror", e) }
                PlayTarget.wipeWatchHistory(app)
                PlayTarget.clearTvHistory(app, "all")
                MainActivity.live?.browserNavPick(0)
            }
            override fun cast(activity: Activity, url: String, title: String, headers: Map<String, String>): Boolean =
                try { PlayTarget.force(activity, MediaSpec(url = url, title = title, headers = headers)) } catch (e: Throwable) { LogStore.err("joyCast", e); false }
            override fun adBlockOn(): Boolean = adsEnabled()
            override fun toggleAdBlock(): Boolean {
                val now = !adsEnabled()
                try { Cfg.put("web_adblock", if (now) "1" else "0") } catch (e: Throwable) { LogStore.err("joyAdBlock", e) }
                return adsEnabled()
            }
            override fun usage(): String {
                val b = NetUse.appTotal()
                val data = if (b < 0) "—" else String.format(java.util.Locale.US, "%.1f MB", b / 1048576.0)
                return "📊 $data · 🛡 ${adsBlocked.get()}"
            }
            override fun popupBlockOn(): Boolean = try { Cfg.bool("web_popupblock", true) } catch (_: Throwable) { true }
            override fun togglePopupBlock(): Boolean {
                val now = !popupBlockOn()
                try { Cfg.put("web_popupblock", if (now) "1" else "0") } catch (e: Throwable) { LogStore.err("joyPopup", e) }
                return popupBlockOn()
            }
            override fun liveTranslate(activity: Activity): Boolean = try {
                activity.startActivity(android.content.Intent(activity, LiveRequestActivity::class.java)); true
            } catch (e: Throwable) { LogStore.err("joyLive", e); false }
            override fun openUsage(activity: Activity) {
                try { val th = Themes.current(); NetStatsUi(activity, Ui(activity, th), th).show() }
                catch (e: Throwable) { LogStore.err("joyUsage", e); android.widget.Toast.makeText(activity, "ما قدرتش أفتح شاشة الداتا: ${e.message}", android.widget.Toast.LENGTH_LONG).show() }
            }
        }
    }

    fun install() {
        // (v1895) ثيم المتصفح يتبع ثيم التطبيق (فاتح/كريمي · داكن/AMOLED) بدل إعداد المتصفح لوحده.
        AppThemeHandoff.install { MeeRes.night() }
        // (v1911) شريط Joyboy السفلي بيظهر جوه تبويب المتصفح
        try { JoyboyBrowserBar.install() } catch (t: Throwable) { LogStore.err("clintNavBar", t) }

        DownloadHandoff.sink = DownloadHandoff.Sink { ctx, url, name, mime, ua, ref, ck, _, headers, audio, hls, height ->
            try {
                if (hls) startHls(ctx.applicationContext, url, name, ua, ref, ck, headers, audio, height)
                else DmTasks.start(ctx.applicationContext, url, name, mime.ifBlank { null }, ua, ck.ifBlank { null }, ref)
                true
            } catch (t: Throwable) {
                LogStore.err("clintDl", t)
                false
            }
        }
        // (v1912) تحميل blob (ملف متولّد جوه الصفحة) يظهر في مركز التحميلات
        DownloadHandoff.blobSink = DownloadHandoff.BlobSink { ctx, blob, name, mime ->
            try {
                val app = ctx.applicationContext
                TaskCenter.add(app, "download", "⬇ $name") { t ->
                    t.outPath = Downloader.publishFile(app, blob, name, mime.ifBlank { "application/octet-stream" })
                    Downloader.takeLastOut()?.let { t.outUri = it.first; t.mime = it.second }
                }
                true
            } catch (t: Throwable) {
                LogStore.err("clintBlob", t)
                false
            }
        }
        // (v1912) الإعلانات والبوب-أب بقايمة Joyboy · يوتيوب يتفتح عندنا
        val adInit = java.util.concurrent.atomic.AtomicBoolean(false)
        AdHandoff.blocker = AdHandoff.Blocker { ctx, url ->
            if (!adsEnabled()) false else {
            if (adInit.compareAndSet(false, true)) AdBlock.init(ctx)
            AdBlock.blocked(url).also { if (it) adsBlocked.incrementAndGet() }
            }
        }
        installActions()
        LinkHandoff.router = LinkHandoff.Router { ctx, url ->
            val act = ctx as? Activity
            val yt = Links.ytId(url) != null || (Links.isYtPage(url) && !url.contains("accounts.youtube.com"))
            if (act == null || !yt) false else { Links.open(act, url); true }
        }
        // (v1912) اللينكات الصريحة تروح لسجل الخصوصية بس
        PrivacyHandoff.filter = PrivacyHandoff.Filter { ctx, url, title ->
            val adult = PrivacyFilter.on() && PrivacyFilter.localAdult(url, title)
            if (adult) android.os.Handler(android.os.Looper.getMainLooper()).post { BrowserStore.recordVisit(ctx, url, title) }
            adult
        }
        // (v1893) «تلفزيون» في لوحة الالتقاط: نفس مسار الإرسال القديم (Links.sendToTv)
        MediaCaptureHandoff.tv = MediaCaptureHandoff.TvSink { ctx, url, _, _, _, _ ->
            try {
                val act = ctx as? Activity
                if (act == null) false else { Links.sendToTv(act, url); true }
            } catch (t: Throwable) {
                LogStore.err("clintTv", t)
                false
            }
        }
    }

    /** (v1912) HLS بيتحمّل ويتجمّع بمُحمّل Joyboy، وبيتسترجع بعد إعادة الفتح (spec من نوع job) */
    private fun startHls(app: android.content.Context, url: String, name: String, ua: String, ref: String, ck: String, headers: Map<String, String>, audio: String, height: Int) {
        val hd = HashMap<String, String>(headers)
        if (ua.isNotBlank()) hd["User-Agent"] = ua
        if (ref.isNotBlank()) hd["Referer"] = ref
        if (ck.isNotBlank()) hd["Cookie"] = ck
        val base = name.substringBeforeLast('.').ifBlank { name }
        val job = Downloader.Job(base, url, audio.ifBlank { null }, true, height, hd)
        val spec = org.json.JSONObject().put("k2", "job").put("name", base).put("url", url).put("hls", true)
            .put("targetH", height).put("headers", org.json.JSONObject(hd as Map<*, *>)).toString()
        TaskCenter.add(app, "download", "⬇ $base", spec) { t ->
            job.ctl.cancelled = false; job.ctl.paused = false
            job.ctl.ext = { t.cancelled }
            t.onCancel = { job.ctl.cancelled = true }
            t.onPause = { p -> job.ctl.paused = p }
            val res = Downloader.run(app, job) { what, pct -> t.pct = pct.coerceIn(0, 99); t.msg = what; TaskCenter.changed() }
            if (!res.first) throw java.io.IOException(res.second)
            t.msg = ""; t.outPath = res.second
        }
    }
}
