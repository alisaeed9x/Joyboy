package com.jhaiian.clint.bridge

import android.content.Context

/**
 * (v1913 — مرحلة 1ب) محاسبة الداتا: Joyboy هو اللي بيعدّ.
 *
 * المتصفح بيقول «الصفحة الحالية بقت كذا» وقت التنقّل، والتطبيق بيربط عدّاد الشبكة بالصفحة دي.
 * مفيش أي حساب بايتات جوه Clint.
 */
object DataHandoff {

    class Page(
        val context: Context,
        val url: String?,
        val site: String = ""
    )

    @Volatile
    var onPage: ((Page) -> Unit)? = null

    /** اتنادى مع كل تنقّل: url = null معناها مفيش صفحة (رجوع للرئيسية/إغلاق). */
    fun page(ctx: Context, url: String?, site: String = "") {
        val f = onPage ?: return
        try {
            f(Page(ctx, url, site))
        } catch (t: Throwable) {
            BridgeLog.fail("DataHandoff", t)
        }
    }

    /** عدّاد الطلبات اللي اتحجبت — عدد، مش ميجابايت. */
    @Volatile
    var onAdBlocked: ((Context, String) -> Unit)? = null

    fun adBlocked(ctx: Context, host: String) {
        val f = onAdBlocked ?: return
        try {
            f(ctx, host)
        } catch (t: Throwable) {
            BridgeLog.fail("DataHandoff", t)
        }
    }
}
