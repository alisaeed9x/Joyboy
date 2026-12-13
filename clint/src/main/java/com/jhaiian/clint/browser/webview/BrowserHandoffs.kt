package com.jhaiian.clint.browser.webview

import android.app.Activity
import android.content.Context
import android.view.MotionEvent
import android.webkit.WebView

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

/** أزرار Joyboy جوه المتصفح (طوارئ · مرآة التلفزيون · الداتا · إرسال فيديو) — المالك في :app */
object JoyActions {
    interface Host {
        fun tvConnected(): Boolean
        fun mirrorOn(): Boolean
        fun toggleMirror(web: WebView)
        fun nav(web: WebView, url: String)
        fun pageDone(url: String)
        fun scrolled(web: WebView)
        fun touch(web: WebView, event: MotionEvent)
        fun emergency(context: Context)
        fun cast(activity: Activity, url: String, title: String, headers: Map<String, String>): Boolean
        fun usage(): String
        fun adBlockOn(): Boolean
        fun toggleAdBlock(): Boolean
        fun openUsage(activity: Activity)
        /** ترجمة حية لصوت الجهاز (اللي فيه صوت عنصر الفيديو اللي شغّال في المتصفح) */
        fun liveTranslate(activity: Activity): Boolean
        /** مانع النوافذ المنبثقة (window.open من غير ضغطة منك) */
        fun popupBlockOn(): Boolean
        fun togglePopupBlock(): Boolean
    }

    @Volatile
    var host: Host? = null
}
