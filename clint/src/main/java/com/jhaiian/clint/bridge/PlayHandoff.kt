package com.jhaiian.clint.bridge

import android.content.Context

/**
 * (v1912 — مرحلة 1) تشغيل أي فيديو/صوت في مشغّل Joyboy.
 *
 * المتصفح مابيعرفش كلاسات التطبيق: التطبيق بيركّب [impl] وقت بدء التشغيل، وكل نقطة تشغيل
 * جوه Clint بتعدّي من هنا. لو مفيش impl، النداء بيرجع `false` بعد ما يتسجّل في [BridgeLog]
 * والمسار القديم بيكمّل (مرحلة 1 و2). في المرحلة 3 المسار القديم بيتمسح والفشل بيبقى صريح.
 */
object PlayHandoff {

    /** طلب تشغيل واحد. كل الحقول اختيارية ما عدا الـurl. */
    class Request(
        val context: Context,
        val url: String,
        val title: String = "",
        val userAgent: String = "",
        val referer: String = "",
        val cookies: String = "",
        val pageUrl: String = "",
        val mime: String = "",
        val audioUrl: String? = null,
        val autoTranslate: Boolean = false,
        val positionMs: Long = 0L,
        /** موقع النداء — بيتسجّل في [BridgeLog] لما الجسر ما يشتغلش. */
        val site: String = ""
    )

    @Volatile
    var impl: ((Request) -> Boolean)? = null

    /** بترجّع true لو Joyboy فتح المشغّل. */
    fun play(req: Request): Boolean {
        val f = impl
        if (f == null) {
            BridgeLog.fallback("PlayHandoff", req.site.ifBlank { "unknown" }, "no impl")
            return false
        }
        return try {
            f(req)
        } catch (t: Throwable) {
            BridgeLog.fail("PlayHandoff", t)
            false
        }
    }
}
