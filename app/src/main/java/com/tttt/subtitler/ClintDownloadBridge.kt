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
            if (adInit.compareAndSet(false, true)) AdBlock.init(ctx)
            AdBlock.blocked(url)
        }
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
