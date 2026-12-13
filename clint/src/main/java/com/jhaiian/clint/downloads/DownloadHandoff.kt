package com.jhaiian.clint.downloads

import android.content.Context

/**
 * (clint→joyboy) تسليم التحميلات لمركز تحميلات Joyboy.
 * التطبيق بيركّب [sink] عند بدء التشغيل؛ لو رجّع `true` يبقى Joyboy مسؤول عن التحميل
 * (المهمة بتظهر في مركز التحميلات وتقدر تتوقف/تكمّل/تتلغي من هناك) والمتصفح مابيعملش تحميل موازي.
 * لو مفيش sink أو رجّع `false`، المتصفح بيكمّل بمدير التحميل بتاعه زي الأول.
 */
object DownloadHandoff {

    fun interface Sink {
        fun submit(
            context: Context,
            url: String,
            filename: String,
            mime: String,
            userAgent: String,
            referer: String,
            cookies: String,
            pageUrl: String
        ): Boolean
    }

    @Volatile
    var sink: Sink? = null
}
