package com.tttt.subtitler

import android.content.Context
import android.content.Intent
import android.net.Uri

/** (v1934) متصفح التطبيق اتشال: اللينكات بتتفتح في متصفح الموبايل */
internal fun Context.openJoyboyBrowser(url: String? = null) {
    try {
        val u = if (url.isNullOrBlank()) "https://www.google.com" else url
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Throwable) { LogStore.err("openJoyboyBrowser", e) }
}
