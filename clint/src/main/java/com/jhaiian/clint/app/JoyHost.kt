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
import com.jhaiian.clint.mediacapture.resolveMediaPreviewUserAgent
import java.util.Locale
import android.graphics.Color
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

    private const val PLAYER_CLASS = "com.tttt.subtitler.PlayerActivity"

    private fun isTv(c: Context): Boolean = try {
        (c.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager)?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
    } catch (_: Throwable) { false }

    private fun playerIntent(c: Context): Intent {
        val i = Intent().setClassName(c.packageName, PLAYER_CLASS)
        if (!isTv(c)) i.addFlags(Intent.FLAG_ACTIVITY_NEW_DOCUMENT or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
        if (c !is Activity) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return i
    }

    private fun launch(c: Context, i: Intent): Boolean = try { c.startActivity(i); true } catch (_: Throwable) { false }

    /** (v1945) وضع التلفزيون: لو شغّال التطبيق بيبعت الفيديو للتلفزيون بدل ما يفتحه محلي. (act, url, title, ref, ua, cookie, audioUrl, translate) ← true لو اتبعت */
    @JvmField var tvPlay: ((Activity, String, String?, String, String, String, String?, Boolean) -> Boolean)? = null

    /** (v1943) تشغيل أي لينك فيديو في مشغّل Joyboy (بنفس Referer/UA/Cookie) بدل مشغّل Clint أو Lucky */
    fun playStream(
        c: Context, url: String, title: String?, ua: String, ref: String, cookie: String,
        audioUrl: String? = null, hls: Boolean = false, page: String = "", translate: Boolean = false
    ): Boolean {
        if (url.isBlank()) return false
        if (c is Activity) { val h = tvPlay; if (h != null && try { h(c, url, title, ref, ua, cookie, audioUrl, translate) } catch (_: Throwable) { false }) return true }
        val i = playerIntent(c).putExtra("url", url).putExtra("title", title.orEmpty())
            .putExtra("ref", ref).putExtra("ua", ua).putExtra("cookie", cookie).putExtra("autotr", translate)
        if (page.isNotBlank()) i.putExtra("page", page)
        if (!audioUrl.isNullOrBlank()) i.putExtra("aurl", audioUrl)
        if (hls) i.putExtra("hls", true)
        return launch(c, i)
    }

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
        return playStream(c, url, name, ua, ref, ck, aurl, isHls, media.pageUrl, translate)
    }

    /** (v1943) ملف متحمّل (محلي) ← مشغّل Joyboy */
    fun playFile(c: Context, uri: Uri, title: String?): Boolean {
        val i = playerIntent(c).apply {
            data = uri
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
    }

    /** (v1944) شريط خاص بالمتصفح (بنفس ستايل الشريط الأساسي) بيتحط فوق شريط Joyboy */
    @JvmField var browserBar: ((Activity, BrowserOps) -> View?)? = null

    private fun dp(a: Activity, v: Int): Int = (v * a.resources.displayMetrics.density + 0.5f).toInt()

    /** بيلف صفحة المتصفح: [المحتوى] فوق [شريط Joyboy] + زرار الطوارئ الأحمر عايم */
    fun wrap(act: Activity, content: View, ops: BrowserOps?, panic: () -> Unit): View {
        val joyBar = try { bar?.invoke(act) } catch (_: Throwable) { null }
        val brBar = try { if (ops != null) browserBar?.invoke(act, ops) else null } catch (_: Throwable) { null }
        val col = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            addView(content, LinearLayout.LayoutParams(-1, 0, 1f))
            if (brBar != null) addView(brBar, LinearLayout.LayoutParams(-1, -2))
            if (joyBar != null) addView(joyBar, LinearLayout.LayoutParams(-1, -2))
        }
        val root = FrameLayout(act)
        root.addView(col, FrameLayout.LayoutParams(-1, -1))
        if (brBar != null) return root   // (v1944) الطوارئ جوه شريط المتصفح الجديد
        val sos = TextView(act).apply {
            text = "🚨"; textSize = 19f; gravity = Gravity.CENTER
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#E53935")); setStroke(dp(act, 2), Color.WHITE) }
            elevation = dp(act, 6).toFloat(); alpha = 0.92f
            contentDescription = "طوارئ"
            setOnClickListener { try { panic() } catch (_: Throwable) {} }
        }
        root.addView(sos, FrameLayout.LayoutParams(dp(act, 44), dp(act, 44), Gravity.END or Gravity.CENTER_VERTICAL).apply { rightMargin = dp(act, 10); topMargin = dp(act, 150) })
        return root
    }

    /** زرار الطوارئ: وقّف أي ميديا في الصفحة، ارجع لجوجل، وبلّغ Joyboy */
    fun panic(act: Activity, webView: android.webkit.WebView?) {
        try { webView?.evaluateJavascript("document.querySelectorAll('video,audio').forEach(function(m){try{m.pause()}catch(e){}})", null) } catch (_: Throwable) {}
        try { webView?.loadUrl("https://www.google.com") } catch (_: Throwable) {}
        try { onPanic?.invoke(act) } catch (_: Throwable) {}
    }
}
