package com.tttt.subtitler

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * (v1888) نقطة فتح المتصفح الوحيدة في Joyboy: واجهة Clint Browser (موديول `:clint`).
 * بتحل نهائيًا محل `BrowserActivity` القديم.
 */
internal fun Context.openJoyboyBrowser(url: String? = null) {
    try {
        val cls = "com.jhaiian.clint.browser.MainActivity"
        val i = if (url.isNullOrBlank()) Intent().setClassName(packageName, cls)
                else Intent(Intent.ACTION_VIEW, Uri.parse(url)).setClassName(packageName, cls)
        startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Throwable) { LogStore.err("openJoyboyBrowser", e) }
}
