package com.jhaiian.clint.bridge

import android.content.Context

/**
 * (v1913 — مرحلة 1ب) النوافذ المنبثقة: القرار في Joyboy.
 *
 * Clint بيقول: النافذة دي فتحت من الصفحة كذا، لينك كذا، وكانت من ضغطة إيد ولا لأ.
 * Joyboy بيرد: افتحها · اقفلها · اسألني. مفيش قواعد جوه المتصفح.
 */
object PopupHandoff {

    const val BLOCK = 0
    const val ALLOW = 1
    /** مفيش مالك مركّب (أو لسه ما اتقررش): المتصفح بيسأل زي دلوقتي بالظبط. */
    const val ASK = 2

    class Request(
        val context: Context,
        val openerUrl: String,
        val openerTitle: String,
        val popupUrl: String,
        /** النافذة فتحت من ضغطة إيد المستخدم. */
        val userGesture: Boolean,
        /** كام مللي ثانية عدّت من آخر لمسة على الشاشة. */
        val touchAgoMs: Long,
        val site: String = ""
    )

    @Volatile
    var impl: ((Request) -> Int)? = null

    fun decide(req: Request): Int {
        val f = impl ?: return ASK
        return try {
            f(req)
        } catch (t: Throwable) {
            BridgeLog.fail("PopupHandoff", t)
            ASK
        }
    }
}
