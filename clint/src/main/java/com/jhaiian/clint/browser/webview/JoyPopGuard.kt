package com.jhaiian.clint.browser.webview

import android.net.Uri
import android.webkit.WebView
import android.widget.Toast
import com.jhaiian.clint.browser.JoyActions
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** (v1927) إعلانات بتخطف الصفحة: ضغطة على المشغّل تتحوّل لموقع تاني. القاعدة (والمانع 🚫 شغّال): الخروج لدومين تاني لازم يبقى ضغطة على لينك رايح لنفس الدومين ده */
internal object JoyPopGuard {
    private val trustedFrom = setOf("google.com", "google.com.eg", "bing.com", "duckduckgo.com", "youtube.com", "facebook.com", "instagram.com", "x.com", "twitter.com", "t.co", "reddit.com", "whatsapp.com", "telegram.org", "t.me")
    private val trustedTo = setOf("google.com", "facebook.com", "apple.com", "live.com", "microsoftonline.com", "paypal.com")
    private val storeOrBrowser = listOf("com.android.chrome", "com.chrome.", "com.android.vending", "com.opera.", "org.mozilla.", "com.brave.", "com.microsoft.emmx", "com.UCMobile", "com.sec.android.app.sbrowser")

    fun on(): Boolean = JoyActions.host?.popupBlockOn() == true

    private fun domain(url: String?): String? = url?.toHttpUrlOrNull()?.let { it.topPrivateDomain() ?: it.host }

    fun hijack(view: WebView, target: String): Boolean {
        if (!on()) return false
        val from = domain(view.url) ?: return false
        val to = domain(target) ?: return false
        if (AdHandoff.blocker?.isBlocked(view.context.applicationContext, target) == true) return true
        if (from == to || from in trustedFrom || to in trustedTo) return false
        val hit = view.hitTestResult
        if (hit.type == WebView.HitTestResult.SRC_ANCHOR_TYPE && domain(hit.extra) == to) return false
        return true
    }

    /** «افتح في كروم» والمتجر، وأي فتح تطبيق من غير ضغطة */
    fun externalJunk(uri: Uri, gesture: Boolean): Boolean {
        if (!on()) return false
        if (!gesture) return true
        val s = uri.toString()
        val scheme = uri.scheme?.lowercase().orEmpty()
        if (scheme.startsWith("googlechrome") || scheme == "market") return true
        return scheme == "intent" && (s.contains("scheme=market") || storeOrBrowser.any { s.contains("package=$it") })
    }

    fun tell(view: WebView, what: String) {
        Toast.makeText(view.context, "🚫 اتمنع: $what", Toast.LENGTH_SHORT).show()
    }
}
