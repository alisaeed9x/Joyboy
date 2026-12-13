package com.jhaiian.clint.history

import android.content.Context

/** (v1912) true = لينك للكبار: اتسجّل في سجل خصوصية Joyboy ومايتحفظش في سجل المتصفح */
object PrivacyHandoff {
    fun interface Filter {
        fun take(context: Context, url: String, title: String): Boolean
    }

    @Volatile
    var filter: Filter? = null
}
