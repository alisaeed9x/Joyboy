package com.jhaiian.clint.browser.webview

import android.content.Context

/** (v1912) حجب الإعلانات والبوب-أب بقايمة Joyboy (المالك في :app) */
object AdHandoff {
    fun interface Blocker {
        fun isBlocked(context: Context, url: String): Boolean
    }

    @Volatile
    var blocker: Blocker? = null
}

/** (v1912) لينكات يوتيوب بتتفتح في يوتيوب Joyboy: true = Joyboy استلم اللينك */
object LinkHandoff {
    fun interface Router {
        fun route(context: Context, url: String): Boolean
    }

    @Volatile
    var router: Router? = null
}
