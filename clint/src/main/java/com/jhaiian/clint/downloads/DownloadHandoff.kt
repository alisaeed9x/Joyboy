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
            pageUrl: String,
            headers: Map<String, String>,
            audioUrl: String,
            hls: Boolean,
            height: Int
        ): Boolean
    }

    /** (v1912) ملف blob المتحفظ مؤقتًا: true = Joyboy استلمه وهو اللي هيمسحه */
    fun interface BlobSink {
        fun submit(context: Context, blob: java.io.File, filename: String, mime: String): Boolean
    }

    @Volatile
    var blobSink: BlobSink? = null

    @Volatile
    var sink: Sink? = null
}
