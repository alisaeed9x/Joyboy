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

    /**
     * (v1912 — مرحلة 1) الطلب الكامل: نفس اللي [Sink] بيستقبله + الحاجات اللي مركز التحميلات
     * عندنا محتاجها (مخفي · إيقاف مؤقت · بداية مجدولة · blob · صوت منفصل · نوع اللينك).
     */
    class Request(
        val context: Context,
        val url: String,
        val filename: String = "",
        val mime: String = "",
        val userAgent: String = "",
        val referer: String = "",
        val cookies: String = "",
        val pageUrl: String = "",
        val incognito: Boolean = false,
        val startPaused: Boolean = false,
        val scheduledStartAt: Long = 0L,
        val blob: ByteArray? = null,
        val audioUrl: String? = null,
        val kind: Kind = Kind.DIRECT,
        /** موقع النداء — بيتسجّل في BridgeLog لما نرجع للمسار القديم. */
        val site: String = ""
    ) {
        enum class Kind { DIRECT, HLS, DASH, BLOB }
    }

    /** مالك التحميل الكامل عند التطبيق. */
    @Volatile
    var sinkFull: ((Request) -> Boolean)? = null

    /**
     * نقطة النداء الوحيدة لكل تحميل جوه Clint.
     * بترجّع true لو Joyboy مسؤول عن التحميل.
     */
    fun submit(req: Request): Boolean {
        sinkFull?.let { full ->
            return try {
                full(req)
            } catch (t: Throwable) {
                com.jhaiian.clint.bridge.BridgeLog.fail("DownloadHandoff", t)
                false
            }
        }
        val s = sink
        if (s == null) {
            com.jhaiian.clint.bridge.BridgeLog.fallback("DownloadHandoff", req.site.ifBlank { "unknown" }, "no sink")
            return false
        }
        return try {
            s.submit(
                req.context, req.url, req.filename, req.mime,
                req.userAgent, req.referer, req.cookies, req.pageUrl
            )
        } catch (t: Throwable) {
            com.jhaiian.clint.bridge.BridgeLog.fail("DownloadHandoff", t)
            false
        }
    }
}
