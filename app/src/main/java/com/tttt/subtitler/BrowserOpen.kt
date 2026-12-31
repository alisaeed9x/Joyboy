package com.tttt.subtitler

import android.content.Context
import android.content.Intent
import android.net.Uri

/** (v1941) متصفح التطبيق = Clint Browser (موديول :clint). الرابط بيتفتح في تبويب جديد، ومن غير رابط بيفتح صفحته الرئيسية (جوجل). */
internal fun Context.openJoyboyBrowser(url: String? = null) {
    if (DeviceUi.isTv(this)) { TvBrowserGate.open(this as? android.app.Activity); return }   // (v2374)
    try {
        val i = Intent(this, com.jhaiian.clint.browser.MainActivity::class.java)
        if (!url.isNullOrBlank()) { i.action = Intent.ACTION_VIEW; i.data = Uri.parse(url) }
        i.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP)   // (v2040) المتصفح الحي يترفع قدّام بدل ما يتبني تاني
        // (v2095) المشغّل بيتفتح في Task لوحده (NEW_DOCUMENT) — من غير NEW_TASK كان المتصفح بيتبني نسخة تانية جوه تاسك المشغّل ← كارتين في Recents ونسخة قديمة بعد الأحمر
        val callerFlags: Int = (this as? android.app.Activity)?.intent?.flags ?: 0
        val fromDocTask = (callerFlags and (Intent.FLAG_ACTIVITY_NEW_DOCUMENT or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)) != 0
        if (this !is android.app.Activity || fromDocTask) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(i)
        if (this is android.app.Activity) NavAnim.take(this)
    } catch (e: Throwable) { LogStore.err("openJoyboyBrowser", e) }
}
