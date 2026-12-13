package com.jhaiian.clint.mediacapture

import android.content.Context

/**
 * (clint→joyboy) تسليم لقطة فيديو للتلفزيون.
 * التطبيق بيركّب [tv] عند بدء التشغيل؛ لو رجّع `true` يبقى Joyboy مسؤول عن الإرسال للتلفزيون.
 * لو مفيش sink، خيار «تلفزيون» مابيظهرش في لوحة الالتقاط.
 */
object MediaCaptureHandoff {

    fun interface TvSink {
        fun send(context: Context, url: String, title: String, userAgent: String, referer: String, cookies: String): Boolean
    }

    @Volatile
    var tv: TvSink? = null
}
