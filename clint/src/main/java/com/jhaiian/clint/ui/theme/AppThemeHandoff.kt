package com.jhaiian.clint.ui.theme

/**
 * (v1895) ثيم المتصفح بيتبع ثيم Joyboy.
 * التطبيق بيسجّل مصدر الحالة هنا (MeeRes.night)، والمتصفح بيقراه بدل إعداد الثيم بتاعه،
 * فالمتصفح بيمشي فاتح/داكن مع التطبيق أوتوماتيك.
 */
object AppThemeHandoff {

    @Volatile
    private var provider: (() -> Boolean)? = null

    /** true = التطبيق في الوضع الداكن · null = مفيش مصدر مسجّل (المتصفح يرجع لإعداد الثيم بتاعه). */
    fun appIsDark(): Boolean? = try {
        provider?.invoke()
    } catch (_: Throwable) {
        null
    }

    fun install(source: () -> Boolean) {
        provider = source
    }
}
