package com.tttt.subtitler

import android.content.Context
import android.content.Intent
import com.jhaiian.clint.bridge.BridgeLog
import com.jhaiian.clint.bridge.PlayHandoff
import com.jhaiian.clint.downloads.DownloadHandoff

/**
 * (v1912 — مرحلة 1) تركيب جسور المتصفح: Joyboy هو مالك القرار، وClint واجهة تصفح بس.
 *
 * المرحلة 1 مابتشيلش أي حاجة من Clint: كل جسر مركّب بياخد القرار، وكل حاجة لسه ملهاش مقابل
 * عندنا بتتسجّل في BridgeLog وبترجع للمسار القديم بدل ما تبقى زرار ميّت في إيد علي.
 */
internal object ClintBridges {

    fun install() {
        PlayHandoff.impl = { req -> play(req) }
        DownloadHandoff.sinkFull = { req -> download(req) }
    }

    /** تشغيل في مشغّل Joyboy بنفس الـextras اللي مسار الالتقاط بيبعتها. */
    private fun play(req: PlayHandoff.Request): Boolean {
        val ctx = req.context
        val i = Intent().apply {
            setClassName(ctx.packageName, "com.tttt.subtitler.PlayerActivity")
            putExtra("url", req.url)
            putExtra("title", req.title)
            if (req.userAgent.isNotBlank()) putExtra("ua", req.userAgent)
            if (req.referer.isNotBlank()) putExtra("ref", req.referer)
            if (req.cookies.isNotBlank()) putExtra("cookie", req.cookies)
            if (req.pageUrl.isNotBlank()) putExtra("page", req.pageUrl)
            putExtra("autotr", req.autoTranslate)
            putExtra("nosub", !req.autoTranslate)
            putExtra("ret", "browser")
            if (req.positionMs > 0L) putExtra("pos", req.positionMs)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            ctx.startActivity(i)
            true
        } catch (t: Throwable) {
            BridgeLog.fail("PlayHandoff", t)
            false
        }
    }

    /** تحميل في مركز تحميلات Joyboy. */
    private fun download(req: DownloadHandoff.Request): Boolean {
        // (مرحلة 1) الحاجات اللي المركز لسه مش بياخدها بتتسجّل وبيكمّل مسار Clint القديم.
        if (req.blob != null) {
            BridgeLog.fallback("DownloadHandoff", req.site.ifBlank { "unknown" }, "blob")
            return false
        }
        if (req.kind != DownloadHandoff.Request.Kind.DIRECT) {
            BridgeLog.fallback("DownloadHandoff", req.site.ifBlank { "unknown" }, "kind=${req.kind}")
            return false
        }
        if (req.audioUrl != null) {
            BridgeLog.fallback("DownloadHandoff", req.site.ifBlank { "unknown" }, "audioUrl")
            return false
        }
        if (req.incognito) {
            BridgeLog.fallback("DownloadHandoff", req.site.ifBlank { "unknown" }, "incognito")
            return false
        }
        if (req.startPaused || req.scheduledStartAt > 0L) {
            BridgeLog.fallback("DownloadHandoff", req.site.ifBlank { "unknown" }, "schedule/paused")
            return false
        }
        val name = req.filename.ifBlank { nameFrom(req.url) }
        return try {
            DmTasks.start(
                req.context.applicationContext,
                req.url,
                name,
                req.mime.ifBlank { null },
                req.userAgent,
                req.cookies.ifBlank { null },
                req.referer
            )
            true
        } catch (t: Throwable) {
            BridgeLog.fail("DownloadHandoff", t)
            false
        }
    }

    private fun nameFrom(url: String): String {
        val last = url.substringBefore('#').substringBefore('?').trimEnd('/').substringAfterLast('/')
        return last.ifBlank { "download" }
    }

    /** قايمة مسارات الرجوع اللي اتسجّلت — بتتقرا في تقرير نهاية المرحلة. */
    fun fallbackHits(): List<String> = BridgeLog.hits()
}
