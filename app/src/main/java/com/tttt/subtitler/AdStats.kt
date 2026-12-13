package com.tttt.subtitler

import android.content.Context

/**
 * (v1913 — مرحلة 1ب) عدّاد الإعلانات المحجوبة.
 *
 * بيعدّ **عدد الطلبات** اللي اتحجبت، مش ميجابايت: الطلب بيتمنع قبل ما ينزل، فحساب بايتات له
 * يبقى تخمين. العدّاد يومي وبيتصفّر مع بداية يوم جديد.
 */
object AdStats {

    private const val PREFS = "adstats"
    private const val KEY_DAY = "day"
    private const val KEY_COUNT = "count"

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, 0)

    private fun today(): String = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())

    /** بيرجّع العدد الجديد بعد الزيادة. */
    @Synchronized
    fun hit(ctx: Context, host: String): Int {
        val p = prefs(ctx)
        val d = today()
        val storedDay = p.getString(KEY_DAY, null)
        var n = if (storedDay == d) p.getInt(KEY_COUNT, 0) else 0
        n += 1
        p.edit().putString(KEY_DAY, d).putInt(KEY_COUNT, n).apply()
        if (n == 1 || n % 25 == 0) LogStore.add("🛡 حجب إعلانات: $n طلب النهاردة" + if (host.isNotBlank()) " (آخر دومين: $host)" else "")
        return n
    }

    @Synchronized
    fun todayCount(ctx: Context): Int {
        val p = prefs(ctx)
        return if (p.getString(KEY_DAY, null) == today()) p.getInt(KEY_COUNT, 0) else 0
    }
}
