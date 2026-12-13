package com.jhaiian.clint.bridge

import android.content.Context

/**
 * (v1912 — مرحلة 1) توزيع اللينكات: Joyboy بيقرر قبل ما Clint يفتح أي صفحة.
 *
 * لو التطبيق عرف يتولّى اللينك (يوتيوب مثلًا) بيرجّع true وClint مابيفتحش حاجة.
 * لو لأ، Clint بيكمّل زي ما هو.
 */
object LinkHandoff {

    class Request(
        val context: Context,
        val url: String,
        val title: String = "",
        /** النداء جه من ضغطة إيد المستخدم (مش تحويل تلقائي). */
        val userGesture: Boolean = false,
        val site: String = ""
    )

    @Volatile
    var impl: ((Request) -> Boolean)? = null

    fun route(req: Request): Boolean {
        val f = impl ?: return false
        return try {
            f(req)
        } catch (t: Throwable) {
            BridgeLog.fail("LinkHandoff", t)
            false
        }
    }
}
