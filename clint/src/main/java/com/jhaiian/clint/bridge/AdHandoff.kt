package com.jhaiian.clint.bridge

import android.content.Context

/**
 * (v1913 — مرحلة 1ب) حجب الإعلانات: القرار في Joyboy.
 *
 * الفحص نفسه عنده في التطبيق (قايمة EasyList + HaGeZi + دومينات متعلَّمة + قواعد مسارات).
 * Clint بيسأل بس، ومابيعرفش أي قايمة.
 */
object AdHandoff {

    class Request(
        val context: Context,
        val url: String,
        /** طلب الإطار الرئيسي — **مايتحجبش أبدًا**، بيتسجّل بس. */
        val isMainFrame: Boolean,
        val site: String = ""
    )

    @Volatile
    var impl: ((Request) -> Boolean)? = null

    /** true = احجب الطلب ده (الموارد الفرعية بس). */
    fun isBlocked(req: Request): Boolean {
        val f = impl ?: return false
        return try {
            f(req)
        } catch (t: Throwable) {
            BridgeLog.fail("AdHandoff", t)
            false
        }
    }
}
