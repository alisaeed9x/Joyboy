package com.jhaiian.clint.bridge

import android.util.Log

/**
 * (v1912 — مرحلة 1) سجل مسارات الرجوع.
 *
 * كل نداء جسر مالوش مالك مركّب بيسجّل هنا باسم الجسر وموقع النداء، واللي بيرجع للمسار القديم
 * بيسجّل نفس الحكاية. القايمة دي هي اللي بنقفلها في المرحلة 3 لما المسار القديم يتمسح.
 */
object BridgeLog {

    private const val TAG = "ClintBridge"

    private val hits = java.util.Collections.synchronizedSet(LinkedHashSet<String>())

    /** نداء وقع على المسار القديم (جسر مش مركّب أو مالوش مقابل عند Joyboy). */
    fun fallback(bridge: String, site: String, reason: String = "") {
        val key = if (reason.isBlank()) "$bridge @ $site" else "$bridge @ $site — $reason"
        val fresh = hits.add(key)
        if (fresh) Log.w(TAG, "fallback: $key") else Log.d(TAG, "fallback: $key")
    }

    /** الجسر نفسه رمى استثناء — المسار القديم بيكمّل، بس الغلطة متضيعش. */
    fun fail(bridge: String, t: Throwable) {
        Log.e(TAG, "$bridge threw", t)
    }

    fun hits(): List<String> = synchronized(hits) { hits.toList() }

    fun clear() {
        hits.clear()
    }
}
