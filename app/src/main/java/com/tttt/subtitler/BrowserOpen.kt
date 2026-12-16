package com.tttt.subtitler

import android.content.Context
import android.content.Intent
import android.net.Uri

/** (v1941) متصفح التطبيق = Clint Browser (موديول :clint). الرابط بيتفتح في تبويب جديد، ومن غير رابط بيفتح صفحته الرئيسية (جوجل). */
internal fun Context.openJoyboyBrowser(url: String? = null) {
    try {
        val i = Intent(this, com.jhaiian.clint.browser.MainActivity::class.java)
        if (!url.isNullOrBlank()) { i.action = Intent.ACTION_VIEW; i.data = Uri.parse(url) }
        i.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP)   // (v2040) المتصفح الحي يترفع قدّام بدل ما يتبني تاني
        if (this !is android.app.Activity) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(i)
        if (this is android.app.Activity) NavAnim.take(this)
    } catch (e: Throwable) { LogStore.err("openJoyboyBrowser", e) }
}
