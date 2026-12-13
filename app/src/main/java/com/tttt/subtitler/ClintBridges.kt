package com.tttt.subtitler

import android.content.Context
import android.content.Intent
import com.jhaiian.clint.bridge.AdHandoff
import com.jhaiian.clint.bridge.BridgeLog
import com.jhaiian.clint.bridge.DataHandoff
import com.jhaiian.clint.bridge.LinkHandoff
import com.jhaiian.clint.bridge.PopupHandoff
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
        LinkHandoff.impl = { req -> route(req) }
        AdHandoff.impl = { req -> ads(req) }
        DataHandoff.onPage = { page -> NetLedger.web(page.url) }
        DataHandoff.onAdBlocked = { ctx, host -> AdStats.hit(ctx, host) }
        PopupHandoff.impl = { req -> popup(req) }
    }

    /**
     * (v1913 — مرحلة 1ب) قرار النافذة المنبثقة: نفس محرّك PopupGuard اللي المتصفح القديم كان بيستخدمه.
     * بنغذّيه بسلسلة فيها لينك النافذة، والضغطة، والصفحة اللي فتحتها. الحكم في PopupGuard نفسه.
     */
    private fun popup(req: PopupHandoff.Request): Int {
        val mode = PopupGuard.modeOf(Cfg.str("pop_mode", "ذكي"))
        val hold = PopupGuard.Hold(
            openerUrl = req.openerUrl,
            openerTitle = req.openerTitle,
            gesture = req.userGesture,
            touchAgo = req.touchAgoMs
        )
        hold.addUrl(req.popupUrl)
        val v = PopupGuard.verdict(hold, req.popupUrl, mode, true, emptySet())
        return when (v.action) {
            PopupGuard.ALLOW -> PopupHandoff.ALLOW
            PopupGuard.BLOCK -> PopupHandoff.BLOCK
            else -> PopupHandoff.ASK
        }
    }

    /**
     * (v1913 — مرحلة 1ب) فحص الإعلانات: منطق التطبيق الموجود (قايمة 224 ألف دومين + متعلَّم + مسارات).
     * الإطار الرئيسي مايتحجبش أبدًا — بيتسجّل بس، لأن صفحة بيضا أسوأ من إعلان بيعدّي.
     */
    private fun ads(req: AdHandoff.Request): Boolean {
        if (req.isMainFrame) {
            if (AdBlock.blocked(req.url)) {
                BridgeLog.fallback("AdHandoff", req.site.ifBlank { "unknown" }, "main-frame not blocked")
            }
            return false
        }
        AdBlock.init(req.context)
        return AdBlock.blocked(req.url)
    }

    /**
     * (مرحلة 1) اللينكات اللي Joyboy مالكها. شرط اليوتيوب هنا هو نفس شرط المتصفح القديم:
     * لينك فيديو يوتيوب بس (watch/shorts/youtu.be) — مش صفحة يوتيوب الرئيسية ولا البحث.
     */
    private fun route(req: LinkHandoff.Request): Boolean {
        val u = req.url
        val act = req.context as? android.app.Activity
        val isYtVideo = YT_VIDEO_RE.containsMatchIn(u)
        if (!isYtVideo || act == null) return false
        return try {
            Links.open(act, u, Links.VIDEO, req.title, "browser")
            true
        } catch (t: Throwable) {
            BridgeLog.fail("LinkHandoff", t)
            false
        }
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

    private val YT_VIDEO_RE = Regex(
        "^https?://([a-z0-9-]+\\.)*(youtube\\.com/(watch|shorts|live)|youtu\\.be/)[^\\s]*$",
        RegexOption.IGNORE_CASE
    )

    /** قايمة مسارات الرجوع اللي اتسجّلت — بتتقرا في تقرير نهاية المرحلة. */
    fun fallbackHits(): List<String> = BridgeLog.hits()
}
